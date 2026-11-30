package com.campus.recycle.dao;

import com.campus.recycle.model.Refund;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

/**
 * 退货退款数据访问对象。
 */
public class RefundDao extends DaoSupport {

    public int insert(Refund refund) {
        return insert(
                "INSERT INTO refund (flow_record_id, buyer_id, reason) VALUES (?, ?, ?)",
                ps -> {
                    ps.setInt(1, refund.getFlowRecordId());
                    ps.setInt(2, refund.getBuyerId());
                    setNullableString(ps, 3, refund.getReason());
                });
    }

    public Optional<Refund> findByFlow(int flowId) {
        return queryOptional(
                "SELECT * FROM refund WHERE flow_record_id = ?",
                ps -> ps.setInt(1, flowId),
                this::mapRow);
    }

    public Optional<Refund> findById(int id) {
        return queryOptional(
                "SELECT * FROM refund WHERE id = ?",
                ps -> ps.setInt(1, id),
                this::mapRow);
    }

    public int countAll() {
        return queryOptional("SELECT COUNT(*) FROM refund", ps -> {
        }, rs -> rs.getInt(1)).orElse(0);
    }

    private Refund mapRow(ResultSet rs) throws SQLException {
        return new Refund(
                rs.getInt("id"),
                rs.getInt("flow_record_id"),
                rs.getInt("buyer_id"),
                rs.getString("reason"),
                parseDateTime(rs.getString("created_at")));
    }
}
