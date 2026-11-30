package com.campus.recycle.dao;

import com.campus.recycle.model.FlowRecord;
import com.campus.recycle.model.FlowStatus;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/**
 * 流转记录数据访问对象。
 */
public class FlowRecordDao extends DaoSupport {

    private static final DateTimeFormatter SQL_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public int insert(FlowRecord record) {
        return insert(
                "INSERT INTO flow_record (item_id, buyer_id, seller_id, status, completed_at) "
                        + "VALUES (?, ?, ?, ?, ?)",
                ps -> {
                    ps.setInt(1, record.getItemId());
                    ps.setInt(2, record.getBuyerId());
                    ps.setInt(3, record.getSellerId());
                    ps.setString(4, record.getStatus().name());
                    setNullableString(ps, 5, record.getCompletedAt() == null
                            ? null : SQL_TIME.format(record.getCompletedAt()));
                });
    }

    public Optional<FlowRecord> findById(int id) {
        return queryOptional(
                "SELECT * FROM flow_record WHERE id = ?",
                ps -> ps.setInt(1, id),
                this::mapRow);
    }

    /** 某用户作为买家或卖家参与的全部流转记录，按创建时间倒序。 */
    public List<FlowRecord> findByParticipant(int userId) {
        return queryList(
                "SELECT * FROM flow_record WHERE buyer_id = ? OR seller_id = ? ORDER BY created_at DESC",
                ps -> {
                    ps.setInt(1, userId);
                    ps.setInt(2, userId);
                },
                this::mapRow);
    }

    /** 某物品当前待处理的流转记录（同一物品同时至多一条）。 */
    public Optional<FlowRecord> findPendingByItem(int itemId) {
        return queryOptional(
                "SELECT * FROM flow_record WHERE item_id = ? AND status = 'PENDING' "
                        + "ORDER BY id DESC LIMIT 1",
                ps -> ps.setInt(1, itemId),
                this::mapRow);
    }

    public boolean updateStatus(int id, FlowStatus status) {
        return update(
                "UPDATE flow_record SET status = ? WHERE id = ?",
                ps -> {
                    ps.setString(1, status.name());
                    ps.setInt(2, id);
                }) > 0;
    }

    /** 将流转记录标记为已完成并写入完成时间。 */
    public boolean markCompleted(int id) {
        return update(
                "UPDATE flow_record SET status = 'COMPLETED', "
                        + "completed_at = datetime('now', 'localtime') WHERE id = ?",
                ps -> ps.setInt(1, id)) > 0;
    }

    private FlowRecord mapRow(ResultSet rs) throws SQLException {
        return new FlowRecord(
                rs.getInt("id"),
                rs.getInt("item_id"),
                rs.getInt("buyer_id"),
                rs.getInt("seller_id"),
                FlowStatus.valueOf(rs.getString("status")),
                parseDateTime(rs.getString("created_at")),
                parseDateTime(rs.getString("completed_at")));
    }
}
