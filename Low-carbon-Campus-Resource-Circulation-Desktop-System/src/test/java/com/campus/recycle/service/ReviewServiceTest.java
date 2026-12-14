package com.campus.recycle.service;

import com.campus.recycle.TestDatabaseSupport;
import com.campus.recycle.dao.CategoryDao;
import com.campus.recycle.dao.FlowRecordDao;
import com.campus.recycle.dao.ItemDao;
import com.campus.recycle.dao.ReviewDao;
import com.campus.recycle.dao.UserDao;
import com.campus.recycle.exception.PermissionDeniedException;
import com.campus.recycle.exception.ValidationException;
import com.campus.recycle.model.Category;
import com.campus.recycle.model.FlowRecord;
import com.campus.recycle.model.FlowStatus;
import com.campus.recycle.model.Item;
import com.campus.recycle.model.ItemStatus;
import com.campus.recycle.model.Review;
import com.campus.recycle.model.User;
import com.campus.recycle.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReviewServiceTest extends TestDatabaseSupport {

    private final UserDao userDao = new UserDao();
    private final CategoryDao categoryDao = new CategoryDao();
    private final ItemDao itemDao = new ItemDao();
    private final FlowRecordDao flowRecordDao = new FlowRecordDao();
    private final CreditService creditService = new CreditService(userDao);
    private final ReviewService reviewService =
            new ReviewService(new ReviewDao(), flowRecordDao, userDao, creditService,
                    new com.campus.recycle.dao.RefundDao());

    private int sellerId;
    private int buyerId;
    private int otherId;
    private int completedFlowId;
    private int pendingFlowId;

    @BeforeEach
    void setUpData() {
        sellerId = userDao.insert(new User(null, "seller", "h", "s", UserRole.STUDENT, 100, null, null, null));
        buyerId = userDao.insert(new User(null, "buyer", "h", "s", UserRole.STUDENT, 100, null, null, null));
        otherId = userDao.insert(new User(null, "other", "h", "s", UserRole.STUDENT, 100, null, null, null));
        int categoryId = categoryDao.insert(new Category(null, "教材书籍", ""));
        int itemId = itemDao.insert(new Item(null, sellerId, categoryId, "高等数学", "", 20.0,
                ItemStatus.SOLD, List.of(), null, null));
        completedFlowId = flowRecordDao.insert(new FlowRecord(null, itemId, buyerId, sellerId,
                FlowStatus.COMPLETED, null, LocalDateTime.now()));
        pendingFlowId = flowRecordDao.insert(new FlowRecord(null, itemId, buyerId, sellerId,
                FlowStatus.PENDING, null, null));
    }

    @Test
    void highRatingRewardsRevieweeWithCapAt100() {        Review review = reviewService.submit(completedFlowId, buyerId, 4, "还不错");

        assertEquals(sellerId, review.getRevieweeId());
        assertEquals(4, review.getRating());
        assertEquals("还不错", review.getComment());
        assertEquals(100, userDao.findById(sellerId).orElseThrow().getCreditScore());
    }

    @Test
    void fiveStarReviewRewardsMoreThanFourStar() {
        userDao.updateCreditScore(sellerId, 80);

        reviewService.submit(completedFlowId, buyerId, 5, "非常满意");

        assertEquals(80 + CreditService.REWARD_5_STAR,
                userDao.findById(sellerId).orElseThrow().getCreditScore());
    }

    @Test
    void negativeReviewOnlySlightlyPenalizesReviewee() {
        userDao.updateCreditScore(sellerId, 90);

        reviewService.submit(completedFlowId, buyerId, 2, "描述不符");

        assertEquals(90 - CreditService.PENALTY_2_STAR,
                userDao.findById(sellerId).orElseThrow().getCreditScore());
    }

    @Test
    void neutralReviewKeepsCreditScoreUnchanged() {
        userDao.updateCreditScore(sellerId, 88);

        reviewService.submit(completedFlowId, buyerId, 3, "一般");

        assertEquals(88, userDao.findById(sellerId).orElseThrow().getCreditScore());
    }

    @Test
    void bothSidesCanReviewEachOtherOnce() {
        reviewService.submit(completedFlowId, buyerId, 5, "卖家很好");
        reviewService.submit(completedFlowId, sellerId, 5, "买家爽快");

        assertTrue(reviewService.hasReviewed(completedFlowId, buyerId));
        assertTrue(reviewService.hasReviewed(completedFlowId, sellerId));
        assertEquals(2, reviewService.listForFlow(completedFlowId).size());
        assertEquals(100, userDao.findById(buyerId).orElseThrow().getCreditScore());
    }

    @Test
    void duplicateReviewIsRejected() {
        reviewService.submit(completedFlowId, buyerId, 5, "");

        assertThrows(ValidationException.class,
                () -> reviewService.submit(completedFlowId, buyerId, 3, "再评一次"));
    }

    @Test
    void nonParticipantCannotReview() {
        assertThrows(PermissionDeniedException.class,
                () -> reviewService.submit(completedFlowId, otherId, 5, ""));
    }

    @Test
    void cannotReviewPendingFlow() {
        assertThrows(ValidationException.class,
                () -> reviewService.submit(pendingFlowId, buyerId, 5, ""));
    }

    @Test
    void ratingMustBeBetweenOneAndFive() {
        assertThrows(ValidationException.class,
                () -> reviewService.submit(completedFlowId, buyerId, 0, ""));
        assertThrows(ValidationException.class,
                () -> reviewService.submit(completedFlowId, buyerId, 6, ""));
    }

    @Test
    void commentLengthIsLimited() {        assertThrows(ValidationException.class,
                () -> reviewService.submit(completedFlowId, buyerId, 5, "x".repeat(501)));
    }

    @Test
    void hasReviewedIsFalseBeforeReviewing() {
        assertFalse(reviewService.hasReviewed(completedFlowId, buyerId));
    }

    @Test
    void batchQueriesGroupReviewsAndReportReviewedFlows() {
        reviewService.submit(completedFlowId, buyerId, 5, "很好");

        Map<Integer, List<Review>> grouped = reviewService.listForFlows(
                List.of(completedFlowId, pendingFlowId));
        assertEquals(1, grouped.get(completedFlowId).size());
        assertFalse(grouped.containsKey(pendingFlowId));

        Set<Integer> reviewed = reviewService.reviewedFlowIds(
                buyerId, List.of(completedFlowId, pendingFlowId));
        assertEquals(Set.of(completedFlowId), reviewed);
        assertTrue(reviewService.reviewedFlowIds(otherId,
                List.of(completedFlowId)).isEmpty());
    }
}
