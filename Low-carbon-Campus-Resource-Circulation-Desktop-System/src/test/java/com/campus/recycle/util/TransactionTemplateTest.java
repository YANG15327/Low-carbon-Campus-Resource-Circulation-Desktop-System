package com.campus.recycle.util;

import com.campus.recycle.TestDatabaseSupport;
import com.campus.recycle.dao.UserDao;
import com.campus.recycle.model.User;
import com.campus.recycle.model.UserRole;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 事务模板测试：提交、回滚与嵌套事务。 */
class TransactionTemplateTest extends TestDatabaseSupport {

    private final UserDao userDao = new UserDao();

    @Test
    void commitsWhenWorkSucceeds() throws Exception {
        TransactionTemplate.execute(() -> insertUser("committed"));

        assertTrue(userDao.existsByUsername("committed"));
        assertTrue(DBManager.getInstance().getConnection().getAutoCommit());
    }

    @Test
    void rollsBackWhenWorkThrows() throws Exception {
        assertThrows(IllegalStateException.class, () -> TransactionTemplate.execute(() -> {
            insertUser("rolled-back");
            throw new IllegalStateException("模拟业务失败");
        }));

        assertFalse(userDao.existsByUsername("rolled-back"));
        assertTrue(DBManager.getInstance().getConnection().getAutoCommit());
    }

    @Test
    void nestedWorkJoinsOuterTransactionAndRollsBackTogether() throws Exception {
        assertThrows(IllegalStateException.class, () -> TransactionTemplate.execute(() -> {
            insertUser("outer-user");
            TransactionTemplate.execute(() -> insertUser("inner-user"));
            throw new IllegalStateException("外层失败");
        }));

        assertFalse(userDao.existsByUsername("outer-user"));
        assertFalse(userDao.existsByUsername("inner-user"));
    }

    @Test
    void nestedWorkCommitsWithOuterTransaction() {
        TransactionTemplate.execute(() -> {
            insertUser("outer-ok");
            TransactionTemplate.execute(() -> insertUser("inner-ok"));
        });

        assertTrue(userDao.existsByUsername("outer-ok"));
        assertTrue(userDao.existsByUsername("inner-ok"));
    }

    private void insertUser(String username) {
        userDao.insert(new User(null, username, "hash", "salt",
                UserRole.STUDENT, 100, username, null, null));
    }
}
