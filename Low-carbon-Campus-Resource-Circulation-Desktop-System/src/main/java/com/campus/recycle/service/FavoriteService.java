package com.campus.recycle.service;

import com.campus.recycle.dao.FavoriteDao;
import com.campus.recycle.dao.ItemDao;
import com.campus.recycle.dao.UserDao;
import com.campus.recycle.exception.NotFoundException;
import com.campus.recycle.model.Item;

import java.util.List;

/**
 * 收藏业务逻辑：收藏 / 取消收藏 / 收藏列表。
 */
public class FavoriteService {

    private final FavoriteDao favoriteDao;
    private final ItemDao itemDao;
    private final UserDao userDao;

    public FavoriteService(FavoriteDao favoriteDao, ItemDao itemDao, UserDao userDao) {
        this.favoriteDao = favoriteDao;
        this.itemDao = itemDao;
        this.userDao = userDao;
    }

    /** 收藏物品；重复收藏保持幂等。 */
    public void add(int userId, int itemId) {
        requireUser(userId);
        requireItem(itemId);
        favoriteDao.add(userId, itemId);
    }

    public void remove(int userId, int itemId) {
        favoriteDao.remove(userId, itemId);
    }

    public boolean isFavorite(int userId, int itemId) {
        return favoriteDao.exists(userId, itemId);
    }

    /** 查询某用户收藏的物品列表。 */
    public List<Item> list(int userId) {
        requireUser(userId);
        return favoriteDao.findItemsByUser(userId);
    }

    /** 查询某用户收藏的物品 ID，用于批量标记列表中的收藏状态。 */
    public List<Integer> listItemIds(int userId) {
        return favoriteDao.findItemIdsByUser(userId);
    }

    private void requireUser(int userId) {
        if (userDao.findById(userId).isEmpty()) {
            throw new NotFoundException("用户不存在: id=" + userId);
        }
    }

    private void requireItem(int itemId) {
        if (itemDao.findById(itemId).isEmpty()) {
            throw new NotFoundException("物品不存在: id=" + itemId);
        }
    }
}
