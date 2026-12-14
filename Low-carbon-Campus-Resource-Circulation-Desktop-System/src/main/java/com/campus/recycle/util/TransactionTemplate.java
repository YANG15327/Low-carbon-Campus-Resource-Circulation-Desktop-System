package com.campus.recycle.util;

import com.campus.recycle.exception.DataAccessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.function.Supplier;

/**
 * 事务模板（Template Method 模式）。
 *
 * <p>把「获取连接 → 关闭自动提交 → 执行 → 提交 / 回滚 → 恢复自动提交」的固定流程
 * 收敛到一处，业务方法只提供需要原子执行的工作内容。支持嵌套调用：内层直接加入
 * 外层事务，由最外层统一提交，避免子操作提前提交导致的不一致。</p>
 */
public final class TransactionTemplate {

    private static final Logger log = LoggerFactory.getLogger(TransactionTemplate.class);
    private static final ThreadLocal<Integer> DEPTH = ThreadLocal.withInitial(() -> 0);

    private TransactionTemplate() {
        // 工具类，禁止实例化
    }

    /** 在事务中执行有返回值的工作。 */
    public static <T> T execute(Supplier<T> work) {
        if (DEPTH.get() > 0) {
            return work.get();
        }
        Connection connection = DBManager.getInstance().getConnection();
        boolean autoCommit;
        try {
            autoCommit = connection.getAutoCommit();
        } catch (SQLException e) {
            throw new DataAccessException("读取事务状态失败", e);
        }
        DEPTH.set(1);
        try {
            connection.setAutoCommit(false);
            T result = work.get();
            connection.commit();
            return result;
        } catch (SQLException e) {
            rollback(connection);
            throw new DataAccessException("事务提交失败", e);
        } catch (RuntimeException | Error e) {
            rollback(connection);
            throw e;
        } finally {
            DEPTH.set(0);
            restoreAutoCommit(connection, autoCommit);
        }
    }

    /** 在事务中执行无返回值的工作。 */
    public static void execute(Runnable work) {
        execute(() -> {
            work.run();
            return null;
        });
    }

    private static void rollback(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException e) {
            log.warn("事务回滚失败", e);
        }
    }

    private static void restoreAutoCommit(Connection connection, boolean autoCommit) {
        try {
            connection.setAutoCommit(autoCommit);
        } catch (SQLException e) {
            log.warn("恢复自动提交失败", e);
        }
    }
}
