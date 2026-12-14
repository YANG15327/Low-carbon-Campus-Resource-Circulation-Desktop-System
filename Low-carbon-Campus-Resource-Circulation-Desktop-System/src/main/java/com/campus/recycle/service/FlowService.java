package com.campus.recycle.service;

import com.campus.recycle.dao.FlowRecordDao;
import com.campus.recycle.dao.ItemDao;
import com.campus.recycle.dao.UserDao;
import com.campus.recycle.exception.NotFoundException;
import com.campus.recycle.exception.PermissionDeniedException;
import com.campus.recycle.exception.ValidationException;
import com.campus.recycle.model.FlowRecord;
import com.campus.recycle.model.FlowStatus;
import com.campus.recycle.model.Item;
import com.campus.recycle.model.ItemStatus;
import com.campus.recycle.util.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 流转业务逻辑：预订、购买、取消预订与流转记录查询。
 *
 * <p>预订生成 PENDING 记录并将物品置为 RESERVED；购买生成 COMPLETED 记录并将
 * 物品置为 SOLD；取消预订将物品恢复为 AVAILABLE。完成交易双方加分，爽约取消扣分，
 * 信用分低于 80 时禁止预订与购买。</p>
 */
public class FlowService {

    private final FlowRecordDao flowRecordDao;
    private final ItemDao itemDao;
    private final UserDao userDao;
    private final CreditService creditService;

    public FlowService(FlowRecordDao flowRecordDao, ItemDao itemDao, UserDao userDao,
                       CreditService creditService) {
        this.flowRecordDao = flowRecordDao;
        this.itemDao = itemDao;
        this.userDao = userDao;
        this.creditService = creditService;
    }

    /** 预订物品：生成待处理流转记录，物品状态置为已预订。 */
    public FlowRecord reserve(int itemId, int buyerId) {
        return TransactionTemplate.execute(() -> {
            Item item = requireItem(itemId);
            requireUser(buyerId);
            creditService.requireTradeCredit(buyerId);
            requireNotSeller(item, buyerId);
            if (item.getStatus() != ItemStatus.AVAILABLE) {
                throw new ValidationException("该物品当前不可预订");
            }
            if (flowRecordDao.findPendingByItem(itemId).isPresent()) {
                throw new ValidationException("该物品已有待处理的预订");
            }

            int id = flowRecordDao.insert(new FlowRecord(null, itemId, buyerId, item.getSellerId(),
                    FlowStatus.PENDING, null, null));
            itemDao.updateStatus(itemId, ItemStatus.RESERVED);
            return flowRecordDao.findById(id)
                    .orElseThrow(() -> new NotFoundException("流转记录创建失败"));
        });
    }

    /** 购买物品：直接成交，或完成本人已有的预订。 */
    public FlowRecord purchase(int itemId, int buyerId) {
        return TransactionTemplate.execute(() -> {
            Item item = requireItem(itemId);
            requireUser(buyerId);
            creditService.requireTradeCredit(buyerId);
            requireNotSeller(item, buyerId);
            if (item.getStatus() == ItemStatus.SOLD) {
                throw new ValidationException("该物品已售出");
            }
            if (item.getStatus() == ItemStatus.REMOVED) {
                throw new ValidationException("该物品已下架");
            }

            if (item.getStatus() == ItemStatus.RESERVED) {
                FlowRecord pending = flowRecordDao.findPendingByItem(itemId)
                        .filter(record -> record.getBuyerId() == buyerId)
                        .orElseThrow(() -> new ValidationException("该物品已被其他同学预订"));
                flowRecordDao.markCompleted(pending.getId());
                itemDao.updateStatus(itemId, ItemStatus.SOLD);
                rewardCompletedTrade(pending.getBuyerId(), pending.getSellerId());
                return flowRecordDao.findById(pending.getId()).orElseThrow();
            }

            int id = flowRecordDao.insert(new FlowRecord(null, itemId, buyerId, item.getSellerId(),
                    FlowStatus.COMPLETED, null, LocalDateTime.now()));
            itemDao.updateStatus(itemId, ItemStatus.SOLD);
            rewardCompletedTrade(buyerId, item.getSellerId());
            return flowRecordDao.findById(id)
                    .orElseThrow(() -> new NotFoundException("流转记录创建失败"));
        });
    }

    /** 取消待处理的预订，物品恢复为在售；取消方按爽约扣分。 */
    public void cancel(int flowId, int operatorId) {
        TransactionTemplate.execute(() -> {
            FlowRecord record = flowRecordDao.findById(flowId)
                    .orElseThrow(() -> new NotFoundException("流转记录不存在: id=" + flowId));
            if (record.getBuyerId() != operatorId && record.getSellerId() != operatorId) {
                throw new PermissionDeniedException("无权操作该流转记录");
            }
            if (record.getStatus() != FlowStatus.PENDING) {
                throw new ValidationException("该流转记录已结束，无法取消");
            }

            flowRecordDao.updateStatus(flowId, FlowStatus.CANCELLED);
            itemDao.findById(record.getItemId())
                    .filter(item -> item.getStatus() == ItemStatus.RESERVED)
                    .ifPresent(item -> itemDao.updateStatus(item.getId(), ItemStatus.AVAILABLE));
            creditService.applyDelta(operatorId, -CreditService.CANCEL_PENALTY);
        });
    }

    private void rewardCompletedTrade(int buyerId, int sellerId) {
        creditService.applyDelta(buyerId, CreditService.TRADE_COMPLETED_REWARD);
        creditService.applyDelta(sellerId, CreditService.TRADE_COMPLETED_REWARD);
    }

    /** 查询某用户参与的全部流转记录。 */
    public List<FlowRecord> listMine(int userId) {
        requireUser(userId);
        return flowRecordDao.findByParticipant(userId);
    }

    private Item requireItem(int itemId) {
        return itemDao.findById(itemId)
                .orElseThrow(() -> new NotFoundException("物品不存在: id=" + itemId));
    }

    private void requireUser(int userId) {
        if (userDao.findById(userId).isEmpty()) {
            throw new NotFoundException("用户不存在: id=" + userId);
        }
    }

    private void requireNotSeller(Item item, int buyerId) {
        if (item.getSellerId() == buyerId) {
            throw new ValidationException("不能购买或预订自己发布的物品");
        }
    }
}
