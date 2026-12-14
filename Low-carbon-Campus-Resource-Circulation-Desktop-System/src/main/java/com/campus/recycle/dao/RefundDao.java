package com.campus.recycle.dao;

import com.campus.recycle.model.Refund;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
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

    /** 批量查询多条流转记录的退货记录。 */
    public List<Refund> findByFlowIds(Collection<Integer> flowIds) {
        if (flowIds == null || flowIds.isEmpty()) {
            return List.of();
        }
        return queryList(
                "SELECT * FROM refund WHERE flow_record_id IN (" + placeholders(flowIds.size()) + ")",
                ps -> setInts(ps, flowIds, 1),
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
