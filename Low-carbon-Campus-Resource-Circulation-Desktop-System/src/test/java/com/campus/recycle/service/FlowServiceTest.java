package com.campus.recycle.service;

import com.campus.recycle.TestDatabaseSupport;
import com.campus.recycle.dao.CategoryDao;
import com.campus.recycle.dao.FlowRecordDao;
import com.campus.recycle.dao.ItemDao;
import com.campus.recycle.dao.UserDao;
import com.campus.recycle.exception.PermissionDeniedException;
import com.campus.recycle.exception.ValidationException;
import com.campus.recycle.model.Category;
import com.campus.recycle.model.FlowRecord;
import com.campus.recycle.model.FlowStatus;
import com.campus.recycle.model.Item;
import com.campus.recycle.model.ItemStatus;
import com.campus.recycle.model.User;
import com.campus.recycle.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FlowServiceTest extends TestDatabaseSupport {

    private final UserDao userDao = new UserDao();
    private final CategoryDao categoryDao = new CategoryDao();
    private final ItemDao itemDao = new ItemDao();
    private final FlowRecordDao flowRecordDao = new FlowRecordDao();
    private final CreditService creditService = new CreditService(userDao);
    private final FlowService flowService = new FlowService(flowRecordDao, itemDao, userDao, creditService);

    private int sellerId;
    private int buyerId;
    private int otherId;
    private int itemId;

    @BeforeEach
    void setUpData() {
        sellerId = userDao.insert(new User(null, "seller", "h", "s", UserRole.STUDENT, 100, null, null, null));
        buyerId = userDao.insert(new User(null, "buyer", "h", "s", UserRole.STUDENT, 100, null, null, null));
        otherId = userDao.insert(new User(null, "other", "h", "s", UserRole.STUDENT, 100, null, null, null));
        int categoryId = categoryDao.insert(new Category(null, "教材书籍", ""));
        itemId = itemDao.insert(new Item(null, sellerId, categoryId, "高等数学", "", 20.0,
                ItemStatus.AVAILABLE, List.of(), null, null));
    }

    @Test
    void reserveCreatesPendingRecordAndMarksItemReserved() {
        FlowRecord record = flowService.reserve(itemId, buyerId);

        assertEquals(FlowStatus.PENDING, record.getStatus());
        assertEquals(buyerId, record.getBuyerId());
        assertEquals(sellerId, record.getSellerId());
        assertEquals(ItemStatus.RESERVED, itemDao.findById(itemId).orElseThrow().getStatus());
    }

    @Test
    void cannotReserveOwnItem() {
        assertThrows(ValidationException.class, () -> flowService.reserve(itemId, sellerId));
    }

    @Test
    void cannotReserveItemAlreadyPending() {
        flowService.reserve(itemId, buyerId);

        assertThrows(ValidationException.class, () -> flowService.reserve(itemId, otherId));
    }

    @Test
    void purchaseAvailableItemCompletesFlowAndMarksSold() {
        FlowRecord record = flowService.purchase(itemId, buyerId);

        assertEquals(FlowStatus.COMPLETED, record.getStatus());
        assertNotNull(record.getCompletedAt());
        assertEquals(ItemStatus.SOLD, itemDao.findById(itemId).orElseThrow().getStatus());
    }

    @Test
    void purchaseReservedItemBySameBuyerCompletesReservation() {
        FlowRecord reservation = flowService.reserve(itemId, buyerId);

        FlowRecord completed = flowService.purchase(itemId, buyerId);

        assertEquals(reservation.getId(), completed.getId());
        assertEquals(FlowStatus.COMPLETED, completed.getStatus());
        assertEquals(ItemStatus.SOLD, itemDao.findById(itemId).orElseThrow().getStatus());
    }

    @Test
    void purchaseReservedItemByAnotherBuyerIsRejected() {
        flowService.reserve(itemId, buyerId);

        assertThrows(ValidationException.class, () -> flowService.purchase(itemId, otherId));
    }

    @Test
    void cancelReservationRestoresItemToAvailable() {
        FlowRecord reservation = flowService.reserve(itemId, buyerId);

        flowService.cancel(reservation.getId(), buyerId);

        assertEquals(FlowStatus.CANCELLED,
                flowRecordDao.findById(reservation.getId()).orElseThrow().getStatus());
        assertEquals(ItemStatus.AVAILABLE, itemDao.findById(itemId).orElseThrow().getStatus());
    }

    @Test
    void cancelByNonParticipantIsDenied() {
        FlowRecord reservation = flowService.reserve(itemId, buyerId);

        assertThrows(PermissionDeniedException.class,
                () -> flowService.cancel(reservation.getId(), otherId));
    }

    @Test
    void cannotCancelCompletedFlow() {
        FlowRecord purchase = flowService.purchase(itemId, buyerId);

        assertThrows(ValidationException.class, () -> flowService.cancel(purchase.getId(), buyerId));
    }

    @Test
    void listMineReturnsFlowsForBothBuyerAndSeller() {
        FlowRecord reservation = flowService.reserve(itemId, buyerId);

        assertEquals(1, flowService.listMine(buyerId).size());
        assertEquals(reservation.getId(), flowService.listMine(sellerId).get(0).getId());
    }

    @Test
    void completingTradeRewardsBothParties() {
        userDao.updateCreditScore(buyerId, 90);
        userDao.updateCreditScore(sellerId, 90);

        flowService.purchase(itemId, buyerId);

        assertEquals(90 + CreditService.TRADE_COMPLETED_REWARD,
                userDao.findById(buyerId).orElseThrow().getCreditScore());
        assertEquals(90 + CreditService.TRADE_COMPLETED_REWARD,
                userDao.findById(sellerId).orElseThrow().getCreditScore());
    }

    @Test
    void cancellingReservationPenalizesCanceller() {
        FlowRecord reservation = flowService.reserve(itemId, buyerId);

        flowService.cancel(reservation.getId(), buyerId);

        assertEquals(100 - CreditService.CANCEL_PENALTY,
                userDao.findById(buyerId).orElseThrow().getCreditScore());
        assertEquals(100, userDao.findById(sellerId).orElseThrow().getCreditScore());
    }

    @Test
    void lowCreditUserCannotReserveOrPurchase() {
        userDao.updateCreditScore(buyerId, CreditService.LOW_CREDIT_THRESHOLD - 1);

        assertThrows(ValidationException.class, () -> flowService.reserve(itemId, buyerId));
        assertThrows(ValidationException.class, () -> flowService.purchase(itemId, buyerId));
    }}
