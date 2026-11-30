package com.campus.recycle.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 物品流转记录实体（不可变 ADT）：一次预订或购买对应一条记录。
 */
public final class FlowRecord {

    private final Integer id;
    private final Integer itemId;
    private final Integer buyerId;
    private final Integer sellerId;
    private final FlowStatus status;
    private final LocalDateTime createdAt;
    private final LocalDateTime completedAt;

    public FlowRecord(Integer id, Integer itemId, Integer buyerId, Integer sellerId,
                      FlowStatus status, LocalDateTime createdAt, LocalDateTime completedAt) {
        this.id = id;
        this.itemId = Objects.requireNonNull(itemId, "物品ID不能为空");
        this.buyerId = Objects.requireNonNull(buyerId, "买家ID不能为空");
        this.sellerId = Objects.requireNonNull(sellerId, "卖家ID不能为空");
        this.status = status == null ? FlowStatus.PENDING : status;
        this.createdAt = createdAt == null ? LocalDateTime.now() : createdAt;
        this.completedAt = completedAt;
    }

    public Integer getId() {
        return id;
    }

    public Integer getItemId() {
        return itemId;
    }

    public Integer getBuyerId() {
        return buyerId;
    }

    public Integer getSellerId() {
        return sellerId;
    }

    public FlowStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    @Override
    public String toString() {
        return "FlowRecord{id=" + id + ", itemId=" + itemId + ", buyerId=" + buyerId
                + ", sellerId=" + sellerId + ", status=" + status + '}';
    }
}
