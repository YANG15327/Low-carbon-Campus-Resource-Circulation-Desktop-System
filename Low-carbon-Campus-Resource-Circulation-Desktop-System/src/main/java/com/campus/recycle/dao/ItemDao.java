package com.campus.recycle.dao;

import com.campus.recycle.model.Item;
import com.campus.recycle.model.ItemSearchCriteria;
import com.campus.recycle.model.ItemStatus;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 闲置物品数据访问对象（DAO 模式），支持动态条件检索。
 */
public class ItemDao extends DaoSupport {

    private static final String SELECT_ITEM =
            "SELECT i.*, EXISTS(SELECT 1 FROM item_image im WHERE im.item_id = i.id) AS has_image "
                    + "FROM item i";

    public Optional<Item> findById(int id) {
        return queryOptional(
                SELECT_ITEM + " WHERE i.id = ?",
                ps -> ps.setInt(1, id),
                ItemDao::mapRow);
    }

    public List<Item> findAll() {
        return queryList(SELECT_ITEM + " ORDER BY i.created_at DESC", ps -> {
        }, ItemDao::mapRow);
    }

    /** 按 ID 集合批量查询，返回 id → 物品的有序映射。 */
    public Map<Integer, Item> findByIds(Collection<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of();
        }
        Map<Integer, Item> items = new LinkedHashMap<>();
        for (Item item : queryList(
                SELECT_ITEM + " WHERE i.id IN (" + placeholders(ids.size()) + ")",
                ps -> setInts(ps, ids, 1),
                ItemDao::mapRow)) {
            items.put(item.getId(), item);
        }
        return items;
    }

    public List<Item> findBySeller(int sellerId) {
        return queryList(
                SELECT_ITEM + " WHERE i.seller_id = ? ORDER BY i.created_at DESC",
                ps -> ps.setInt(1, sellerId),
                ItemDao::mapRow);
    }

    /**
     * 动态组合检索条件：分类 / 关键词（名称、描述、标签模糊匹配）/ 价格区间 / 状态 / 卖家。
     */
    public List<Item> search(ItemSearchCriteria c) {
        StringBuilder sql = new StringBuilder(SELECT_ITEM).append(" WHERE 1 = 1");
        List<Object> params = new ArrayList<>();

        if (c.getCategoryId() != null) {
            sql.append(" AND i.category_id = ?");
            params.add(c.getCategoryId());
        }
        if (c.getSellerId() != null) {
            sql.append(" AND i.seller_id = ?");
            params.add(c.getSellerId());
        }
        if (c.getKeyword() != null && !c.getKeyword().isBlank()) {
            sql.append(" AND (i.name LIKE ? OR i.description LIKE ? OR i.tags LIKE ?)");
            String like = "%" + c.getKeyword().trim() + "%";
            params.add(like);
            params.add(like);
            params.add(like);
        }
        if (c.getMinPrice() != null) {
            sql.append(" AND i.price >= ?");
            params.add(c.getMinPrice());
        }
        if (c.getMaxPrice() != null) {
            sql.append(" AND i.price <= ?");
            params.add(c.getMaxPrice());
        }
        if (c.getStatus() != null) {
            sql.append(" AND i.status = ?");
            params.add(c.getStatus().name());
        }
        sql.append(" ORDER BY i.created_at DESC");

        return queryList(sql.toString(), ps -> {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
        }, ItemDao::mapRow);
    }

    /** 插入物品，返回自增主键。 */
    public int insert(Item item) {
        return insert(
                "INSERT INTO item (seller_id, category_id, name, description, price, status, tags) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                ps -> {
                    ps.setInt(1, item.getSellerId());
                    ps.setInt(2, item.getCategoryId());
                    ps.setString(3, item.getName());
                    setNullableString(ps, 4, item.getDescription());
                    ps.setDouble(5, item.getPrice());
                    ps.setString(6, item.getStatus().name());
                    setNullableString(ps, 7, joinTags(item.getTags()));
                });
    }

    /** 全量更新物品信息，并刷新更新时间。 */
    public boolean update(Item item) {
        return update(
                "UPDATE item SET category_id = ?, name = ?, description = ?, price = ?, status = ?, tags = ?, "
                        + "updated_at = datetime('now', 'localtime') WHERE id = ?",
                ps -> {
                    ps.setInt(1, item.getCategoryId());
                    ps.setString(2, item.getName());
                    setNullableString(ps, 3, item.getDescription());
                    ps.setDouble(4, item.getPrice());
                    ps.setString(5, item.getStatus().name());
                    setNullableString(ps, 6, joinTags(item.getTags()));
                    ps.setInt(7, item.getId());
                }) > 0;
    }

    /** 仅更新状态（用于下架、售出等状态流转）。 */
    public boolean updateStatus(int id, ItemStatus status) {
        return update(
                "UPDATE item SET status = ?, updated_at = datetime('now', 'localtime') WHERE id = ?",
                ps -> {
                    ps.setString(1, status.name());
                    ps.setInt(2, id);
                }) > 0;
    }

    public boolean delete(int id) {
        return update("DELETE FROM item WHERE id = ?", ps -> ps.setInt(1, id)) > 0;
    }

    public boolean existsByCategory(int categoryId) {
        return queryOptional(
                "SELECT 1 FROM item WHERE category_id = ? LIMIT 1",
                ps -> ps.setInt(1, categoryId),
                rs -> 1).isPresent();
    }

    static Item mapRow(ResultSet rs) throws SQLException {
        return new Item(
                rs.getInt("id"),
                rs.getInt("seller_id"),
                rs.getInt("category_id"),
                rs.getString("name"),
                rs.getString("description"),
                rs.getDouble("price"),
                ItemStatus.valueOf(rs.getString("status")),
                splitTags(rs.getString("tags")),
                parseDateTime(rs.getString("created_at")),
                parseDateTime(rs.getString("updated_at")),
                rs.getInt("has_image") == 1);
    }

    private static String joinTags(List<String> tags) {
        return tags == null || tags.isEmpty() ? null : String.join(",", tags);
    }

    private static List<String> splitTags(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
