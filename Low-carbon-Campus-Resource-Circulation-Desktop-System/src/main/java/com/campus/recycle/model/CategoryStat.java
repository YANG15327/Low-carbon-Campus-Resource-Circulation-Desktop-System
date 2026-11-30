package com.campus.recycle.model;

/**
 * 分类维度统计：物品总数与成交流转数。
 */
public final class CategoryStat {

    private final int categoryId;
    private final String categoryName;
    private final int itemCount;
    private final int completedFlows;

    public CategoryStat(int categoryId, String categoryName, int itemCount, int completedFlows) {
        this.categoryId = categoryId;
        this.categoryName = categoryName;
        this.itemCount = itemCount;
        this.completedFlows = completedFlows;
    }

    public int getCategoryId() {
        return categoryId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public int getItemCount() {
        return itemCount;
    }

    public int getCompletedFlows() {
        return completedFlows;
    }
}
