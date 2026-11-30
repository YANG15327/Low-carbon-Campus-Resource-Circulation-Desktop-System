package com.campus.recycle.dao;

import com.campus.recycle.model.Item;

import java.util.List;

/**
 * 收藏关系数据访问对象。收藏项以物品实体返回，便于界面直接展示。
 */
public class FavoriteDao extends DaoSupport {

    private static final String SELECT_FAVORITE_ITEM =
            "SELECT i.*, EXISTS(SELECT 1 FROM item_image im WHERE im.item_id = i.id) AS has_image "
                    + "FROM favorite f JOIN item i ON i.id = f.item_id";

    /** 新增收藏；重复收藏时静默忽略。 */
    public boolean add(int userId, int itemId) {
        return update(
                "INSERT OR IGNORE INTO favorite (user_id, item_id) VALUES (?, ?)",
                ps -> {
                    ps.setInt(1, userId);
                    ps.setInt(2, itemId);
                }) > 0;
    }

    public boolean remove(int userId, int itemId) {
        return update(
                "DELETE FROM favorite WHERE user_id = ? AND item_id = ?",
                ps -> {
                    ps.setInt(1, userId);
                    ps.setInt(2, itemId);
                }) > 0;
    }

    public boolean exists(int userId, int itemId) {
        return queryOptional(
                "SELECT 1 FROM favorite WHERE user_id = ? AND item_id = ? LIMIT 1",
                ps -> {
                    ps.setInt(1, userId);
                    ps.setInt(2, itemId);
                },
                rs -> 1).isPresent();
    }

    /** 某用户收藏的物品，按收藏时间倒序。 */
    public List<Item> findItemsByUser(int userId) {
        return queryList(
                SELECT_FAVORITE_ITEM + " WHERE f.user_id = ? ORDER BY f.created_at DESC",
                ps -> ps.setInt(1, userId),
                ItemDao::mapRow);
    }

    /** 某用户收藏的物品 ID 集合。 */
    public List<Integer> findItemIdsByUser(int userId) {
        return queryList(
                "SELECT item_id FROM favorite WHERE user_id = ?",
                ps -> ps.setInt(1, userId),
                rs -> rs.getInt(1));
    }
}
