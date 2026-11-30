package com.campus.recycle.service;

import com.campus.recycle.TestDatabaseSupport;
import com.campus.recycle.dao.CategoryDao;
import com.campus.recycle.dao.FavoriteDao;
import com.campus.recycle.dao.FlowRecordDao;
import com.campus.recycle.dao.ItemDao;
import com.campus.recycle.dao.ReviewDao;
import com.campus.recycle.dao.UserDao;
import com.campus.recycle.model.Category;
import com.campus.recycle.model.FlowRecord;
import com.campus.recycle.model.FlowStatus;
import com.campus.recycle.model.Item;
import com.campus.recycle.model.ItemStatus;
import com.campus.recycle.model.ProfileSummary;
import com.campus.recycle.model.User;
import com.campus.recycle.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProfileServiceTest extends TestDatabaseSupport {

    private final UserDao userDao = new UserDao();
    private final CategoryDao categoryDao = new CategoryDao();
    private final ItemDao itemDao = new ItemDao();
    private final FlowRecordDao flowRecordDao = new FlowRecordDao();
    private final FavoriteDao favoriteDao = new FavoriteDao();
    private final CreditService creditService = new CreditService(userDao);
    private final ReviewService reviewService =
            new ReviewService(new ReviewDao(), flowRecordDao, userDao, creditService,
                    new com.campus.recycle.dao.RefundDao());
    private final ProfileService profileService =
            new ProfileService(userDao, itemDao, flowRecordDao, favoriteDao, reviewService);

    private int sellerId;
    private int buyerId;

    @BeforeEach
    void setUpData() {
        sellerId = userDao.insert(new User(null, "seller", "h", "s", UserRole.STUDENT, 90,
                "卖家小铺", null, null));
        buyerId = userDao.insert(new User(null, "buyer", "h", "s", UserRole.STUDENT, 100,
                null, null, null));
        int categoryId = categoryDao.insert(new Category(null, "教材书籍", ""));
        int soldItemId = itemDao.insert(new Item(null, sellerId, categoryId, "高等数学", "", 20.0,
                ItemStatus.SOLD, List.of(), null, null));
        itemDao.insert(new Item(null, sellerId, categoryId, "线性代数", "", 15.0,
                ItemStatus.AVAILABLE, List.of(), null, null));
        favoriteDao.add(sellerId, soldItemId);
        int flowId = flowRecordDao.insert(new FlowRecord(null, soldItemId, buyerId, sellerId,
                FlowStatus.COMPLETED, null, LocalDateTime.now()));
        reviewService.submit(flowId, buyerId, 5, "很满意");
    }

    @Test
    void profileSummarizesDataAndCreditReward() {
        ProfileSummary profile = profileService.summarize(sellerId);

        assertEquals("卖家小铺", profile.getUser().getNickname());
        assertEquals(2, profile.getPublishedItems());
        assertEquals(1, profile.getSoldItems());
        assertEquals(0, profile.getCompletedAsBuyer());
        assertEquals(1, profile.getCompletedAsSeller());
        assertEquals(1, profile.getFavoriteItems());
        assertEquals(1, profile.getReviewCount());
        assertEquals(5.0, profile.getAverageRating());
        assertEquals(1, profile.getReviews().size());
        assertEquals(90 + CreditService.REWARD_5_STAR,
                userDao.findById(sellerId).orElseThrow().getCreditScore());
    }
}
