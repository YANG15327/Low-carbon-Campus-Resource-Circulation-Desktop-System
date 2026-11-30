package com.campus.recycle.dao;

import com.campus.recycle.model.CategoryStat;
import com.campus.recycle.model.FlowStatus;
import com.campus.recycle.model.ItemStatus;

import java.util.List;

/**
 * 统计查询数据访问对象：仅执行聚合查询，不承载业务规则。
 */
public class StatisticsDao extends DaoSupport {

    public int countItems() {
        return count("SELECT COUNT(*) FROM item");
    }

    public int countItemsByStatus(ItemStatus status) {
        return queryOptional(
                "SELECT COUNT(*) FROM item WHERE status = ?",
                ps -> ps.setString(1, status.name()),
                rs -> rs.getInt(1)).orElse(0);
    }

    public int countUsers() {
        return count("SELECT COUNT(*) FROM user");
    }

    public int countFavorites() {
        return count("SELECT COUNT(*) FROM favorite");
    }

    public int countFlows() {
        return count("SELECT COUNT(*) FROM flow_record");
    }

    public int countFlowsByStatus(FlowStatus status) {
        return queryOptional(
                "SELECT COUNT(*) FROM flow_record WHERE status = ?",
                ps -> ps.setString(1, status.name()),
                rs -> rs.getInt(1)).orElse(0);
    }

    /** 各分类的物品总数与成交流转数。 */
    public List<CategoryStat> categoryStats() {
        return queryList(
                "SELECT c.id, c.name, COUNT(i.id) AS item_count, "
                        + "(SELECT COUNT(*) FROM flow_record f JOIN item i2 ON i2.id = f.item_id "
                        + " WHERE i2.category_id = c.id AND f.status = 'COMPLETED') AS completed_flows "
                        + "FROM category c LEFT JOIN item i ON i.category_id = c.id "
                        + "GROUP BY c.id, c.name ORDER BY c.id",
                ps -> {
                },
                rs -> new CategoryStat(
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getInt("item_count"),
                        rs.getInt("completed_flows")));
    }

    /** 低碳减排估算：按成交流转物品所属分类的减排系数求和（kg CO2e），退货交易不计入。 */
    public double carbonReductionKg() {
        return queryOptional(
                "SELECT COALESCE(SUM(CASE c.name "
                        + " WHEN '教材书籍' THEN 1.5 WHEN '数码配件' THEN 8.0 "
                        + " WHEN '文体用品' THEN 3.0 WHEN '生活物资' THEN 2.5 ELSE 2.0 END), 0) "
                        + "FROM flow_record f JOIN item i ON i.id = f.item_id "
                        + "JOIN category c ON c.id = i.category_id WHERE f.status = 'COMPLETED' "
                        + "AND NOT EXISTS (SELECT 1 FROM refund r WHERE r.flow_record_id = f.id)",
                ps -> {
                },
                rs -> rs.getDouble(1)).orElse(0.0);
    }

    public int countRefunds() {
        return count("SELECT COUNT(*) FROM refund");
    }

    public int countRefundsByBuyer(int buyerId) {
        return queryOptional(
                "SELECT COUNT(*) FROM refund WHERE buyer_id = ?",
                ps -> ps.setInt(1, buyerId),
                rs -> rs.getInt(1)).orElse(0);
    }

    /** 某用户发布的物品数，可按状态过滤。 */
    public int countItemsBySeller(int sellerId, ItemStatus status) {
        if (status == null) {
            return queryOptional(
                    "SELECT COUNT(*) FROM item WHERE seller_id = ?",
                    ps -> ps.setInt(1, sellerId),
                    rs -> rs.getInt(1)).orElse(0);
        }
        return queryOptional(
                "SELECT COUNT(*) FROM item WHERE seller_id = ? AND status = ?",
                ps -> {
                    ps.setInt(1, sellerId);
                    ps.setString(2, status.name());
                },
                rs -> rs.getInt(1)).orElse(0);
    }

    /** 某用户作为买家 / 卖家已完成的成交笔数。 */
    public int countCompletedFlows(int userId, boolean asBuyer) {
        return queryOptional(
                "SELECT COUNT(*) FROM flow_record WHERE status = 'COMPLETED' AND "
                        + (asBuyer ? "buyer_id" : "seller_id") + " = ?",
                ps -> ps.setInt(1, userId),
                rs -> rs.getInt(1)).orElse(0);
    }

    public int countFavoritesByUser(int userId) {
        return queryOptional(
                "SELECT COUNT(*) FROM favorite WHERE user_id = ?",
                ps -> ps.setInt(1, userId),
                rs -> rs.getInt(1)).orElse(0);
    }

    /** 某用户卖出且未退货物品的低碳减排估算（kg CO2e）。 */
    public double carbonReductionBySeller(int sellerId) {
        return queryOptional(
                "SELECT COALESCE(SUM(CASE c.name "
                        + " WHEN '教材书籍' THEN 1.5 WHEN '数码配件' THEN 8.0 "
                        + " WHEN '文体用品' THEN 3.0 WHEN '生活物资' THEN 2.5 ELSE 2.0 END), 0) "
                        + "FROM flow_record f JOIN item i ON i.id = f.item_id "
                        + "JOIN category c ON c.id = i.category_id "
                        + "WHERE f.status = 'COMPLETED' AND i.seller_id = ? "
                        + "AND NOT EXISTS (SELECT 1 FROM refund r WHERE r.flow_record_id = f.id)",
                ps -> ps.setInt(1, sellerId),
                rs -> rs.getDouble(1)).orElse(0.0);
    }

    /** 某用户发布物品按分类的物品数与卖出数。 */
    public List<CategoryStat> categoryStatsBySeller(int sellerId) {
        return queryList(
                "SELECT c.id, c.name, COUNT(i.id) AS item_count, "
                        + "(SELECT COUNT(*) FROM flow_record f JOIN item i2 ON i2.id = f.item_id "
                        + " WHERE i2.category_id = c.id AND i2.seller_id = ? "
                        + " AND f.status = 'COMPLETED') AS completed_flows "
                        + "FROM category c LEFT JOIN item i ON i.category_id = c.id AND i.seller_id = ? "
                        + "GROUP BY c.id, c.name ORDER BY c.id",
                ps -> {
                    ps.setInt(1, sellerId);
                    ps.setInt(2, sellerId);
                },
                rs -> new CategoryStat(
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getInt("item_count"),
                        rs.getInt("completed_flows")));
    }

    private int count(String sql) {
        return queryOptional(sql, ps -> {
        }, rs -> rs.getInt(1)).orElse(0);
    }
}
