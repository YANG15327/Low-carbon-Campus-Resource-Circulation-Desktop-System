package com.campus.recycle.ui.web;

import com.campus.recycle.model.Category;
import com.campus.recycle.model.CategoryStat;
import com.campus.recycle.model.FlowRecord;
import com.campus.recycle.model.Item;
import com.campus.recycle.model.PersonalStatistics;
import com.campus.recycle.model.ProfileSummary;
import com.campus.recycle.model.Refund;
import com.campus.recycle.model.Review;
import com.campus.recycle.model.Statistics;
import com.campus.recycle.model.User;
import com.campus.recycle.service.CreditService;
import com.campus.recycle.service.RefundService;
import com.campus.recycle.ui.AppServices;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 模型到 JSON 的统一视图组装器。
 *
 * <p>所有响应结构集中在这里维护：控制器不再各自拼接 JSON；用户昵称、收藏状态
 * 在同一请求内缓存，流转列表会一次性批量加载物品、评价与退货记录，消除原先
 * 每条记录多次查询的 N+1 问题。</p>
 */
public final class JsonViews {

    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final AppServices services;
    private final User currentUser;
    private final Map<Integer, String> userNames = new HashMap<>();
    private final Map<Integer, Item> itemCache = new HashMap<>();
    private Set<Integer> favoriteIds;

    public JsonViews(AppServices services, User currentUser) {
        this.services = services;
        this.currentUser = currentUser;
    }

    /** 当前登录用户信息（/api/me、登录、注册响应）。 */
    public Json.Obj user(User user) {
        return Json.obj()
                .put("id", user.getId())
                .put("username", user.getUsername())
                .put("nickname", displayName(user))
                .put("email", nullToEmpty(user.getEmail()))
                .put("role", user.getRole().getDisplayName())
                .put("roleCode", user.getRole().name())
                .put("creditScore", user.getCreditScore())
                .put("creditLevel", services.getCreditService().levelOf(user.getCreditScore()))
                .put("creditLimit", CreditService.MAX_CREDIT)
                .put("restricted", user.getCreditScore() < CreditService.LOW_CREDIT_THRESHOLD);
    }

    /** 管理员用户列表中的单行数据。 */
    public Json.Obj userSummary(User user) {
        return Json.obj()
                .put("id", user.getId())
                .put("username", user.getUsername())
                .put("nickname", displayName(user))
                .put("role", user.getRole().getDisplayName())
                .put("roleCode", user.getRole().name())
                .put("creditScore", user.getCreditScore())
                .put("createdAt", user.getCreatedAt() == null ? "" : MINUTE.format(user.getCreatedAt()));
    }

    /** 管理员用户列表。 */
    public Json.Arr users(List<User> users) {
        Json.Arr array = Json.arr();
        for (User user : users) {
            array.add(userSummary(user));
        }
        return array;
    }

    public Json.Obj item(Item item) {
        Json.Arr tags = Json.arr();
        for (String tag : item.getTags()) {
            tags.add(tag);
        }
        return Json.obj()
                .put("id", item.getId())
                .put("sellerId", item.getSellerId())
                .put("sellerName", nameOf(item.getSellerId()))
                .put("categoryId", item.getCategoryId())
                .put("name", item.getName())
                .put("description", nullToEmpty(item.getDescription()))
                .put("price", item.getPrice())
                .put("status", item.getStatus().name())
                .put("statusName", item.getStatus().getDisplayName())
                .put("tags", tags)
                .put("hasImage", item.hasImage())
                .put("favorited", favoriteIds().contains(item.getId()))
                .put("imageUrl", item.hasImage() ? "/api/items/" + item.getId() + "/image" : null);
    }

    public Json.Arr items(List<Item> items) {
        Json.Arr array = Json.arr();
        for (Item item : items) {
            array.add(item(item));
        }
        return array;
    }

    public Json.Obj category(Category category) {
        return Json.obj()
                .put("id", category.getId())
                .put("name", category.getName())
                .put("description", nullToEmpty(category.getDescription()));
    }

    public Json.Arr categories(List<Category> categories) {
        Json.Arr array = Json.arr();
        for (Category category : categories) {
            array.add(category(category));
        }
        return array;
    }

    public Json.Obj profile(ProfileSummary profile) {
        return Json.obj()
                .put("user", user(profile.getUser()))
                .put("publishedItems", profile.getPublishedItems())
                .put("soldItems", profile.getSoldItems())
                .put("completedAsBuyer", profile.getCompletedAsBuyer())
                .put("completedAsSeller", profile.getCompletedAsSeller())
                .put("favoriteItems", profile.getFavoriteItems())
                .put("averageRating", round1(profile.getAverageRating()))
                .put("reviewCount", profile.getReviewCount())
                .put("reviews", reviews(profile.getReviews()));
    }

    public Json.Obj review(Review review) {
        return Json.obj()
                .put("id", review.getId())
                .put("flowRecordId", review.getFlowRecordId())
                .put("reviewerId", review.getReviewerId())
                .put("reviewerName", nameOf(review.getReviewerId()))
                .put("revieweeId", review.getRevieweeId())
                .put("rating", review.getRating())
                .put("comment", nullToEmpty(review.getComment()))
                .put("createdAt", review.getCreatedAt() == null
                        ? "" : MINUTE.format(review.getCreatedAt()));
    }

    public Json.Arr reviews(List<Review> reviews) {
        Json.Arr array = Json.arr();
        for (Review review : reviews) {
            array.add(review(review));
        }
        return array;
    }

    /** 单条流转记录（预订 / 购买接口即时返回）。 */
    public Json.Obj flow(FlowRecord flow) {
        Item item = itemCache.computeIfAbsent(flow.getItemId(),
                id -> services.getItemService().findById(id).orElse(null));
        List<Review> reviews = services.getReviewService().listForFlow(flow.getId());
        Refund refund = services.getRefundService().findByFlow(flow.getId()).orElse(null);
        boolean reviewed = currentUser != null
                && services.getReviewService().hasReviewed(flow.getId(), currentUser.getId());
        return flow(flow, item, reviews, refund, reviewed);
    }

    /** 批量组装流转记录，避免逐条查询物品、评价与退货记录。 */
    public Json.Arr flows(List<FlowRecord> flows) {
        if (flows.isEmpty()) {
            return Json.arr();
        }
        List<Integer> flowIds = new ArrayList<>(flows.size());
        Set<Integer> itemIds = new LinkedHashSet<>();
        for (FlowRecord flow : flows) {
            flowIds.add(flow.getId());
            itemIds.add(flow.getItemId());
        }
        Map<Integer, Item> items = services.getItemService().findByIds(itemIds);
        Map<Integer, List<Review>> reviews = services.getReviewService().listForFlows(flowIds);
        Map<Integer, Refund> refunds = services.getRefundService().findByFlows(flowIds);
        Set<Integer> reviewed = currentUser == null
                ? Set.of()
                : services.getReviewService().reviewedFlowIds(currentUser.getId(), flowIds);

        Json.Arr array = Json.arr();
        for (FlowRecord flow : flows) {
            array.add(flow(flow, items.get(flow.getItemId()),
                    reviews.getOrDefault(flow.getId(), List.of()),
                    refunds.get(flow.getId()),
                    reviewed.contains(flow.getId())));
        }
        return array;
    }

    public Json.Obj statistics(Statistics statistics) {
        return Json.obj()
                .put("scope", "platform")
                .put("totalItems", statistics.getTotalItems())
                .put("availableItems", statistics.getAvailableItems())
                .put("reservedItems", statistics.getReservedItems())
                .put("soldItems", statistics.getSoldItems())
                .put("removedItems", statistics.getRemovedItems())
                .put("totalUsers", statistics.getTotalUsers())
                .put("totalFavorites", statistics.getTotalFavorites())
                .put("totalFlows", statistics.getTotalFlows())
                .put("completedFlows", statistics.getCompletedFlows())
                .put("refundedFlows", statistics.getRefundedFlows())
                .put("carbonReductionKg", statistics.getCarbonReductionKg())
                .put("categories", categoryStats(statistics.getCategories()));
    }

    public Json.Obj personalStatistics(PersonalStatistics statistics) {
        return Json.obj()
                .put("scope", "personal")
                .put("nickname", statistics.getNickname())
                .put("publishedItems", statistics.getPublishedItems())
                .put("availableItems", statistics.getAvailableItems())
                .put("soldItems", statistics.getSoldItems())
                .put("removedItems", statistics.getRemovedItems())
                .put("completedAsBuyer", statistics.getCompletedAsBuyer())
                .put("completedAsSeller", statistics.getCompletedAsSeller())
                .put("refundedFlows", statistics.getRefundedFlows())
                .put("favoriteItems", statistics.getFavoriteItems())
                .put("carbonReductionKg", statistics.getCarbonReductionKg())
                .put("categories", categoryStats(statistics.getCategories()));
    }

    private Json.Obj flow(FlowRecord flow, Item item, List<Review> reviews,
                          Refund refund, boolean reviewed) {
        boolean isBuyer = currentUser != null && flow.getBuyerId().equals(currentUser.getId());
        boolean refunded = refund != null;
        boolean refundable = !refunded && isBuyer
                && services.getRefundService().isWithinWindow(flow);
        return Json.obj()
                .put("id", flow.getId())
                .put("itemId", flow.getItemId())
                .put("itemName", item == null ? "已删除物品" : item.getName())
                .put("buyerId", flow.getBuyerId())
                .put("sellerId", flow.getSellerId())
                .put("buyerName", nameOf(flow.getBuyerId()))
                .put("sellerName", nameOf(flow.getSellerId()))
                .put("role", isBuyer ? "买家" : "卖家")
                .put("status", flow.getStatus().name())
                .put("statusName", refunded ? "已退货" : flow.getStatus().getDisplayName())
                .put("createdAt", flow.getCreatedAt() == null
                        ? "" : MINUTE.format(flow.getCreatedAt()))
                .put("completedAt", flow.getCompletedAt() == null
                        ? null : MINUTE.format(flow.getCompletedAt()))
                .put("reviewed", reviewed)
                .put("refunded", refunded)
                .put("refundable", refundable)
                .put("refundWindowDays", RefundService.REFUND_WINDOW_DAYS)
                .put("refundDaysLeft", services.getRefundService().daysLeft(flow))
                .put("refundReason", refunded ? nullToEmpty(refund.getReason()) : null)
                .put("refundedAt", refunded
                        ? MINUTE.format(refund.getCreatedAt()) : null)
                .put("reviews", reviews(reviews));
    }

    private Json.Arr categoryStats(List<CategoryStat> categories) {
        Json.Arr array = Json.arr();
        for (CategoryStat category : categories) {
            array.add(Json.obj()
                    .put("categoryId", category.getCategoryId())
                    .put("categoryName", category.getCategoryName())
                    .put("itemCount", category.getItemCount())
                    .put("completedFlows", category.getCompletedFlows()));
        }
        return array;
    }

    /** 用户显示名：优先昵称，其次用户名。 */
    public static String displayName(User user) {
        return user.getNickname() == null || user.getNickname().isBlank()
                ? user.getUsername() : user.getNickname();
    }

    private String nameOf(int userId) {
        return userNames.computeIfAbsent(userId, id -> services.getUserService().findById(id)
                .map(JsonViews::displayName).orElse("未知用户"));
    }

    private Set<Integer> favoriteIds() {
        if (favoriteIds == null) {
            favoriteIds = currentUser == null
                    ? Set.of()
                    : new HashSet<>(services.getFavoriteService().listItemIds(currentUser.getId()));
        }
        return favoriteIds;
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
