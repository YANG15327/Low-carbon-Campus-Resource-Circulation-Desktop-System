package com.campus.recycle.service;

import com.campus.recycle.dao.FlowRecordDao;
import com.campus.recycle.dao.ItemDao;
import com.campus.recycle.dao.UserDao;
import com.campus.recycle.exception.NotFoundException;
import com.campus.recycle.exception.PermissionDeniedException;
import com.campus.recycle.exception.ValidationException;
import com.campus.recycle.model.Category;
import com.campus.recycle.model.FlowStatus;
import com.campus.recycle.model.Item;
import com.campus.recycle.model.ItemStatus;
import com.campus.recycle.model.User;
import com.campus.recycle.util.TransactionTemplate;

import java.util.List;

/**
 * 管理员后台业务逻辑：用户列表、违规物品下架、分类维护。
 */
public class AdminService {

    private final UserDao userDao;
    private final ItemDao itemDao;
    private final FlowRecordDao flowRecordDao;
    private final CategoryService categoryService;
    private final CreditService creditService;

    public AdminService(UserDao userDao, ItemDao itemDao, FlowRecordDao flowRecordDao,
                        CategoryService categoryService, CreditService creditService) {
        this.userDao = userDao;
        this.itemDao = itemDao;
        this.flowRecordDao = flowRecordDao;
        this.categoryService = categoryService;
        this.creditService = creditService;
    }

    public List<User> listUsers(int adminId) {
        requireAdmin(adminId);
        return userDao.findAll();
    }

    public List<Item> listItems(int adminId) {
        requireAdmin(adminId);
        return itemDao.findAll();
    }

    /** 管理员下架违规物品，取消待处理流转，并对卖家按违规扣分。 */
    public void removeItem(int itemId, int adminId) {
        requireAdmin(adminId);
        TransactionTemplate.execute(() -> {
            Item item = itemDao.findById(itemId)
                    .orElseThrow(() -> new NotFoundException("物品不存在: id=" + itemId));
            if (item.getStatus() == ItemStatus.REMOVED) {
                throw new ValidationException("该物品已下架");
            }
            itemDao.updateStatus(itemId, ItemStatus.REMOVED);
            flowRecordDao.findPendingByItem(itemId)
                    .ifPresent(flow -> flowRecordDao.updateStatus(flow.getId(), FlowStatus.CANCELLED));
            creditService.applyDelta(item.getSellerId(), -CreditService.VIOLATION_PENALTY);
        });
    }

    public Category createCategory(int adminId, String name, String description) {
        requireAdmin(adminId);
        return categoryService.create(name, description);
    }

    public void deleteCategory(int adminId, int categoryId) {
        requireAdmin(adminId);
        categoryService.delete(categoryId);
    }

    private void requireAdmin(int userId) {
        User user = userDao.findById(userId)
                .orElseThrow(() -> new NotFoundException("用户不存在: id=" + userId));
        if (!user.isAdmin()) {
            throw new PermissionDeniedException("仅管理员可访问后台");
        }
    }
}
