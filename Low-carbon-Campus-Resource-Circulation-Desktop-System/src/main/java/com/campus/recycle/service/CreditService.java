package com.campus.recycle.service;

import com.campus.recycle.dao.UserDao;
import com.campus.recycle.exception.NotFoundException;
import com.campus.recycle.exception.ValidationException;
import com.campus.recycle.model.User;

/**
 * 信用分业务逻辑：维护 0–100 的信用分及“以奖为主”的奖惩规则。
 *
 * <p>信用分上限 100、下限 0。奖励大于惩罚：完成交易与好评可快速加分；差评、爽约、
 * 违规仅小幅扣分。低于 {@link #LOW_CREDIT_THRESHOLD} 时只限制预订 / 购买，
 * 仍可浏览、收藏与发布物品出售，避免偶发失误导致账号无法使用。</p>
 */
public class CreditService {

    /** 信用分上限。 */
    public static final int MAX_CREDIT = 100;
    /** 信用分下限。 */
    public static final int MIN_CREDIT = 0;
    /** 低于该分数时限制预订 / 购买（不影响浏览、收藏与发布）。 */
    public static final int LOW_CREDIT_THRESHOLD = 80;

    /** 完成一笔交易，买卖双方各加分。 */
    public static final int TRADE_COMPLETED_REWARD = 3;
    /** 收到 5 星好评加分。 */
    public static final int REWARD_5_STAR = 4;
    /** 收到 4 星好评加分。 */
    public static final int REWARD_4_STAR = 2;
    /** 收到 2 星差评扣分（轻度）。 */
    public static final int PENALTY_2_STAR = 1;
    /** 收到 1 星差评扣分（轻度）。 */
    public static final int PENALTY_1_STAR = 2;
    /** 取消已预订交易（爽约）扣分（轻度）。 */
    public static final int CANCEL_PENALTY = 2;
    /** 物品因违规被管理员下架，卖家扣分。 */
    public static final int VIOLATION_PENALTY = 5;

    private final UserDao userDao;

    public CreditService(UserDao userDao) {
        this.userDao = userDao;
    }

    /** 当前信用分。 */
    public int scoreOf(int userId) {
        return requireUser(userId).getCreditScore();
    }

    /**
     * 按增量调整信用分，结果限制在 0–100 之间。
     *
     * @return 调整后的信用分
     */
    public int applyDelta(int userId, int delta) {
        int updated = clamp(requireUser(userId).getCreditScore() + delta);
        userDao.updateCreditScore(userId, updated);
        return updated;
    }

    /** 按评价星级计算信用分增量：5 星 +4、4 星 +2、3 星 0、2 星 −1、1 星 −2。 */
    public static int reviewDelta(int rating) {
        return switch (rating) {
            case 5 -> REWARD_5_STAR;
            case 4 -> REWARD_4_STAR;
            case 3 -> 0;
            case 2 -> -PENALTY_2_STAR;
            case 1 -> -PENALTY_1_STAR;
            default -> 0;
        };
    }

    /** 应用评价带来的信用分变化。 */
    public int applyReviewDelta(int userId, int rating) {
        int delta = reviewDelta(rating);
        return delta == 0 ? scoreOf(userId) : applyDelta(userId, delta);
    }

    /** 信用分是否低于限制阈值。 */
    public boolean isRestricted(int userId) {
        return scoreOf(userId) < LOW_CREDIT_THRESHOLD;
    }

    /** 信用分不足时拒绝预订 / 购买；浏览、收藏与发布不受限制，便于恢复信用。 */
    public void requireTradeCredit(int userId) {
        if (isRestricted(userId)) {
            throw new ValidationException("信用分低于 " + LOW_CREDIT_THRESHOLD
                    + "，暂不能预订或购买物品；你仍可发布物品出售，完成交易并获得好评即可恢复");
        }
    }

    /** 信用等级：优秀 / 良好 / 受限。 */
    public String levelOf(int score) {
        if (score >= 90) {
            return "优秀";
        }
        if (score >= LOW_CREDIT_THRESHOLD) {
            return "良好";
        }
        return "受限";
    }

    static int clamp(int score) {
        return Math.max(MIN_CREDIT, Math.min(MAX_CREDIT, score));
    }

    private User requireUser(int userId) {
        return userDao.findById(userId)
                .orElseThrow(() -> new NotFoundException("用户不存在: id=" + userId));
    }
}
