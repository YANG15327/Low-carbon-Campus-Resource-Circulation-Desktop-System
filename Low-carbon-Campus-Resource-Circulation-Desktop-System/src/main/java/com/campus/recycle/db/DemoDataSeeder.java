package com.campus.recycle.db;

import com.campus.recycle.exception.DataAccessException;
import com.campus.recycle.util.DBManager;
import com.campus.recycle.util.PasswordUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 演示数据初始化器：写入一批带真实照片的校园闲置物品、学生账号、收藏与流转记录。
 *
 * <p>物品照片以 JPEG 形式随程序打包在 {@code /demo} 资源目录中，启动时写入
 * {@code item_image} 表的 BLOB 字段，因此无需联网即可在界面中看到真实照片。</p>
 *
 * <p>幂等：仅当 {@code item} 表为空时写入；已有物品数据时直接跳过，不会覆盖用户
 * 自己发布的内容。也可以单独执行本类的 {@code main} 方法为现有数据库补数据：</p>
 *
 * <pre>{@code mvn -Pseed-demo exec:java}</pre>
 */
public final class DemoDataSeeder {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    /** 全部演示学生账号的初始密码。 */
    public static final String DEMO_PASSWORD = "campus2026";

    private static final String IMAGE_DIR = "/demo/";
    private static final String SEED_TIME = "2026-09-01 09:00:00";

    /** 演示学生账号（nickname、邮箱、信用分）；王浩然信用分低于 80，用于演示受限状态。 */
    private static final List<DemoUser> USERS = List.of(
            new DemoUser("linxiaoyu", "林小雨", "linxiaoyu@campus.edu.cn", 96),
            new DemoUser("chenzihao", "陈子豪", "chenzihao@campus.edu.cn", 100),
            new DemoUser("suwan", "苏婉", "suwan@campus.edu.cn", 98),
            new DemoUser("wanghaoran", "王浩然", "wanghaoran@campus.edu.cn", 78),
            new DemoUser("zhaomin", "赵敏", "zhaomin@campus.edu.cn", 92),
            new DemoUser("zhouzhou", "周舟", "zhouzhou@campus.edu.cn", 95),
            new DemoUser("lisiyuan", "李思远", "lisiyuan@campus.edu.cn", 100));

    /** 20 件闲置物品，每件配一张随包图片。 */
    private static final List<DemoItem> ITEMS = List.of(
            new DemoItem("gaoshu", "01-gaoshu.jpg", "linxiaoyu", "教材书籍",
                    "高等数学（同济第七版）上下册",
                    "上下册一套，上册有少量铅笔笔记已擦除，下册基本全新，无缺页。适合大一新生或考研复习。",
                    25.00, "SOLD", "高等数学,考研,教材", "2026-09-12 10:24:00"),
            new DemoItem("cprimer", "02-c-primer-plus.jpg", "chenzihao", "教材书籍",
                    "C++ Primer Plus（第6版）中文版",
                    "只翻过前六章，书角有轻微磨损，内页干净无划线，附随书源码下载地址。",
                    38.00, "AVAILABLE", "C++,编程,教材", "2026-09-20 19:05:00"),
            new DemoItem("sapiens", "03-sapiens.jpg", "suwan", "教材书籍",
                    "人类简史：从动物到上帝",
                    "精装版，读完一遍，无笔记无折角，书脊完好。宿舍自提或校内跑腿。",
                    22.00, "AVAILABLE", "人文,课外书,精装", "2026-09-26 15:40:00"),
            new DemoItem("santi", "04-three-body.jpg", "wanghaoran", "教材书籍",
                    "三体全集（三册）",
                    "三册全套，九成新，仅第一册有几处荧光笔标记。已被学妹预订，周末面交。",
                    45.00, "RESERVED", "科幻,刘慈欣,全集", "2026-10-02 21:12:00"),
            new DemoItem("linalg", "05-linear-algebra.jpg", "zhaomin", "教材书籍",
                    "线性代数附册 学习辅导与习题全解",
                    "同济版配套辅导，重点章节有详细批注，习题答案完整，适合期末突击。",
                    12.00, "AVAILABLE", "线性代数,辅导书,同济", "2026-10-08 09:30:00"),
            new DemoItem("xm4", "06-sony-wh1000xm4.jpg", "chenzihao", "数码配件",
                    "索尼 WH-1000XM4 头戴式降噪耳机",
                    "2023 年购入，通勤和自习都在用，降噪正常，耳罩无脱皮，附原装收纳包和音频线。可当面试听。",
                    899.00, "AVAILABLE", "降噪耳机,索尼,蓝牙", "2026-10-11 20:18:00"),
            new DemoItem("g304", "07-logitech-g304.jpg", "zhouzhou", "数码配件",
                    "罗技 G304 无线鼠标",
                    "毕业出，刚换过新电池，微动无连击，滚轮正常，含 USB 接收器。打游戏和办公都够用。",
                    99.00, "AVAILABLE", "鼠标,无线,罗技", "2026-10-15 13:02:00"),
            new DemoItem("gan65", "08-ugreen-gan-65w.jpg", "linxiaoyu", "数码配件",
                    "绿联 65W 氮化镓充电器",
                    "一个头同时充笔记本和手机，体积小，出差必备。几乎全新，箱说全。",
                    59.00, "SOLD", "充电器,氮化镓,65W", "2026-10-18 08:45:00"),
            new DemoItem("usb64", "09-kingston-usb.jpg", "lisiyuan", "数码配件",
                    "金士顿 64GB USB 3.2 U盘",
                    "只拷过课件和论文，读写正常，已格式化。挂绳有点旧，不影响使用。",
                    25.00, "AVAILABLE", "U盘,64G,金士顿", "2026-10-22 16:26:00"),
            new DemoItem("keyboard", "10-mechanical-keyboard.jpg", "wanghaoran", "数码配件",
                    "珂芝 K87 机械键盘（茶轴）",
                    "白蓝配色，茶轴手感清脆不吵，键帽无打油，支持三模连接。宿舍用很合适。",
                    129.00, "AVAILABLE", "机械键盘,茶轴,87键", "2026-10-25 22:07:00"),
            new DemoItem("kindle", "11-kindle-paperwhite.jpg", "suwan", "数码配件",
                    "Kindle Paperwhite 电子书阅读器（8GB）",
                    "看书神器，屏幕无划痕，背光正常，送原装保护套。考研党用来读文献也方便。",
                    299.00, "AVAILABLE", "Kindle,电纸书,阅读", "2026-10-28 11:33:00"),
            new DemoItem("yonex", "12-yonex-racket.jpg", "zhaomin", "文体用品",
                    "尤尼克斯 天斧系列 羽毛球拍（4U）",
                    "4U 重量，拉 24 磅线，拍框无磕碰，附拍套和两条手胶。约球随时可试拍。",
                    180.00, "AVAILABLE", "羽毛球拍,尤尼克斯,4U", "2026-10-30 18:50:00"),
            new DemoItem("spalding", "13-spalding-basketball.jpg", "zhouzhou", "文体用品",
                    "斯伯丁 TF-1000 篮球（7 号）",
                    "室内木地板用过几次，表皮无明显磨损，气足。送打气筒和球袋。",
                    85.00, "SOLD", "篮球,斯伯丁,7号", "2026-11-02 17:14:00"),
            new DemoItem("mat", "14-yoga-mat.jpg", "linxiaoyu", "文体用品",
                    "加厚防滑瑜伽垫（183×80cm）",
                    "买来练了几次，TPE 材质无异味，附收纳带。已下架，先留着自己用。",
                    30.00, "REMOVED", "瑜伽垫,健身,加厚", "2026-11-05 07:58:00"),
            new DemoItem("lamp", "15-mijia-desk-lamp.jpg", "lisiyuan", "生活物资",
                    "米家台灯 2 Lite（三档调光）",
                    "宿舍书桌用了一学期，三档色温，无频闪，底座无划痕。",
                    69.00, "AVAILABLE", "台灯,护眼,米家", "2026-11-08 21:40:00"),
            new DemoItem("thermos", "16-thermos-bottle.jpg", "suwan", "生活物资",
                    "膳魔师 500ml 保温杯",
                    "保温效果依旧，早上装的热水到中午还烫，杯身无磕碰，已消毒。",
                    55.00, "AVAILABLE", "保温杯,膳魔师,500ml", "2026-11-12 09:16:00"),
            new DemoItem("desk", "17-bed-desk.jpg", "wanghaoran", "生活物资",
                    "床上折叠小桌板",
                    "实木贴面，可折叠收纳，桌面无划痕，承重稳。冬天窝在被窝里赶 ddl 神器。",
                    35.00, "AVAILABLE", "折叠桌,床上,宿舍", "2026-11-15 20:02:00"),
            new DemoItem("backpack", "18-drawstring-backpack.jpg", "zhaomin", "生活物资",
                    "轻便抽绳双肩包",
                    "日常上课装书和电脑都够，抽绳收口，肩带可调。洗过一次，无破损。",
                    45.00, "AVAILABLE", "双肩包,抽绳,通勤", "2026-11-18 12:37:00"),
            new DemoItem("fan", "19-desk-fan.jpg", "zhouzhou", "生活物资",
                    "桌面静音小风扇（USB 供电）",
                    "三档风力，可 USB 供电，声音很小，适合宿舍桌面。扇叶已清洁。",
                    19.00, "AVAILABLE", "小风扇,静音,USB", "2026-11-21 19:25:00"),
            new DemoItem("giant", "20-giant-bike.jpg", "chenzihao", "其他",
                    "捷安特 ATX 山地自行车（M 码）",
                    "毕业出，M 码车架，变速和刹车都刚保养过，送车锁。仅限校内自提，可试骑。",
                    680.00, "RESERVED", "自行车,捷安特,山地车", "2026-11-24 16:48:00"));

    /** 收藏关系（用户名 → 物品 slug）。 */
    private static final List<String[]> FAVORITES = List.of(
            new String[]{"linxiaoyu", "xm4"}, new String[]{"linxiaoyu", "kindle"},
            new String[]{"linxiaoyu", "giant"}, new String[]{"chenzihao", "sapiens"},
            new String[]{"chenzihao", "lamp"}, new String[]{"chenzihao", "backpack"},
            new String[]{"suwan", "xm4"}, new String[]{"suwan", "desk"},
            new String[]{"wanghaoran", "fan"}, new String[]{"zhaomin", "cprimer"},
            new String[]{"zhaomin", "thermos"}, new String[]{"zhouzhou", "sapiens"},
            new String[]{"zhouzhou", "keyboard"}, new String[]{"lisiyuan", "g304"},
            new String[]{"lisiyuan", "giant"});

    /** 流转记录：成交 / 预订 / 取消，成交记录附带双方互评。 */
    private static final List<DemoFlow> FLOWS = List.of(
            new DemoFlow("gaoshu", "suwan", "linxiaoyu", "COMPLETED",
                    "2026-09-18 12:10:00", "2026-09-19 09:20:00",
                    5, "书很干净，学姐还送了笔记，超值！",
                    5, "爽快，当面交易很顺利。"),
            new DemoFlow("gan65", "zhouzhou", "linxiaoyu", "COMPLETED",
                    "2026-10-06 18:42:00", "2026-10-07 11:05:00",
                    5, "充电器几乎全新，比官网便宜一半。",
                    5, "准时到，沟通愉快。"),
            new DemoFlow("spalding", "lisiyuan", "zhouzhou", "COMPLETED",
                    "2026-10-21 15:30:00", "2026-10-22 10:15:00",
                    4, "球有点旧但手感不错，价格合适。",
                    5, "很爽快的学弟，还帮我带走了旧球袋。"),
            new DemoFlow("santi", "linxiaoyu", "wanghaoran", "PENDING",
                    "2026-11-28 20:06:00", null, 0, null, 0, null),
            new DemoFlow("giant", "zhaomin", "chenzihao", "PENDING",
                    "2026-11-29 13:48:00", null, 0, null, 0, null),
            new DemoFlow("mat", "suwan", "linxiaoyu", "CANCELLED",
                    "2026-11-06 10:22:00", null, 0, null, 0, null));

    private DemoDataSeeder() {
        // 工具类，禁止实例化
    }

    /**
     * 写入演示数据，返回新增物品数量。
     *
     * @return 实际写入的物品数；若表中已有物品则返回 0
     */
    public static int seed() {
        Connection connection = DBManager.getInstance().getConnection();
        if (count(connection, "SELECT COUNT(*) FROM item") > 0) {
            log.info("检测到已有物品数据，跳过演示数据初始化");
            return 0;
        }
        boolean autoCommit = true;
        try {
            autoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);

            Map<String, Integer> userIds = insertUsers(connection);
            Map<String, Integer> categoryIds = loadCategoryIds(connection);
            if (categoryIds.isEmpty()) {
                throw new DataAccessException("缺少默认分类，无法写入演示数据", null);
            }
            Map<String, Integer> itemIds = insertItems(connection, userIds, categoryIds);
            int favorites = insertFavorites(connection, userIds, itemIds);
            int flows = insertFlows(connection, userIds, itemIds);

            connection.commit();
            log.info("演示数据初始化完成：{} 位学生、{} 件物品（均含真实照片）、{} 条收藏、{} 条流转记录",
                    userIds.size(), itemIds.size(), favorites, flows);
            return itemIds.size();
        } catch (SQLException | IOException e) {
            rollbackQuietly(connection);
            throw new DataAccessException("初始化演示数据失败", e);
        } finally {
            restoreAutoCommit(connection, autoCommit);
        }
    }

    /** 命令行入口：为当前工作目录下的 campus_recycle.db 补齐演示数据。 */
    public static void main(String[] args) {
        try {
            DatabaseInitializer.initSchema();
            DatabaseInitializer.seed();
            System.out.println("演示数据写入完成，物品总数："
                    + count(DBManager.getInstance().getConnection(), "SELECT COUNT(*) FROM item"));
        } finally {
            DBManager.getInstance().close();
        }
    }

    private static Map<String, Integer> insertUsers(Connection connection) throws SQLException {
        Map<String, Integer> ids = new HashMap<>();
        for (DemoUser user : USERS) {
            Integer existing = findUserId(connection, user.username());
            if (existing != null) {
                ids.put(user.username(), existing);
                continue;
            }
            String salt = PasswordUtil.generateSalt();
            String hash = PasswordUtil.hash(DEMO_PASSWORD, salt);
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO user (username, password_hash, salt, role, credit_score, "
                            + "nickname, email, created_at) VALUES (?, ?, ?, 'STUDENT', ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, user.username());
                ps.setString(2, hash);
                ps.setString(3, salt);
                ps.setInt(4, user.creditScore());
                ps.setString(5, user.nickname());
                ps.setString(6, user.email());
                ps.setString(7, SEED_TIME);
                ps.executeUpdate();
                ids.put(user.username(), generatedKey(ps));
            }
        }
        return ids;
    }

    private static Integer findUserId(Connection connection, String username) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT id FROM user WHERE username = ?")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : null;
            }
        }
    }

    private static Map<String, Integer> loadCategoryIds(Connection connection) throws SQLException {
        Map<String, Integer> ids = new HashMap<>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT id, name FROM category");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ids.put(rs.getString("name"), rs.getInt("id"));
            }
        }
        return ids;
    }

    private static Map<String, Integer> insertItems(Connection connection,
                                                    Map<String, Integer> userIds,
                                                    Map<String, Integer> categoryIds)
            throws SQLException, IOException {
        Map<String, Integer> ids = new HashMap<>();
        for (DemoItem item : ITEMS) {
            Integer sellerId = userIds.get(item.seller());
            Integer categoryId = categoryIds.get(item.category());
            if (sellerId == null || categoryId == null) {
                throw new DataAccessException("演示资料来源无效: " + item.slug(), null);
            }
            int itemId;
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO item (seller_id, category_id, name, description, price, status, "
                            + "tags, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, sellerId);
                ps.setInt(2, categoryId);
                ps.setString(3, item.name());
                ps.setString(4, item.description());
                ps.setDouble(5, item.price());
                ps.setString(6, item.status());
                ps.setString(7, item.tags());
                ps.setString(8, item.createdAt());
                ps.setString(9, item.createdAt());
                ps.executeUpdate();
                itemId = generatedKey(ps);
            }
            insertImage(connection, itemId, item.image());
            ids.put(item.slug(), itemId);
        }
        return ids;
    }

    private static void insertImage(Connection connection, int itemId, String resourceName)
            throws SQLException, IOException {
        byte[] data;
        try (InputStream input = DemoDataSeeder.class.getResourceAsStream(IMAGE_DIR + resourceName)) {
            if (input == null) {
                throw new IOException("缺少演示图片资源: " + IMAGE_DIR + resourceName);
            }
            data = input.readAllBytes();
        }
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT OR REPLACE INTO item_image (item_id, content_type, data, updated_at) "
                        + "VALUES (?, 'image/jpeg', ?, datetime('now', 'localtime'))")) {
            ps.setInt(1, itemId);
            ps.setBytes(2, data);
            ps.executeUpdate();
        }
    }

    private static int insertFavorites(Connection connection,
                                       Map<String, Integer> userIds,
                                       Map<String, Integer> itemIds) throws SQLException {
        int count = 0;
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT OR IGNORE INTO favorite (user_id, item_id, created_at) VALUES (?, ?, ?)")) {
            for (String[] favorite : FAVORITES) {
                ps.setInt(1, userIds.get(favorite[0]));
                ps.setInt(2, itemIds.get(favorite[1]));
                ps.setString(3, "2026-11-27 21:00:00");
                count += ps.executeUpdate();
            }
        }
        return count;
    }

    private static int insertFlows(Connection connection,
                                   Map<String, Integer> userIds,
                                   Map<String, Integer> itemIds) throws SQLException {
        int count = 0;
        for (DemoFlow flow : FLOWS) {
            int flowId;
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO flow_record (item_id, buyer_id, seller_id, status, created_at, "
                            + "completed_at) VALUES (?, ?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, itemIds.get(flow.itemSlug()));
                ps.setInt(2, userIds.get(flow.buyer()));
                ps.setInt(3, userIds.get(flow.seller()));
                ps.setString(4, flow.status());
                ps.setString(5, flow.createdAt());
                ps.setString(6, flow.completedAt());
                ps.executeUpdate();
                flowId = generatedKey(ps);
            }
            count++;
            if ("COMPLETED".equals(flow.status())) {
                insertReview(connection, flowId, userIds.get(flow.buyer()),
                        userIds.get(flow.seller()), flow.buyerRating(), flow.buyerComment(),
                        flow.completedAt());
                insertReview(connection, flowId, userIds.get(flow.seller()),
                        userIds.get(flow.buyer()), flow.sellerRating(), flow.sellerComment(),
                        flow.completedAt());
            }
        }
        return count;
    }

    private static void insertReview(Connection connection, int flowId, int reviewerId,
                                     int revieweeId, int rating, String comment, String time)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO review (flow_record_id, reviewer_id, reviewee_id, rating, comment, "
                        + "created_at) VALUES (?, ?, ?, ?, ?, ?)")) {
            ps.setInt(1, flowId);
            ps.setInt(2, reviewerId);
            ps.setInt(3, revieweeId);
            ps.setInt(4, rating);
            ps.setString(5, comment);
            ps.setString(6, time);
            ps.executeUpdate();
        }
    }

    private static int generatedKey(PreparedStatement ps) throws SQLException {
        try (ResultSet keys = ps.getGeneratedKeys()) {
            return keys.next() ? keys.getInt(1) : -1;
        }
    }

    private static int count(Connection connection, String sql) {
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException("统计演示数据失败: " + sql, e);
        }
    }

    private static void rollbackQuietly(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException e) {
            log.warn("回滚演示数据失败", e);
        }
    }

    private static void restoreAutoCommit(Connection connection, boolean autoCommit) {
        try {
            connection.setAutoCommit(autoCommit);
        } catch (SQLException e) {
            log.warn("恢复自动提交失败", e);
        }
    }

    private record DemoUser(String username, String nickname, String email, int creditScore) {
    }

    private record DemoItem(String slug, String image, String seller, String category, String name,
                            String description, double price, String status, String tags,
                            String createdAt) {
    }

    private record DemoFlow(String itemSlug, String buyer, String seller, String status,
                            String createdAt, String completedAt,
                            int buyerRating, String buyerComment,
                            int sellerRating, String sellerComment) {
    }
}
