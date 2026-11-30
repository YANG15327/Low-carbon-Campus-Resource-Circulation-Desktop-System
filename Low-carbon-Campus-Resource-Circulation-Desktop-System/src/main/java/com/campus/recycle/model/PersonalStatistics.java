package com.campus.recycle.model;

import java.util.List;

/**
 * 个人数据统计：普通学生只能看到自己相关数据，平台级统计仅管理员可见。
 */
public final class PersonalStatistics {

    private final String nickname;
    private final int publishedItems;
    private final int availableItems;
    private final int soldItems;
    private final int removedItems;
    private final int completedAsBuyer;
    private final int completedAsSeller;
    private final int refundedFlows;
    private final int favoriteItems;
    private final double carbonReductionKg;
    private final List<CategoryStat> categories;

    public PersonalStatistics(String nickname, int publishedItems, int availableItems,
                              int soldItems, int removedItems, int completedAsBuyer,
                              int completedAsSeller, int refundedFlows, int favoriteItems,
                              double carbonReductionKg, List<CategoryStat> categories) {
        this.nickname = nickname;
        this.publishedItems = publishedItems;
        this.availableItems = availableItems;
        this.soldItems = soldItems;
        this.removedItems = removedItems;
        this.completedAsBuyer = completedAsBuyer;
        this.completedAsSeller = completedAsSeller;
        this.refundedFlows = refundedFlows;
        this.favoriteItems = favoriteItems;
        this.carbonReductionKg = carbonReductionKg;
        this.categories = categories == null ? List.of() : List.copyOf(categories);
    }

    public String getNickname() {
        return nickname;
    }

    public int getPublishedItems() {
        return publishedItems;
    }

    public int getAvailableItems() {
        return availableItems;
    }

    public int getSoldItems() {
        return soldItems;
    }

    public int getRemovedItems() {
        return removedItems;
    }

    public int getCompletedAsBuyer() {
        return completedAsBuyer;
    }

    public int getCompletedAsSeller() {
        return completedAsSeller;
    }

    public int getRefundedFlows() {
        return refundedFlows;
    }

    public int getFavoriteItems() {
        return favoriteItems;
    }

    public double getCarbonReductionKg() {
        return carbonReductionKg;
    }

    public List<CategoryStat> getCategories() {
        return categories;
    }
}
