package com.campus.recycle.ui;

import com.campus.recycle.exception.BusinessException;
import com.campus.recycle.model.Category;
import com.campus.recycle.model.CategoryStat;
import com.campus.recycle.model.FlowRecord;
import com.campus.recycle.model.Item;
import com.campus.recycle.model.ItemImage;
import com.campus.recycle.model.ItemSearchCriteria;
import com.campus.recycle.model.ItemStatus;
import com.campus.recycle.model.PersonalStatistics;
import com.campus.recycle.model.ProfileSummary;
import com.campus.recycle.model.Refund;
import com.campus.recycle.model.Review;
import com.campus.recycle.model.Statistics;
import com.campus.recycle.model.User;
import com.campus.recycle.service.CreditService;
import com.campus.recycle.service.RefundService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class HtmlAppServer {

    private static final int MAX_FORM_BYTES = 12 * 1024 * 1024;
    private static final DateTimeFormatter FLOW_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final AppServices services;
    private final HttpServer server;
    private volatile User currentUser;

    HtmlAppServer(AppServices services) throws IOException {
        this.services = services;
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::handle);
        server.setExecutor(null);
    }

    int getPort() {
        return server.getAddress().getPort();
    }

    void start() {
        server.start();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> server.stop(0)));
    }

    void stop() {
        server.stop(0);
    }

    private void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        // 每次请求都从数据库刷新当前用户，保证信用分等可变字段不过期
        if (currentUser != null) {
            currentUser = services.getUserService().findById(currentUser.getId()).orElse(null);
        }
        try {
            if (path.equals("/") || path.startsWith("/ui/")) {
                serveStatic(exchange, path);
            } else if (path.equals("/api/me")) {
                json(exchange, 200, currentUser == null
                        ? "{}" : userJson(currentUser));
            } else if (path.equals("/api/categories")) {
                json(exchange, 200, categoriesJson(services.getCategoryService().findAll()));
            } else if (path.equals("/api/items")) {
                if (exchange.getRequestMethod().equals("POST")) {
                    requireUser();
                    Map<String, String> form = readForm(exchange);
                    Item item = services.getItemService().publish(
                            currentUser.getId(), Integer.parseInt(form.get("categoryId")),
                            form.get("name"), form.getOrDefault("description", ""),
                            Double.parseDouble(form.get("price")),
                            parseTags(form.getOrDefault("tags", "")),
                            readImage(form));
                    json(exchange, 200, itemJson(item, favoriteIds()));
                } else {
                    json(exchange, 200, itemsJson(searchItems(exchange), favoriteIds()));
                }
            } else if (path.equals("/api/items/mine")) {
                requireUser();
                json(exchange, 200, itemsJson(services.getItemService().search(
                        ItemSearchCriteria.builder().sellerId(currentUser.getId()).build()),
                        favoriteIds()));
            } else if (path.equals("/api/profile")) {
                requireUser();
                if (exchange.getRequestMethod().equals("POST")) {
                    Map<String, String> form = readForm(exchange);
                    currentUser = services.getUserService().updateProfile(
                            currentUser.getId(), form.getOrDefault("nickname", ""),
                            form.getOrDefault("email", ""));
                    json(exchange, 200, userJson(currentUser));
                } else {
                    json(exchange, 200, profileJson(
                            services.getProfileService().summarize(currentUser.getId())));
                }
            } else if (path.equals("/api/profile/password")
                    && exchange.getRequestMethod().equals("POST")) {
                requireUser();
                Map<String, String> form = readForm(exchange);
                services.getUserService().changePassword(currentUser.getId(),
                        form.getOrDefault("oldPassword", ""),
                        form.getOrDefault("newPassword", ""));
                json(exchange, 200, "{\"ok\":true}");
            } else if (path.equals("/api/favorites")) {
                requireUser();
                json(exchange, 200, itemsJson(
                        services.getFavoriteService().list(currentUser.getId()), favoriteIds()));
            } else if (path.equals("/api/flows/mine")) {
                requireUser();
                json(exchange, 200, flowsJson(
                        services.getFlowService().listMine(currentUser.getId())));
            } else if (path.matches("/api/flows/\\d+/refund")
                    && exchange.getRequestMethod().equals("POST")) {
                requireUser();
                int flowId = Integer.parseInt(path.substring(
                        "/api/flows/".length(), path.length() - "/refund".length()));
                Map<String, String> form = readForm(exchange);
                services.getRefundService().request(flowId, currentUser.getId(),
                        form.getOrDefault("reason", ""));
                json(exchange, 200, "{\"ok\":true}");
            } else if (path.matches("/api/flows/\\d+/review")
                    && exchange.getRequestMethod().equals("POST")) {
                requireUser();
                int flowId = Integer.parseInt(path.substring(
                        "/api/flows/".length(), path.length() - "/review".length()));
                Map<String, String> form = readForm(exchange);
                Review review = services.getReviewService().submit(
                        flowId, currentUser.getId(),
                        Integer.parseInt(form.getOrDefault("rating", "0")),
                        form.getOrDefault("comment", ""));
                json(exchange, 200, reviewJson(review));
            } else if (path.matches("/api/flows/\\d+/cancel")
                    && exchange.getRequestMethod().equals("POST")) {
                requireUser();
                int flowId = Integer.parseInt(path.substring(
                        "/api/flows/".length(), path.length() - "/cancel".length()));
                services.getFlowService().cancel(flowId, currentUser.getId());
                json(exchange, 200, "{\"ok\":true}");
            } else if (path.equals("/api/stats")) {
                requireUser();
                if (currentUser.isAdmin()) {
                    json(exchange, 200, statisticsJson(services.getStatisticsService().summary()));
                } else {
                    json(exchange, 200, personalStatisticsJson(
                            services.getStatisticsService().personal(currentUser.getId())));
                }
            } else if (path.equals("/api/stats/export")) {
                requireUser();
                boolean admin = currentUser.isAdmin();
                String csv = admin
                        ? services.getStatisticsService().toCsv(
                                services.getStatisticsService().summary())
                        : services.getStatisticsService().toCsv(
                                services.getStatisticsService().personal(currentUser.getId()));
                byte[] body = csv.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "text/csv; charset=UTF-8");
                exchange.getResponseHeaders().set("Content-Disposition",
                        "attachment; filename=\"" + (admin ? "campus-stats.csv" : "my-stats.csv")
                                + "\"");
                exchange.sendResponseHeaders(200, body.length);
                try (OutputStream output = exchange.getResponseBody()) {
                    output.write(body);
                }
            } else if (path.equals("/api/admin/users")) {
                requireAdmin();
                json(exchange, 200, usersJson(
                        services.getAdminService().listUsers(currentUser.getId())));
            } else if (path.equals("/api/admin/items")) {
                requireAdmin();
                json(exchange, 200, itemsJson(
                        services.getAdminService().listItems(currentUser.getId()), favoriteIds()));
            } else if (path.matches("/api/admin/items/\\d+/remove")
                    && exchange.getRequestMethod().equals("POST")) {
                requireAdmin();
                int itemId = Integer.parseInt(path.substring(
                        "/api/admin/items/".length(), path.length() - "/remove".length()));
                services.getAdminService().removeItem(itemId, currentUser.getId());
                json(exchange, 200, "{\"ok\":true}");
            } else if (path.equals("/api/admin/categories")
                    && exchange.getRequestMethod().equals("POST")) {
                requireAdmin();
                Map<String, String> form = readForm(exchange);
                Category category = services.getAdminService().createCategory(
                        currentUser.getId(), form.getOrDefault("name", ""),
                        form.getOrDefault("description", ""));
                json(exchange, 200, categoryJson(category));
            } else if (path.matches("/api/admin/categories/\\d+/delete")
                    && exchange.getRequestMethod().equals("POST")) {
                requireAdmin();
                int categoryId = Integer.parseInt(path.substring(
                        "/api/admin/categories/".length(),
                        path.length() - "/delete".length()));
                services.getAdminService().deleteCategory(currentUser.getId(), categoryId);
                json(exchange, 200, "{\"ok\":true}");
            } else if (path.equals("/api/login") && exchange.getRequestMethod().equals("POST")) {
                Map<String, String> form = readForm(exchange);
                currentUser = services.getUserService().login(
                        form.getOrDefault("username", ""), form.getOrDefault("password", ""));
                json(exchange, 200, userJson(currentUser));
            } else if (path.equals("/api/register") && exchange.getRequestMethod().equals("POST")) {
                Map<String, String> form = readForm(exchange);
                if (!form.getOrDefault("password", "").equals(form.getOrDefault("confirm", ""))) {
                    throw new IllegalArgumentException("两次输入的密码不一致");
                }
                currentUser = services.getUserService().register(
                        form.getOrDefault("username", ""), form.getOrDefault("password", ""),
                        form.getOrDefault("nickname", ""), form.getOrDefault("email", ""));
                json(exchange, 200, userJson(currentUser));
            } else if (path.equals("/api/logout") && exchange.getRequestMethod().equals("POST")) {
                currentUser = null;
                json(exchange, 200, "{\"ok\":true}");
            } else if (path.matches("/api/items/\\d+/favorite")
                    && (exchange.getRequestMethod().equals("POST")
                    || exchange.getRequestMethod().equals("DELETE"))) {
                requireUser();
                int itemId = Integer.parseInt(path.substring(
                        "/api/items/".length(), path.length() - "/favorite".length()));
                boolean favorited = exchange.getRequestMethod().equals("POST");
                if (favorited) {
                    services.getFavoriteService().add(currentUser.getId(), itemId);
                } else {
                    services.getFavoriteService().remove(currentUser.getId(), itemId);
                }
                json(exchange, 200, "{\"ok\":true,\"favorited\":" + favorited + "}");
            } else if (path.matches("/api/items/\\d+/reserve")
                    && exchange.getRequestMethod().equals("POST")) {
                requireUser();
                int itemId = Integer.parseInt(path.substring(
                        "/api/items/".length(), path.length() - "/reserve".length()));
                json(exchange, 200, flowJson(
                        services.getFlowService().reserve(itemId, currentUser.getId())));
            } else if (path.matches("/api/items/\\d+/purchase")
                    && exchange.getRequestMethod().equals("POST")) {
                requireUser();
                int itemId = Integer.parseInt(path.substring(
                        "/api/items/".length(), path.length() - "/purchase".length()));
                json(exchange, 200, flowJson(
                        services.getFlowService().purchase(itemId, currentUser.getId())));
            } else if (path.matches("/api/items/\\d+/image")) {
                int itemId = Integer.parseInt(path.substring(
                        "/api/items/".length(), path.length() - "/image".length()));
                ItemImage image = services.getItemService().findImage(itemId).orElse(null);
                if (image == null) {
                    json(exchange, 404, "{\"error\":\"图片不存在\"}");
                } else {
                    byte[] body = image.getData();
                    exchange.getResponseHeaders().set("Content-Type", image.getContentType());
                    exchange.getResponseHeaders().set("Cache-Control", "no-store");
                    exchange.sendResponseHeaders(200, body.length);
                    try (OutputStream output = exchange.getResponseBody()) {
                        output.write(body);
                    }
                }
            } else if (path.matches("/api/items/\\d+") && exchange.getRequestMethod().equals("PUT")) {
                requireUser();
                int itemId = Integer.parseInt(path.substring(path.lastIndexOf('/') + 1));
                Map<String, String> form = readForm(exchange);
                Item item = services.getItemService().update(
                        itemId, currentUser.getId(), Integer.parseInt(form.get("categoryId")),
                        form.get("name"), form.getOrDefault("description", ""),
                        Double.parseDouble(form.get("price")),
                        parseTags(form.getOrDefault("tags", "")),
                        readImage(form),
                        Boolean.parseBoolean(form.getOrDefault("removeImage", "false")));
                json(exchange, 200, itemJson(item, favoriteIds()));
            } else if (path.matches("/api/items/\\d+/remove") && exchange.getRequestMethod().equals("POST")) {
                requireUser();
                int itemId = Integer.parseInt(path.substring(
                        "/api/items/".length(), path.length() - "/remove".length()));
                services.getItemService().remove(itemId, currentUser.getId());
                json(exchange, 200, "{\"ok\":true}");
            } else {
                json(exchange, 404, "{\"error\":\"接口不存在\"}");
            }
        } catch (BusinessException | IllegalArgumentException e) {
            json(exchange, 400, "{\"error\":\"" + escape(e.getMessage()) + "\"}");
        } catch (Exception e) {
            json(exchange, 500, "{\"error\":\"服务器内部错误\"}");
        } finally {
            exchange.close();
        }
    }

    private List<Item> searchItems(HttpExchange exchange) {
        Map<String, String> query = parseQuery(exchange.getRequestURI().getRawQuery());
        ItemSearchCriteria.Builder builder = ItemSearchCriteria.builder()
                .keyword(query.getOrDefault("keyword", ""));
        if (!query.getOrDefault("categoryId", "").isBlank()) {
            builder.categoryId(Integer.valueOf(query.get("categoryId")));
        }
        if (!query.getOrDefault("status", "").isBlank()) {
            builder.status(ItemStatus.valueOf(query.get("status")));
        }
        if (!query.getOrDefault("minPrice", "").isBlank()) {
            builder.priceBetween(Double.valueOf(query.get("minPrice")),
                    query.getOrDefault("maxPrice", "").isBlank()
                            ? null : Double.valueOf(query.get("maxPrice")));
        } else if (!query.getOrDefault("maxPrice", "").isBlank()) {
            builder.priceBetween(null, Double.valueOf(query.get("maxPrice")));
        }
        return services.getItemService().search(builder.build());
    }

    private void requireUser() {
        if (currentUser == null) {
            throw new IllegalArgumentException("请先登录");
        }
    }

    private void requireAdmin() {
        requireUser();
        if (!currentUser.isAdmin()) {
            throw new IllegalArgumentException("仅管理员可访问后台");
        }
    }

    private void serveStatic(HttpExchange exchange, String path) throws IOException {
        String resource = path.equals("/") ? "/ui/index.html" : path;
        String contentType = resource.endsWith(".css") ? "text/css; charset=UTF-8"
                : resource.endsWith(".js") ? "text/javascript; charset=UTF-8"
                : "text/html; charset=UTF-8";
        try (InputStream input = HtmlAppServer.class.getResourceAsStream(resource)) {
            if (input == null) {
                json(exchange, 404, "{\"error\":\"页面不存在\"}");
                return;
            }
            byte[] body = input.readAllBytes();
            exchange.getResponseHeaders().set("Content-Type", contentType);
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream output = exchange.getResponseBody()) {
                output.write(body);
            }
        }
    }

    private Map<String, String> readForm(HttpExchange exchange) throws IOException {
        String contentLength = exchange.getRequestHeaders().getFirst("Content-Length");
        if (contentLength != null) {
            try {
                if (Long.parseLong(contentLength) > MAX_FORM_BYTES) {
                    throw new IllegalArgumentException("上传内容过大");
                }
            } catch (NumberFormatException ignored) {
                // 交给实际读取结果判断
            }
        }
        byte[] bytes;
        try (InputStream input = exchange.getRequestBody()) {
            bytes = input.readAllBytes();
        }
        if (bytes.length > MAX_FORM_BYTES) {
            throw new IllegalArgumentException("上传内容过大");
        }
        return parseQuery(new String(bytes, StandardCharsets.UTF_8));
    }

    /** 解析前端 FileReader 生成的 data URL，返回原始图片字节。 */
    private byte[] readImage(Map<String, String> form) {
        String raw = form.get("image");
        if (raw == null || raw.isBlank()) {
            return null;
        }
        int comma = raw.indexOf(',');
        if (!raw.startsWith("data:") || comma < 0) {
            throw new IllegalArgumentException("图片数据格式不正确");
        }
        if (!raw.substring("data:".length(), comma).endsWith(";base64")) {
            throw new IllegalArgumentException("图片数据格式不正确");
        }
        try {
            return Base64.getDecoder().decode(raw.substring(comma + 1));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("图片数据格式不正确");
        }
    }

    private Map<String, String> parseQuery(String query) {
        Map<String, String> values = new HashMap<>();
        if (query == null || query.isBlank()) {
            return values;
        }
        for (String pair : query.split("&")) {
            int separator = pair.indexOf('=');
            String key = separator >= 0 ? pair.substring(0, separator) : pair;
            String value = separator >= 0 ? pair.substring(separator + 1) : "";
            values.put(URLDecoder.decode(key, StandardCharsets.UTF_8),
                    URLDecoder.decode(value, StandardCharsets.UTF_8));
        }
        return values;
    }

    private List<String> parseTags(String text) {
        List<String> tags = new ArrayList<>();
        for (String tag : text.split("[,，]")) {
            if (!tag.trim().isBlank()) {
                tags.add(tag.trim());
            }
        }
        return tags;
    }

    private void json(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }

    private String userJson(User user) {
        return "{\"id\":" + user.getId()
                + ",\"username\":\"" + escape(user.getUsername()) + "\""
                + ",\"nickname\":\"" + escape(user.getNickname() == null
                        ? user.getUsername() : user.getNickname()) + "\""
                + ",\"email\":\"" + escape(user.getEmail()) + "\""
                + ",\"role\":\"" + escape(user.getRole().getDisplayName()) + "\""
                + ",\"roleCode\":\"" + user.getRole().name() + "\""
                + ",\"creditScore\":" + user.getCreditScore()
                + ",\"creditLevel\":\"" + escape(
                        services.getCreditService().levelOf(user.getCreditScore())) + "\""
                + ",\"creditLimit\":" + CreditService.MAX_CREDIT
                + ",\"restricted\":" + (user.getCreditScore()
                        < CreditService.LOW_CREDIT_THRESHOLD) + "}";
    }

    private String profileJson(ProfileSummary profile) {
        User user = profile.getUser();
        return "{\"user\":" + userJson(user)
                + ",\"publishedItems\":" + profile.getPublishedItems()
                + ",\"soldItems\":" + profile.getSoldItems()
                + ",\"completedAsBuyer\":" + profile.getCompletedAsBuyer()
                + ",\"completedAsSeller\":" + profile.getCompletedAsSeller()
                + ",\"favoriteItems\":" + profile.getFavoriteItems()
                + ",\"averageRating\":" + String.format(java.util.Locale.ROOT, "%.1f",
                        profile.getAverageRating())
                + ",\"reviewCount\":" + profile.getReviewCount()
                + ",\"reviews\":" + reviewsJson(profile.getReviews())
                + "}";
    }

    private String usersJson(List<User> users) {
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < users.size(); i++) {
            if (i > 0) {
                json.append(',');
            }
            User user = users.get(i);
            json.append("{\"id\":").append(user.getId())
                    .append(",\"username\":\"").append(escape(user.getUsername())).append('"')
                    .append(",\"nickname\":\"").append(escape(user.getNickname() == null
                            ? user.getUsername() : user.getNickname())).append('"')
                    .append(",\"role\":\"").append(escape(user.getRole().getDisplayName())).append('"')
                    .append(",\"roleCode\":\"").append(user.getRole().name()).append('"')
                    .append(",\"creditScore\":").append(user.getCreditScore())
                    .append(",\"createdAt\":\"").append(user.getCreatedAt() == null
                            ? "" : FLOW_TIME.format(user.getCreatedAt())).append('"')
                    .append('}');
        }
        return json.append(']').toString();
    }

    private String categoryJson(Category category) {
        return "{\"id\":" + category.getId()
                + ",\"name\":\"" + escape(category.getName()) + "\""
                + ",\"description\":\"" + escape(category.getDescription()) + "\"}";
    }

    private String categoriesJson(List<Category> categories) {
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < categories.size(); i++) {
            if (i > 0) {
                json.append(',');
            }
            json.append(categoryJson(categories.get(i)));
        }
        return json.append(']').toString();
    }

    private String itemsJson(List<Item> items, Set<Integer> favoriteIds) {
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) {
                json.append(',');
            }
            json.append(itemJson(items.get(i), favoriteIds));
        }
        return json.append(']').toString();
    }

    private String itemJson(Item item, Set<Integer> favoriteIds) {
        StringBuilder tags = new StringBuilder("[");
        for (int i = 0; i < item.getTags().size(); i++) {
            if (i > 0) {
                tags.append(',');
            }
            tags.append('"').append(escape(item.getTags().get(i))).append('"');
        }
        tags.append(']');
        return "{\"id\":" + item.getId()
                + ",\"sellerId\":" + item.getSellerId()
                + ",\"sellerName\":\"" + escape(userDisplayName(item.getSellerId())) + "\""
                + ",\"categoryId\":" + item.getCategoryId()
                + ",\"name\":\"" + escape(item.getName()) + "\""
                + ",\"description\":\"" + escape(item.getDescription()) + "\""
                + ",\"price\":" + item.getPrice()
                + ",\"status\":\"" + item.getStatus().name() + "\""
                + ",\"statusName\":\"" + escape(item.getStatus().getDisplayName()) + "\""
                + ",\"tags\":" + tags
                + ",\"hasImage\":" + item.hasImage()
                + ",\"favorited\":" + favoriteIds.contains(item.getId())
                + ",\"imageUrl\":" + (item.hasImage()
                        ? "\"/api/items/" + item.getId() + "/image\"" : "null")
                + "}";
    }

    private Set<Integer> favoriteIds() {
        return currentUser == null
                ? Set.of()
                : new LinkedHashSet<>(
                        services.getFavoriteService().listItemIds(currentUser.getId()));
    }

    private String flowsJson(List<FlowRecord> flows) {
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < flows.size(); i++) {
            if (i > 0) {
                json.append(',');
            }
            json.append(flowJson(flows.get(i)));
        }
        return json.append(']').toString();
    }

    private String flowJson(FlowRecord flow) {
        String itemName = services.getItemService().findById(flow.getItemId())
                .map(Item::getName).orElse("已删除物品");
        boolean isBuyer = currentUser != null && flow.getBuyerId().equals(currentUser.getId());
        boolean reviewed = currentUser != null
                && services.getReviewService().hasReviewed(flow.getId(), currentUser.getId());
        Refund refund = services.getRefundService().findByFlow(flow.getId()).orElse(null);
        boolean refunded = refund != null;
        boolean refundable = !refunded && isBuyer
                && services.getRefundService().isRefundable(flow);
        return "{\"id\":" + flow.getId()
                + ",\"itemId\":" + flow.getItemId()
                + ",\"itemName\":\"" + escape(itemName) + "\""
                + ",\"buyerId\":" + flow.getBuyerId()
                + ",\"sellerId\":" + flow.getSellerId()
                + ",\"buyerName\":\"" + escape(userDisplayName(flow.getBuyerId())) + "\""
                + ",\"sellerName\":\"" + escape(userDisplayName(flow.getSellerId())) + "\""
                + ",\"role\":\"" + (isBuyer ? "买家" : "卖家") + "\""
                + ",\"status\":\"" + flow.getStatus().name() + "\""
                + ",\"statusName\":\"" + escape(refunded ? "已退货"
                        : flow.getStatus().getDisplayName()) + "\""
                + ",\"createdAt\":\"" + (flow.getCreatedAt() == null
                        ? "" : FLOW_TIME.format(flow.getCreatedAt())) + "\""
                + ",\"completedAt\":" + (flow.getCompletedAt() == null
                        ? "null" : "\"" + FLOW_TIME.format(flow.getCompletedAt()) + "\"")
                + ",\"reviewed\":" + reviewed
                + ",\"refunded\":" + refunded
                + ",\"refundable\":" + refundable
                + ",\"refundWindowDays\":" + RefundService.REFUND_WINDOW_DAYS
                + ",\"refundDaysLeft\":" + services.getRefundService().daysLeft(flow)
                + ",\"refundReason\":" + (refunded ? "\"" + escape(refund.getReason()) + "\"" : "null")
                + ",\"refundedAt\":" + (refunded
                        ? "\"" + FLOW_TIME.format(refund.getCreatedAt()) + "\"" : "null")
                + ",\"reviews\":" + reviewsJson(
                        services.getReviewService().listForFlow(flow.getId()))
                + "}";
    }

    private String reviewsJson(List<Review> reviews) {
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < reviews.size(); i++) {
            if (i > 0) {
                json.append(',');
            }
            json.append(reviewJson(reviews.get(i)));
        }
        return json.append(']').toString();
    }

    private String reviewJson(Review review) {
        return "{\"id\":" + review.getId()
                + ",\"flowRecordId\":" + review.getFlowRecordId()
                + ",\"reviewerId\":" + review.getReviewerId()
                + ",\"reviewerName\":\"" + escape(userDisplayName(review.getReviewerId())) + "\""
                + ",\"revieweeId\":" + review.getRevieweeId()
                + ",\"rating\":" + review.getRating()
                + ",\"comment\":\"" + escape(review.getComment()) + "\""
                + ",\"createdAt\":\"" + (review.getCreatedAt() == null
                        ? "" : FLOW_TIME.format(review.getCreatedAt())) + "\"}";
    }

    private String statisticsJson(Statistics statistics) {
        return "{\"scope\":\"platform\"" + ",\"totalItems\":" + statistics.getTotalItems()
                + ",\"availableItems\":" + statistics.getAvailableItems()
                + ",\"reservedItems\":" + statistics.getReservedItems()
                + ",\"soldItems\":" + statistics.getSoldItems()
                + ",\"removedItems\":" + statistics.getRemovedItems()
                + ",\"totalUsers\":" + statistics.getTotalUsers()
                + ",\"totalFavorites\":" + statistics.getTotalFavorites()
                + ",\"totalFlows\":" + statistics.getTotalFlows()
                + ",\"completedFlows\":" + statistics.getCompletedFlows()
                + ",\"refundedFlows\":" + statistics.getRefundedFlows()
                + ",\"carbonReductionKg\":" + statistics.getCarbonReductionKg()
                + ",\"categories\":" + categoryStatsJson(statistics.getCategories())
                + "}";
    }

    private String personalStatisticsJson(PersonalStatistics stats) {
        return "{\"scope\":\"personal\""
                + ",\"nickname\":\"" + escape(stats.getNickname()) + "\""
                + ",\"publishedItems\":" + stats.getPublishedItems()
                + ",\"availableItems\":" + stats.getAvailableItems()
                + ",\"soldItems\":" + stats.getSoldItems()
                + ",\"removedItems\":" + stats.getRemovedItems()
                + ",\"completedAsBuyer\":" + stats.getCompletedAsBuyer()
                + ",\"completedAsSeller\":" + stats.getCompletedAsSeller()
                + ",\"refundedFlows\":" + stats.getRefundedFlows()
                + ",\"favoriteItems\":" + stats.getFavoriteItems()
                + ",\"carbonReductionKg\":" + stats.getCarbonReductionKg()
                + ",\"categories\":" + categoryStatsJson(stats.getCategories())
                + "}";
    }

    private String categoryStatsJson(List<CategoryStat> categories) {
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < categories.size(); i++) {
            if (i > 0) {
                json.append(',');
            }
            CategoryStat stat = categories.get(i);
            json.append("{\"categoryId\":").append(stat.getCategoryId())
                    .append(",\"categoryName\":\"").append(escape(stat.getCategoryName()))
                    .append("\",\"itemCount\":").append(stat.getItemCount())
                    .append(",\"completedFlows\":").append(stat.getCompletedFlows())
                    .append('}');
        }
        return json.append(']').toString();
    }

    private String userDisplayName(int userId) {
        return services.getUserService().findById(userId)
                .map(user -> user.getNickname() == null || user.getNickname().isBlank()
                        ? user.getUsername() : user.getNickname())
                .orElse("未知用户");
    }

    private String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t");
    }
}
