package com.campus.recycle.service;

import com.campus.recycle.dao.FlowRecordDao;
import com.campus.recycle.dao.RefundDao;
import com.campus.recycle.dao.ReviewDao;
import com.campus.recycle.dao.UserDao;
import com.campus.recycle.exception.NotFoundException;
import com.campus.recycle.exception.PermissionDeniedException;
import com.campus.recycle.exception.ValidationException;
import com.campus.recycle.model.FlowRecord;
import com.campus.recycle.model.FlowStatus;
import com.campus.recycle.model.Review;
import com.campus.recycle.util.TransactionTemplate;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 信用评价业务逻辑：交易完成后双方互评，并按奖惩规则调整被评价人信用分。
 */
public class ReviewService {

    private final ReviewDao reviewDao;
    private final FlowRecordDao flowRecordDao;
    private final UserDao userDao;
    private final CreditService creditService;
    private final RefundDao refundDao;

    public ReviewService(ReviewDao reviewDao, FlowRecordDao flowRecordDao, UserDao userDao,
                         CreditService creditService, RefundDao refundDao) {
        this.reviewDao = reviewDao;
        this.flowRecordDao = flowRecordDao;
        this.userDao = userDao;
        this.creditService = creditService;
        this.refundDao = refundDao;
    }

    /**
     * 提交评价：仅已完成交易的买卖双方可评价对方，且同一交易每位参与者只能评价一次。
     * 5 星 +4、4 星 +2、3 星不变、2 星 −1、1 星 −2，整体以奖励为主。
     */
    public Review submit(int flowId, int reviewerId, int rating, String comment) {
        if (rating < 1 || rating > 5) {
            throw new ValidationException("评分必须为 1-5 星");
        }
        if (comment != null && comment.length() > 500) {
            throw new ValidationException("评语不能超过 500 个字符");
        }
        return TransactionTemplate.execute(() -> {
            if (userDao.findById(reviewerId).isEmpty()) {
                throw new NotFoundException("用户不存在: id=" + reviewerId);
            }
            FlowRecord flow = flowRecordDao.findById(flowId)
                    .orElseThrow(() -> new NotFoundException("流转记录不存在: id=" + flowId));
            if (flow.getStatus() != FlowStatus.COMPLETED) {
                throw new ValidationException("交易完成后才能评价");
            }
            if (refundDao.findByFlow(flowId).isPresent()) {
                throw new ValidationException("该交易已退货，无法评价");
            }
            int revieweeId = resolveReviewee(flow, reviewerId);
            if (reviewDao.findByFlowAndReviewer(flowId, reviewerId).isPresent()) {
                throw new ValidationException("你已评价过该交易");
            }

            int id = reviewDao.insert(new Review(null, flowId, reviewerId, revieweeId,
                    rating, normalize(comment), null));
            creditService.applyReviewDelta(revieweeId, rating);
            return reviewDao.findById(id)
                    .orElseThrow(() -> new NotFoundException("评价创建失败"));
        });
    }

    /** 批量查询多条流转记录的评价，按流转记录 ID 分组。 */
    public Map<Integer, List<Review>> listForFlows(Collection<Integer> flowIds) {
        Map<Integer, List<Review>> grouped = new LinkedHashMap<>();
        for (Review review : reviewDao.findByFlowIds(flowIds)) {
            grouped.computeIfAbsent(review.getFlowRecordId(), key -> new ArrayList<>())
                    .add(review);
        }
        return grouped;
    }

    /** 批量判断当前用户已评价过哪些流转记录。 */
    public Set<Integer> reviewedFlowIds(int reviewerId, Collection<Integer> flowIds) {
        return reviewDao.findReviewedFlowIds(reviewerId, flowIds);
    }

    public List<Review> listForFlow(int flowId) {
        return reviewDao.findByFlow(flowId);
    }

    public List<Review> listReceived(int userId) {
        return reviewDao.findByReviewee(userId);
    }

    public double averageRating(int userId) {
        return reviewDao.averageRating(userId);
    }

    public boolean hasReviewed(int flowId, int reviewerId) {
        return reviewDao.findByFlowAndReviewer(flowId, reviewerId).isPresent();
    }

    private int resolveReviewee(FlowRecord flow, int reviewerId) {
        if (flow.getBuyerId() == reviewerId) {
            return flow.getSellerId();
        }
        if (flow.getSellerId() == reviewerId) {
            return flow.getBuyerId();
        }
        throw new PermissionDeniedException("只有交易双方可以评价");
    }

    private static String normalize(String comment) {
        if (comment == null || comment.isBlank()) {
            return null;
        }
        return comment.trim();
    }
}
