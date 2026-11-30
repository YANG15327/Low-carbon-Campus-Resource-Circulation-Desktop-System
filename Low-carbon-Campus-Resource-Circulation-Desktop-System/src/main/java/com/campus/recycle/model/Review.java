package com.campus.recycle.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 信用评价实体（不可变 ADT）：交易完成后评价方对被评价方的一次评分。
 */
public final class Review {

    private final Integer id;
    private final Integer flowRecordId;
    private final Integer reviewerId;
    private final Integer revieweeId;
    private final int rating;
    private final String comment;
    private final LocalDateTime createdAt;

    public Review(Integer id, Integer flowRecordId, Integer reviewerId, Integer revieweeId,
                  int rating, String comment, LocalDateTime createdAt) {
        this.id = id;
        this.flowRecordId = Objects.requireNonNull(flowRecordId, "流转记录ID不能为空");
        this.reviewerId = Objects.requireNonNull(reviewerId, "评价人ID不能为空");
        this.revieweeId = Objects.requireNonNull(revieweeId, "被评价人ID不能为空");
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("评分必须在 1-5 之间");
        }
        this.rating = rating;
        this.comment = comment;
        this.createdAt = createdAt == null ? LocalDateTime.now() : createdAt;
    }

    public Integer getId() {
        return id;
    }

    public Integer getFlowRecordId() {
        return flowRecordId;
    }

    public Integer getReviewerId() {
        return reviewerId;
    }

    public Integer getRevieweeId() {
        return revieweeId;
    }

    public int getRating() {
        return rating;
    }

    public String getComment() {
        return comment;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    @Override
    public String toString() {
        return "Review{id=" + id + ", flowRecordId=" + flowRecordId
                + ", reviewerId=" + reviewerId + ", rating=" + rating + '}';
    }
}
