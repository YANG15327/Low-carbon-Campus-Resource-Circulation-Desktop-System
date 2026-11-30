package com.campus.recycle.service;

import com.campus.recycle.TestDatabaseSupport;
import com.campus.recycle.dao.CategoryDao;
import com.campus.recycle.dao.FlowRecordDao;
import com.campus.recycle.dao.ItemDao;
import com.campus.recycle.dao.RefundDao;
import com.campus.recycle.dao.ReviewDao;
import com.campus.recycle.dao.UserDao;
import com.campus.recycle.exception.PermissionDeniedException;
import com.campus.recycle.exception.ValidationException;
import com.campus.recycle.model.Category;
import com.campus.recycle.model.FlowRecord;
import com.campus.recycle.model.FlowStatus;
import com.campus.recycle.model.Item;
import com.campus.recycle.model.ItemStatus;
import com.campus.recycle.model.Refund;
import com.campus.recycle.model.User;
import com.campus.recycle.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RefundServiceTest extends TestDatabaseSupport {

    private final UserDao userDao = new UserDao();
    private final CategoryDao categoryDao = new CategoryDao();
    private final ItemDao itemDao = new ItemDao();
    private final FlowRecordDao flowRecordDao = new FlowRecordDao();
    private final RefundDao refundDao = new RefundDao();
    private final RefundService refundService = new RefundService(refundDao, flowRecordDao, itemDao);
    private final ReviewService reviewService = new ReviewService(new ReviewDao(),
            flowRecordDao, userDao, new CreditService(userDao), refundDao);

    private int sellerId;
    private int buyerId;
    private int otherId;
    private int itemId;
    private int flowId;

    @BeforeEach
    void setUpData() {
        sellerId = userDao.insert(new User(null, "seller", "h", "s", UserRole.STUDENT, 100, null, null, null));
        buyerId = userDao.insert(new User(null, "buyer", "h", "s", UserRole.STUDENT, 100, null, null, null));
        otherId = userDao.insert(new User(null, "other", "h", "s", UserRole.STUDENT, 100, null, null, null));
        int categoryId = categoryDao.insert(new Category(null, "教材书籍", ""));
        itemId = itemDao.insert(new Item(null, sellerId, categoryId, "高等数学", "", 20.0,
                ItemStatus.SOLD, List.of(), null, null));
        flowId = flowRecordDao.insert(new FlowRecord(null, itemId, buyerId, sellerId,
                FlowStatus.COMPLETED, null, LocalDateTime.now()));
    }

    @Test
    void refundWithinSevenDaysRestoresItemToAvailable() {
        Refund refund = refundService.request(flowId, buyerId, "不需要了");

        assertNotNull(refund.getId());
        assertEquals("不需要了", refund.getReason());
        assertTrue(refundService.isRefunded(flowId));
        assertEquals(ItemStatus.AVAILABLE, itemDao.findById(itemId).orElseThrow().getStatus());
    }

    @Test
    void refundDoesNotChangeCreditScore() {
        refundService.request(flowId, buyerId, "");

        assertEquals(100, userDao.findById(buyerId).orElseThrow().getCreditScore());
        assertEquals(100, userDao.findById(sellerId).orElseThrow().getCreditScore());
    }

    @Test
    void refundOutsideWindowIsRejected() {
        int expiredFlow = flowRecordDao.insert(new FlowRecord(null, itemId, buyerId, sellerId,
                FlowStatus.COMPLETED, null,
                LocalDateTime.now().minusDays(RefundService.REFUND_WINDOW_DAYS + 1)));

        assertThrows(ValidationException.class,
                () -> refundService.request(expiredFlow, buyerId, "过期了"));
        assertFalse(refundService.isRefunded(expiredFlow));
    }

    @Test
    void onlyBuyerCanRequestRefund() {
        assertThrows(PermissionDeniedException.class,
                () -> refundService.request(flowId, sellerId, ""));
        assertThrows(PermissionDeniedException.class,
                () -> refundService.request(flowId, otherId, ""));
    }

    @Test
    void cannotRefundTwice() {
        refundService.request(flowId, buyerId, "第一次");

        assertThrows(ValidationException.class,
                () -> refundService.request(flowId, buyerId, "第二次"));
    }

    @Test
    void cannotRefundUnfinishedFlow() {
        int pendingFlow = flowRecordDao.insert(new FlowRecord(null, itemId, buyerId, sellerId,
                FlowStatus.PENDING, null, null));

        assertThrows(ValidationException.class,
                () -> refundService.request(pendingFlow, buyerId, ""));
    }

    @Test
    void refundedFlowCannotBeReviewed() {
        refundService.request(flowId, buyerId, "");

        assertThrows(ValidationException.class,
                () -> reviewService.submit(flowId, buyerId, 5, "还想评价"));
    }

    @Test
    void refundWindowInfoReflectsRemainingDays() {
        FlowRecord flow = flowRecordDao.findById(flowId).orElseThrow();

        assertTrue(refundService.isRefundable(flow));
        assertEquals(RefundService.REFUND_WINDOW_DAYS, refundService.daysLeft(flow));
    }
}
