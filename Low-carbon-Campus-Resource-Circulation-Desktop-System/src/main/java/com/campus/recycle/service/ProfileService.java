package com.campus.recycle.service;

import com.campus.recycle.dao.FavoriteDao;
import com.campus.recycle.dao.FlowRecordDao;
import com.campus.recycle.dao.ItemDao;
import com.campus.recycle.dao.UserDao;
import com.campus.recycle.exception.NotFoundException;
import com.campus.recycle.model.FlowRecord;
import com.campus.recycle.model.FlowStatus;
import com.campus.recycle.model.Item;
import com.campus.recycle.model.ItemStatus;
import com.campus.recycle.model.ProfileSummary;
import com.campus.recycle.model.Review;
import com.campus.recycle.model.User;

import java.util.List;

/**
 * 个人中心业务逻辑：汇总账号资料、信用分状态与个人交易 / 收藏 / 评价数据。
 */
public class ProfileService {

    private final UserDao userDao;
    private final ItemDao itemDao;
    private final FlowRecordDao flowRecordDao;
    private final FavoriteDao favoriteDao;
    private final ReviewService reviewService;

    public ProfileService(UserDao userDao, ItemDao itemDao, FlowRecordDao flowRecordDao,
                          FavoriteDao favoriteDao, ReviewService reviewService) {
        this.userDao = userDao;
        this.itemDao = itemDao;
        this.flowRecordDao = flowRecordDao;
        this.favoriteDao = favoriteDao;
        this.reviewService = reviewService;
    }

    public ProfileSummary summarize(int userId) {
        User user = userDao.findById(userId)
                .orElseThrow(() -> new NotFoundException("用户不存在: id=" + userId));

        List<Item> published = itemDao.findBySeller(userId);
        int sold = (int) published.stream()
                .filter(item -> item.getStatus() == ItemStatus.SOLD)
                .count();

        List<FlowRecord> flows = flowRecordDao.findByParticipant(userId);
        int completedAsBuyer = (int) flows.stream()
                .filter(flow -> flow.getStatus() == FlowStatus.COMPLETED
                        && flow.getBuyerId() == userId)
                .count();
        int completedAsSeller = (int) flows.stream()
                .filter(flow -> flow.getStatus() == FlowStatus.COMPLETED
                        && flow.getSellerId() == userId)
                .count();

        List<Review> reviews = reviewService.listReceived(userId);
        return new ProfileSummary(user, published.size(), sold, completedAsBuyer,
                completedAsSeller, favoriteDao.findItemIdsByUser(userId).size(),
                reviewService.averageRating(userId), reviews.size(), reviews);
    }
}
