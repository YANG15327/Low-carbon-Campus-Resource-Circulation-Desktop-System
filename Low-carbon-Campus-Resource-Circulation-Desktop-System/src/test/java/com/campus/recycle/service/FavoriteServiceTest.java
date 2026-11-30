package com.campus.recycle.service;

import com.campus.recycle.TestDatabaseSupport;
import com.campus.recycle.dao.CategoryDao;
import com.campus.recycle.dao.FavoriteDao;
import com.campus.recycle.dao.ItemDao;
import com.campus.recycle.dao.UserDao;
import com.campus.recycle.exception.NotFoundException;
import com.campus.recycle.model.Category;
import com.campus.recycle.model.Item;
import com.campus.recycle.model.ItemStatus;
import com.campus.recycle.model.User;
import com.campus.recycle.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FavoriteServiceTest extends TestDatabaseSupport {

    private final UserDao userDao = new UserDao();
    private final CategoryDao categoryDao = new CategoryDao();
    private final ItemDao itemDao = new ItemDao();
    private final FavoriteService favoriteService =
            new FavoriteService(new FavoriteDao(), itemDao, userDao);

    private int userId;
    private int itemId;

    @BeforeEach
    void setUpData() {
        userId = userDao.insert(new User(null, "student", "h", "s", UserRole.STUDENT, 100, null, null, null));
        int sellerId = userDao.insert(new User(null, "seller", "h", "s", UserRole.STUDENT, 100, null, null, null));
        int categoryId = categoryDao.insert(new Category(null, "教材书籍", ""));
        itemId = itemDao.insert(new Item(null, sellerId, categoryId, "高等数学", "", 20.0,
                ItemStatus.AVAILABLE, List.of(), null, null));
    }

    @Test
    void addAndListFavoriteItems() {
        favoriteService.add(userId, itemId);

        assertTrue(favoriteService.isFavorite(userId, itemId));
        List<Item> favorites = favoriteService.list(userId);
        assertEquals(1, favorites.size());
        assertEquals("高等数学", favorites.get(0).getName());
    }

    @Test
    void duplicateAddIsIdempotent() {
        favoriteService.add(userId, itemId);
        favoriteService.add(userId, itemId);

        assertEquals(1, favoriteService.list(userId).size());
    }

    @Test
    void removeFavorite() {
        favoriteService.add(userId, itemId);

        favoriteService.remove(userId, itemId);

        assertFalse(favoriteService.isFavorite(userId, itemId));
        assertTrue(favoriteService.list(userId).isEmpty());
    }

    @Test
    void addRejectsMissingItem() {
        assertThrows(NotFoundException.class, () -> favoriteService.add(userId, 9999));
    }

    @Test
    void addRejectsMissingUser() {
        assertThrows(NotFoundException.class, () -> favoriteService.add(9999, itemId));
    }
}
