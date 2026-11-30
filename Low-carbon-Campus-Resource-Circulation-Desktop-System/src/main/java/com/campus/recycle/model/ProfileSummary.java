package com.campus.recycle.model;

import java.util.List;

/**
 * 个人中心汇总：账号信息、信用分状态与个人交易/收藏/评价数据。
 */
public final class ProfileSummary {

    private final User user;
    private final int publishedItems;
    private final int soldItems;
    private final int completedAsBuyer;
    private final int completedAsSeller;
    private final int favoriteItems;
    private final double averageRating;
    private final int reviewCount;
    private final List<Review> reviews;

    public ProfileSummary(User user, int publishedItems, int soldItems, int completedAsBuyer,
                          int completedAsSeller, int favoriteItems, double averageRating,
                          int reviewCount, List<Review> reviews) {
        this.user = user;
        this.publishedItems = publishedItems;
        this.soldItems = soldItems;
        this.completedAsBuyer = completedAsBuyer;
        this.completedAsSeller = completedAsSeller;
        this.favoriteItems = favoriteItems;
        this.averageRating = averageRating;
        this.reviewCount = reviewCount;
        this.reviews = reviews == null ? List.of() : List.copyOf(reviews);
    }

    public User getUser() {
        return user;
    }

    public int getPublishedItems() {
        return publishedItems;
    }

    public int getSoldItems() {
        return soldItems;
    }

    public int getCompletedAsBuyer() {
        return completedAsBuyer;
    }

    public int getCompletedAsSeller() {
        return completedAsSeller;
    }

    public int getFavoriteItems() {
        return favoriteItems;
    }

    public double getAverageRating() {
        return averageRating;
    }

    public int getReviewCount() {
        return reviewCount;
    }

    public List<Review> getReviews() {
        return reviews;
    }
}
