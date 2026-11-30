package com.campus.recycle.service;

import com.campus.recycle.TestDatabaseSupport;
import com.campus.recycle.dao.CategoryDao;
import com.campus.recycle.dao.FlowRecordDao;
import com.campus.recycle.dao.ItemDao;
import com.campus.recycle.dao.UserDao;
import com.campus.recycle.exception.PermissionDeniedException;
import com.campus.recycle.exception.ValidationException;
import com.campus.recycle.model.Category;
import com.campus.recycle.model.FlowRecord;
import com.campus.recycle.model.FlowStatus;
import com.campus.recycle.model.Item;
import com.campus.recycle.model.ItemStatus;
import com.campus.recycle.model.User;
import com.campus.recycle.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AdminServiceTest extends TestDatabaseSupport {

    private final UserDao userDao = new UserDao();
    private final CategoryDao categoryDao = new CategoryDao();
    private final ItemDao itemDao = new ItemDao();
    private final FlowRecordDao flowRecordDao = new FlowRecordDao();
    private final CategoryService categoryService = new CategoryService(categoryDao, itemDao);
    private final CreditService creditService = new CreditService(userDao);
    private final AdminService adminService =
            new AdminService(userDao, itemDao, flowRecordDao, categoryService, creditService);

    private int adminId;
    private int studentId;
    private int categoryId;
    private int itemId;

    @BeforeEach
    void setUpData() {
        adminId = userDao.insert(new User(null, "admin", "h", "s", UserRole.ADMIN, 100, null, null, null));
        studentId = userDao.insert(new User(null, "student", "h", "s", UserRole.STUDENT, 100, null, null, null));
        categoryId = categoryDao.insert(new Category(null, "教材书籍", ""));
        itemId = itemDao.insert(new Item(null, studentId, categoryId, "高等数学", "", 20.0,
                ItemStatus.AVAILABLE, List.of(), null, null));
    }

    @Test
    void nonAdminCannotAccessAdminFeatures() {
        assertThrows(PermissionDeniedException.class, () -> adminService.listUsers(studentId));
        assertThrows(PermissionDeniedException.class,
                () -> adminService.removeItem(itemId, studentId));
        assertThrows(PermissionDeniedException.class,
                () -> adminService.createCategory(studentId, "新分类", ""));
    }

    @Test
    void adminListsUsersAndItems() {
        assertEquals(2, adminService.listUsers(adminId).size());
        assertEquals(1, adminService.listItems(adminId).size());
    }

    @Test
    void adminRemoveItemCancelsPendingFlowAndPenalizesSeller() {
        int flowId = flowRecordDao.insert(new FlowRecord(null, itemId, studentId, adminId,
                FlowStatus.PENDING, null, null));

        adminService.removeItem(itemId, adminId);

        assertEquals(ItemStatus.REMOVED, itemDao.findById(itemId).orElseThrow().getStatus());
        assertEquals(FlowStatus.CANCELLED,
                flowRecordDao.findById(flowId).orElseThrow().getStatus());
        assertEquals(100 - CreditService.VIOLATION_PENALTY,
                userDao.findById(studentId).orElseThrow().getCreditScore());    }

    @Test
    void adminCanCreateAndDeleteEmptyCategory() {
        Category category = adminService.createCategory(adminId, "运动器材", "球类与健身用品");

        adminService.deleteCategory(adminId, category.getId());

        assertEquals(0, categoryDao.findAll().stream()
                .filter(existing -> existing.getId().equals(category.getId()))
                .count());
    }

    @Test
    void cannotDeleteCategoryInUse() {
        assertThrows(ValidationException.class, () -> adminService.deleteCategory(adminId, categoryId));
    }
}
