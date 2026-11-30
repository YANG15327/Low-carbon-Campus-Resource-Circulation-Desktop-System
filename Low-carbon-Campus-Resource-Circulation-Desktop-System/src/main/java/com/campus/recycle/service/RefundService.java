package com.campus.recycle.service;

import com.campus.recycle.dao.FlowRecordDao;
import com.campus.recycle.dao.ItemDao;
import com.campus.recycle.dao.RefundDao;
import com.campus.recycle.exception.NotFoundException;
import com.campus.recycle.exception.PermissionDeniedException;
import com.campus.recycle.exception.ValidationException;
import com.campus.recycle.model.FlowRecord;
import com.campus.recycle.model.FlowStatus;
import com.campus.recycle.model.ItemStatus;
import com.campus.recycle.model.Refund;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * 售后业务逻辑：购买完成后 7 天内支持无理由退货退款。
 *
 * <p>退货后物品恢复为在售状态，交易记录保留并标记为已退货；退货是买家正当权利，
 * 不扣减信用分，但退货后该笔交易不可再评价。</p>
 */
public class RefundService {

    /** 无理由退货窗口期（天）。 */
    public static final int REFUND_WINDOW_DAYS = 7;

    private final RefundDao refundDao;
    private final FlowRecordDao flowRecordDao;
    private final ItemDao itemDao;

    public RefundService(RefundDao refundDao, FlowRecordDao flowRecordDao, ItemDao itemDao) {
        this.refundDao = refundDao;
        this.flowRecordDao = flowRecordDao;
        this.itemDao = itemDao;
    }

    /**
     * 买家申请退货退款：仅本人、已完成的交易、且完成时间在 7 天内可申请，每笔交易仅一次。
     */
    public Refund request(int flowId, int buyerId, String reason) {
        FlowRecord flow = flowRecordDao.findById(flowId)
                .orElseThrow(() -> new NotFoundException("流转记录不存在: id=" + flowId));
        if (flow.getBuyerId() != buyerId) {
            throw new PermissionDeniedException("只有买家可以申请退货");
        }
        if (flow.getStatus() != FlowStatus.COMPLETED) {
            throw new ValidationException("只有已完成的交易可以申请退货");
        }
        if (refundDao.findByFlow(flowId).isPresent()) {
            throw new ValidationException("该交易已申请过退货");
        }
        if (!isRefundable(flow)) {
            throw new ValidationException("已超过 " + REFUND_WINDOW_DAYS + " 天无理由退货期限");
        }
        if (reason != null && reason.length() > 500) {
            throw new ValidationException("退货原因不能超过 500 个字符");
        }

        int id = refundDao.insert(new Refund(null, flowId, buyerId, normalize(reason), null));
        itemDao.findById(flow.getItemId())
                .filter(item -> item.getStatus() == ItemStatus.SOLD)
                .ifPresent(item -> itemDao.updateStatus(item.getId(), ItemStatus.AVAILABLE));
        return refundDao.findById(id).orElseThrow(() -> new NotFoundException("退货记录创建失败"));
    }

    public Optional<Refund> findByFlow(int flowId) {
        return refundDao.findByFlow(flowId);
    }

    public boolean isRefunded(int flowId) {
        return refundDao.findByFlow(flowId).isPresent();
    }

    /** 是否处于可无理由退货窗口期内（已完成且未退货）。 */
    public boolean isRefundable(FlowRecord flow) {
        if (flow.getStatus() != FlowStatus.COMPLETED || flow.getCompletedAt() == null) {
            return false;
        }
        if (refundDao.findByFlow(flow.getId()).isPresent()) {
            return false;
        }
        return !LocalDateTime.now().isAfter(flow.getCompletedAt().plusDays(REFUND_WINDOW_DAYS));
    }

    /** 剩余可退货天数（向上取整；0 表示今天截止，负数表示已过期）。 */
    public long daysLeft(FlowRecord flow) {
        if (flow.getCompletedAt() == null) {
            return 0;
        }
        long secondsLeft = java.time.temporal.ChronoUnit.SECONDS.between(
                LocalDateTime.now(),
                flow.getCompletedAt().plusDays(REFUND_WINDOW_DAYS));
        return (long) Math.ceil(secondsLeft / 86400.0);
    }

    private static String normalize(String reason) {
        return reason == null || reason.isBlank() ? null : reason.trim();
    }
}
