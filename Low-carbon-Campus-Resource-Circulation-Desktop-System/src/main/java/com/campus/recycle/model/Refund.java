package com.campus.recycle.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 退货退款记录实体（不可变 ADT）：购买方在售后窗口期内发起的 7 天无理由退货。
 */
public final class Refund {

    private final Integer id;
    private final Integer flowRecordId;
    private final Integer buyerId;
    private final String reason;
    private final LocalDateTime createdAt;

    public Refund(Integer id, Integer flowRecordId, Integer buyerId, String reason,
                  LocalDateTime createdAt) {
        this.id = id;
        this.flowRecordId = Objects.requireNonNull(flowRecordId, "流转记录ID不能为空");
        this.buyerId = Objects.requireNonNull(buyerId, "买家ID不能为空");
        this.reason = reason;
        this.createdAt = createdAt == null ? LocalDateTime.now() : createdAt;
    }

    public Integer getId() {
        return id;
    }

    public Integer getFlowRecordId() {
        return flowRecordId;
    }

    public Integer getBuyerId() {
        return buyerId;
    }

    public String getReason() {
        return reason;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
