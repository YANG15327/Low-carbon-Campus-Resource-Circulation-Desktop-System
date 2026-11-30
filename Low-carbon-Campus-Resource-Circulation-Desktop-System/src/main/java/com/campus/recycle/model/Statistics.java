package com.campus.recycle.model;

import java.util.List;

/**
 * 全平台统计汇总。
 */
public final class Statistics {

    private final int totalItems;
    private final int availableItems;
    private final int reservedItems;
    private final int soldItems;
    private final int removedItems;
    private final int totalUsers;
    private final int totalFavorites;
    private final int totalFlows;
    private final int completedFlows;
    private final int refundedFlows;
    private final double carbonReductionKg;
    private final List<CategoryStat> categories;

    public Statistics(int totalItems, int availableItems, int reservedItems, int soldItems,
                      int removedItems, int totalUsers, int totalFavorites, int totalFlows,
                      int completedFlows, int refundedFlows, double carbonReductionKg,
                      List<CategoryStat> categories) {
        this.totalItems = totalItems;
        this.availableItems = availableItems;
        this.reservedItems = reservedItems;
        this.soldItems = soldItems;
        this.removedItems = removedItems;
        this.totalUsers = totalUsers;
        this.totalFavorites = totalFavorites;
        this.totalFlows = totalFlows;
        this.completedFlows = completedFlows;
        this.refundedFlows = refundedFlows;
        this.carbonReductionKg = carbonReductionKg;
        this.categories = categories == null ? List.of() : List.copyOf(categories);
    }

    public int getTotalItems() {
        return totalItems;
    }

    public int getAvailableItems() {
        return availableItems;
    }

    public int getReservedItems() {
        return reservedItems;
    }

    public int getSoldItems() {
        return soldItems;
    }

    public int getRemovedItems() {
        return removedItems;
    }

    public int getTotalUsers() {
        return totalUsers;
    }

    public int getTotalFavorites() {
        return totalFavorites;
    }

    public int getTotalFlows() {
        return totalFlows;
    }

    public int getCompletedFlows() {
        return completedFlows;
    }

    public int getRefundedFlows() {
        return refundedFlows;
    }

    public double getCarbonReductionKg() {
        return carbonReductionKg;
    }

    public List<CategoryStat> getCategories() {
        return categories;
    }
}
