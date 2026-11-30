package com.campus.recycle.dao;

import com.campus.recycle.model.ItemImage;

import java.util.Optional;

/** 物品图片数据访问对象：每个物品最多一张图片。 */
public class ItemImageDao extends DaoSupport {

    public void save(int itemId, String contentType, byte[] data) {
        update(
                "INSERT INTO item_image (item_id, content_type, data, updated_at) "
                        + "VALUES (?, ?, ?, datetime('now', 'localtime')) "
                        + "ON CONFLICT(item_id) DO UPDATE SET "
                        + "content_type = excluded.content_type, data = excluded.data, "
                        + "updated_at = excluded.updated_at",
                ps -> {
                    ps.setInt(1, itemId);
                    ps.setString(2, contentType);
                    ps.setBytes(3, data);
                });
    }

    public Optional<ItemImage> findByItemId(int itemId) {
        return queryOptional(
                "SELECT content_type, data FROM item_image WHERE item_id = ?",
                ps -> ps.setInt(1, itemId),
                rs -> new ItemImage(rs.getString("content_type"), rs.getBytes("data")));
    }

    public boolean deleteByItemId(int itemId) {
        return update("DELETE FROM item_image WHERE item_id = ?", ps -> ps.setInt(1, itemId)) > 0;
    }
}
