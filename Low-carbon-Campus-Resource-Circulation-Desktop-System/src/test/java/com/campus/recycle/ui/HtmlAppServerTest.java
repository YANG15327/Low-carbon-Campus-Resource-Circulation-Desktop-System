package com.campus.recycle.ui;

import com.campus.recycle.TestDatabaseSupport;
import com.campus.recycle.model.Category;
import com.campus.recycle.model.Item;
import com.campus.recycle.model.ItemSearchCriteria;
import com.campus.recycle.model.ItemStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HtmlAppServerTest extends TestDatabaseSupport {

    private static final String PNG_BASE64 =
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNkYAAAAAYAAjCB0C8AAAAASUVORK5CYII=";

    // 会话改为 Cookie 后，测试客户端也需要保存并回传 Set-Cookie
    private final HttpClient client = HttpClient.newBuilder()
            .cookieHandler(new CookieManager())
            .build();
    private AppServices services;
    private HtmlAppServer server;
    private String baseUrl;

    @BeforeEach
    protected void startServer() throws Exception {
        services = AppServices.initialize();
        server = new HtmlAppServer(services);
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getPort();
    }

    @AfterEach
    protected void stopServer() {
        server.stop();
    }

    @Test
    void sessionsAreIsolatedBetweenClientsAndLogoutInvalidates() throws Exception {
        HttpClient second = HttpClient.newBuilder()
                .cookieHandler(new CookieManager())
                .build();

        assertEquals(200, post("/api/login",
                "username=linxiaoyu&password=campus2026").statusCode());
        assertEquals(200, post(second, "/api/login",
                "username=admin&password=admin123").statusCode());

        assertTrue(get("/api/me").body().contains("linxiaoyu"));
        assertTrue(get(second, "/api/me").body().contains("admin"));

        assertEquals(200, post("/api/logout", "").statusCode());
        assertEquals("{}", get("/api/me").body());
        // 另一个会话不受影响
        assertTrue(get(second, "/api/me").body().contains("admin"));
    }

    @Test
    void listsCategoriesForFrontendFilters() throws Exception {
        HttpResponse<String> response = get("/api/categories");

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("教材书籍"));
        assertTrue(response.body().contains("\"id\":1"));
    }

    @Test
    void publishesItemThroughHttpApiAndListsIt() throws Exception {
        assertEquals(200, post("/api/login", "username=admin&password=admin123").statusCode());
        Category category = services.getCategoryService().findAll().get(0);

        HttpResponse<String> published = post("/api/items",
                "categoryId=" + category.getId()
                        + "&name=" + encode("测试台灯")
                        + "&description=" + encode("九成新")
                        + "&price=12.5"
                        + "&tags=" + encode("宿舍,照明"));

        assertEquals(200, published.statusCode());
        assertTrue(published.body().contains("\"name\":\"测试台灯\""));
        assertTrue(published.body().contains("\"status\":\"AVAILABLE\""));

        HttpResponse<String> listed = get("/api/items?status=AVAILABLE");
        assertEquals(200, listed.statusCode());
        assertTrue(listed.body().contains("测试台灯"));
        assertTrue(get("/api/items/mine").body().contains("测试台灯"));
    }

    @Test
    void rejectsPublishingWithoutLogin() throws Exception {
        HttpResponse<String> response = post("/api/items", "categoryId=1&name=test&price=1");

        assertEquals(400, response.statusCode());
        assertTrue(response.body().contains("请先登录"));
    }

    @Test
    void uploadsAndServesItemImage() throws Exception {
        assertEquals(200, post("/api/login", "username=admin&password=admin123").statusCode());
        Category category = services.getCategoryService().findAll().get(0);

        HttpResponse<String> published = post("/api/items",
                "categoryId=" + category.getId()
                        + "&name=" + encode("带图物品")
                        + "&price=1"
                        + "&image=" + encode("data:image/png;base64," + PNG_BASE64));

        assertEquals(200, published.statusCode());
        assertTrue(published.body().contains("\"hasImage\":true"));
        int itemId = Integer.parseInt(published.body()
                .replaceAll("^.*?\"id\":(\\d+).*$", "$1"));

        HttpResponse<byte[]> image = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/items/" + itemId + "/image")).GET().build(),
                HttpResponse.BodyHandlers.ofByteArray());

        assertEquals(200, image.statusCode());
        assertEquals("image/png", image.headers().firstValue("Content-Type").orElse(""));
        assertArrayEquals(Base64.getDecoder().decode(PNG_BASE64), image.body());
    }

    @Test
    void favoritesReserveAndPurchaseThroughHttpApi() throws Exception {
        assertEquals(200, post("/api/login", "username=admin&password=admin123").statusCode());
        List<Item> available = services.getItemService().search(
                ItemSearchCriteria.builder().status(ItemStatus.AVAILABLE).build());
        Item item = available.get(0);

        HttpResponse<String> favorite = post("/api/items/" + item.getId() + "/favorite", "");
        assertEquals(200, favorite.statusCode());
        assertTrue(favorite.body().contains("\"favorited\":true"));
        assertTrue(get("/api/favorites").body().contains(item.getName()));

        assertEquals(200, delete("/api/items/" + item.getId() + "/favorite").statusCode());
        assertEquals("[]", get("/api/favorites").body());

        HttpResponse<String> reserved = post("/api/items/" + item.getId() + "/reserve", "");
        assertEquals(200, reserved.statusCode());
        assertTrue(reserved.body().contains("\"status\":\"PENDING\""));
        assertTrue(get("/api/flows/mine").body().contains(item.getName()));

        HttpResponse<String> purchased = post("/api/items/" + item.getId() + "/purchase", "");
        assertEquals(200, purchased.statusCode());
        assertTrue(purchased.body().contains("\"status\":\"COMPLETED\""));
        assertTrue(get("/api/flows/mine").body().contains("\"status\":\"COMPLETED\""));
    }

    @Test
    void reviewsAndStatisticsThroughHttpApi() throws Exception {
        assertEquals(200, post("/api/login",
                "username=linxiaoyu&password=campus2026").statusCode());
        int userId = services.getUserService().findByUsername("linxiaoyu").orElseThrow().getId();
        Item item = services.getItemService().search(
                        ItemSearchCriteria.builder().status(ItemStatus.AVAILABLE).build())
                .stream().filter(candidate -> !candidate.getSellerId().equals(userId))
                .findFirst().orElseThrow();

        HttpResponse<String> purchased = post("/api/items/" + item.getId() + "/purchase", "");
        assertEquals(200, purchased.statusCode());
        int flowId = Integer.parseInt(purchased.body()
                .replaceAll("^.*?\"id\":(\\d+).*$", "$1"));

        HttpResponse<String> reviewed = post("/api/flows/" + flowId + "/review",
                "rating=5&comment=" + encode("交易很顺利"));
        assertEquals(200, reviewed.statusCode(), reviewed.body());
        assertTrue(reviewed.body().contains("\"rating\":5"));
        assertTrue(get("/api/flows/mine").body().contains("\"reviewed\":true"));

        HttpResponse<String> stats = get("/api/stats");
        assertEquals(200, stats.statusCode());
        assertTrue(stats.body().contains("\"scope\":\"personal\""));
        assertTrue(stats.body().contains("\"completedAsBuyer\":1"));

        HttpResponse<String> csv = get("/api/stats/export");
        assertEquals(200, csv.statusCode());
        assertTrue(csv.headers().firstValue("Content-Type").orElse("").startsWith("text/csv"));
        assertTrue(csv.body().contains("的个人统计"));
    }

    @Test
    void platformStatisticsAreAdminOnly() throws Exception {
        assertEquals(200, post("/api/login",
                "username=linxiaoyu&password=campus2026").statusCode());
        String studentStats = get("/api/stats").body();
        assertTrue(studentStats.contains("\"scope\":\"personal\""));
        assertFalse(studentStats.contains("\"totalUsers\""));
        assertFalse(studentStats.contains("\"totalFavorites\""));

        assertEquals(200, post("/api/login", "username=admin&password=admin123").statusCode());
        String adminStats = get("/api/stats").body();
        assertTrue(adminStats.contains("\"scope\":\"platform\""));
        assertTrue(adminStats.contains("\"totalUsers\":"));
        assertTrue(adminStats.contains("\"totalFavorites\":"));
    }

    @Test
    void adminEndpointsRequireAdminRole() throws Exception {
        assertEquals(200, post("/api/login",
                "username=linxiaoyu&password=campus2026").statusCode());
        assertEquals(400, get("/api/admin/users").statusCode());

        assertEquals(200, post("/api/login", "username=admin&password=admin123").statusCode());
        HttpResponse<String> users = get("/api/admin/users");
        assertEquals(200, users.statusCode());
        assertTrue(users.body().contains("linxiaoyu"));
        assertEquals(200, get("/api/admin/items").statusCode());
    }

    @Test
    void profileEndpointReturnsCreditAndPersonalStats() throws Exception {
        assertEquals(200, post("/api/login",
                "username=linxiaoyu&password=campus2026").statusCode());

        HttpResponse<String> profile = get("/api/profile");
        assertEquals(200, profile.statusCode());
        assertTrue(profile.body().contains("\"creditScore\":96"));
        assertTrue(profile.body().contains("\"creditLevel\":\"优秀\""));
        assertTrue(profile.body().contains("\"reviewCount\":"));

        HttpResponse<String> updated = post("/api/profile",
                "nickname=" + encode("小雨") + "&email=" + encode("xiaoyu@campus.edu.cn"));
        assertEquals(200, updated.statusCode());
        assertTrue(updated.body().contains("\"nickname\":\"小雨\""));
    }

    @Test
    void lowCreditUserIsRestrictedFromTradingButCanStillPublish() throws Exception {
        assertEquals(200, post("/api/login",
                "username=wanghaoran&password=campus2026").statusCode());
        Category category = services.getCategoryService().findAll().get(0);

        HttpResponse<String> publish = post("/api/items",
                "categoryId=" + category.getId() + "&name=" + encode("低信用也能发布") + "&price=1");
        assertEquals(200, publish.statusCode(), publish.body());

        Item available = services.getItemService().search(
                        ItemSearchCriteria.builder().status(ItemStatus.AVAILABLE).build())
                .stream().filter(item -> !item.getSellerId().equals(
                        services.getUserService().findByUsername("wanghaoran")
                                .orElseThrow().getId()))
                .findFirst().orElseThrow();
        HttpResponse<String> reserve = post("/api/items/" + available.getId() + "/reserve", "");
        assertEquals(400, reserve.statusCode());
        assertTrue(reserve.body().contains("暂不能预订或购买物品"));
    }

    @Test
    void refundThroughHttpApiReturnsItemToStock() throws Exception {
        assertEquals(200, post("/api/login",
                "username=linxiaoyu&password=campus2026").statusCode());
        int userId = services.getUserService().findByUsername("linxiaoyu").orElseThrow().getId();
        Item item = services.getItemService().search(
                        ItemSearchCriteria.builder().status(ItemStatus.AVAILABLE).build())
                .stream().filter(candidate -> !candidate.getSellerId().equals(userId))
                .findFirst().orElseThrow();

        HttpResponse<String> purchased = post("/api/items/" + item.getId() + "/purchase", "");
        assertEquals(200, purchased.statusCode());
        int flowId = Integer.parseInt(purchased.body()
                .replaceAll("^.*?\"id\":(\\d+).*$", "$1"));
        assertTrue(get("/api/flows/mine").body().contains("\"refundable\":true"));

        HttpResponse<String> refund = post("/api/flows/" + flowId + "/refund",
                "reason=" + encode("不需要了"));
        assertEquals(200, refund.statusCode(), refund.body());

        String flows = get("/api/flows/mine").body();
        assertTrue(flows.contains("\"refunded\":true"));
        assertTrue(flows.contains("已退货"));
        assertTrue(services.getItemService().findById(item.getId()).orElseThrow()
                .getStatus() == ItemStatus.AVAILABLE);
        assertTrue(get("/api/stats").body().contains("\"refundedFlows\":1"));
    }

    private HttpResponse<String> get(String path) throws Exception {
        return get(client, path);
    }

    private HttpResponse<String> get(HttpClient httpClient, String path) throws Exception {
        return httpClient.send(HttpRequest.newBuilder(URI.create(baseUrl + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> delete(String path) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(baseUrl + path)).DELETE().build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> post(String path, String form) throws Exception {
        return post(client, path, form);
    }

    private HttpResponse<String> post(HttpClient httpClient, String path, String form)
            throws Exception {
        return httpClient.send(HttpRequest.newBuilder(URI.create(baseUrl + path))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString(form, StandardCharsets.UTF_8))
                        .build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
