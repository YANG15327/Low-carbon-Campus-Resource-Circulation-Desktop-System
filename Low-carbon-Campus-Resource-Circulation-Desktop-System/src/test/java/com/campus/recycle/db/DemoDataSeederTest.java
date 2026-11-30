package com.campus.recycle.db;

import com.campus.recycle.TestDatabaseSupport;
import com.campus.recycle.dao.UserDao;
import com.campus.recycle.model.User;
import com.campus.recycle.service.UserService;
import com.campus.recycle.util.DBManager;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 演示数据初始化测试：验证物品、照片、账号与流转记录均正确写入，且初始化幂等。
 */
class DemoDataSeederTest extends TestDatabaseSupport {

    @Test
    void seedsItemsWithRealPhotosAndRelatedRecords() throws Exception {
        DatabaseInitializer.seed();

        try (Connection connection = DBManager.getInstance().getConnection();
             Statement statement = connection.createStatement()) {
            assertEquals(20, count(statement, "SELECT COUNT(*) FROM item"));
            assertEquals(20, count(statement, "SELECT COUNT(*) FROM item_image"),
                    "每件演示物品都应有一张照片");
            assertEquals(8, count(statement, "SELECT COUNT(*) FROM user"), "1 个管理员 + 7 个学生");
            assertEquals(6, count(statement, "SELECT COUNT(*) FROM flow_record"));
            assertEquals(6, count(statement, "SELECT COUNT(*) FROM review"));
            assertEquals(15, count(statement, "SELECT COUNT(*) FROM favorite"));
            assertEquals(4, count(statement, "SELECT COUNT(DISTINCT status) FROM item"));

            try (ResultSet images = statement.executeQuery("SELECT data FROM item_image")) {
                while (images.next()) {
                    byte[] data = images.getBytes(1);
                    assertTrue(data.length > 20_000, "演示照片应是真实照片，而不是占位图");
                    assertEquals((byte) 0xFF, data[0], "JPEG SOI 首字节");
                    assertEquals((byte) 0xD8, data[1], "JPEG SOI 次字节");
                }
            }
        }
    }

    @Test
    void seedingIsIdempotentAndDemoAccountCanLogIn() {
        DatabaseInitializer.seed();
        assertEquals(0, DemoDataSeeder.seed(), "已有物品数据时应跳过，避免重复插入");

        User user = new UserService(new UserDao())
                .login("linxiaoyu", DemoDataSeeder.DEMO_PASSWORD);
        assertEquals("林小雨", user.getNickname());
    }

    private static int count(Statement statement, String sql) throws Exception {
        try (ResultSet result = statement.executeQuery(sql)) {
            return result.next() ? result.getInt(1) : -1;
        }
    }
}
