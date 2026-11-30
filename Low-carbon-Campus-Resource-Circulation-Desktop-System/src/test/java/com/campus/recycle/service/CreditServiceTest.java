package com.campus.recycle.service;

import com.campus.recycle.TestDatabaseSupport;
import com.campus.recycle.dao.UserDao;
import com.campus.recycle.exception.NotFoundException;
import com.campus.recycle.exception.ValidationException;
import com.campus.recycle.model.User;
import com.campus.recycle.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CreditServiceTest extends TestDatabaseSupport {

    private final UserDao userDao = new UserDao();
    private final CreditService creditService = new CreditService(userDao);
    private int userId;

    @BeforeEach
    void setUpData() {
        userId = userDao.insert(new User(null, "student", "h", "s", UserRole.STUDENT, 100,
                null, null, null));
    }

    @Test
    void scoreIsCappedAt100() {
        assertEquals(100, creditService.applyDelta(userId, 10));
    }

    @Test
    void scoreNeverDropsBelowZero() {
        userDao.updateCreditScore(userId, 3);

        assertEquals(0, creditService.applyDelta(userId, -10));
    }

    @Test
    void restrictedBelowThreshold() {
        userDao.updateCreditScore(userId, CreditService.LOW_CREDIT_THRESHOLD - 1);

        assertTrue(creditService.isRestricted(userId));
        assertThrows(ValidationException.class, () -> creditService.requireTradeCredit(userId));
    }

    @Test
    void allowedAtThreshold() {
        userDao.updateCreditScore(userId, CreditService.LOW_CREDIT_THRESHOLD);

        assertFalse(creditService.isRestricted(userId));
        creditService.requireTradeCredit(userId);
        assertEquals(CreditService.LOW_CREDIT_THRESHOLD, creditService.scoreOf(userId));
    }

    @Test
    void reviewDeltaIsRewardOriented() {
        assertEquals(4, CreditService.reviewDelta(5));
        assertEquals(2, CreditService.reviewDelta(4));
        assertEquals(0, CreditService.reviewDelta(3));
        assertEquals(-1, CreditService.reviewDelta(2));
        assertEquals(-2, CreditService.reviewDelta(1));
    }

    @Test
    void levelReflectsScoreRange() {
        assertEquals("优秀", creditService.levelOf(95));
        assertEquals("良好", creditService.levelOf(80));
        assertEquals("受限", creditService.levelOf(79));
    }

    @Test
    void unknownUserIsRejected() {
        assertThrows(NotFoundException.class, () -> creditService.scoreOf(9999));
    }
}
