package com.campus.recycle.ui;

import com.campus.recycle.dao.CategoryDao;
import com.campus.recycle.dao.FavoriteDao;
import com.campus.recycle.dao.FlowRecordDao;
import com.campus.recycle.dao.ItemDao;
import com.campus.recycle.dao.ItemImageDao;
import com.campus.recycle.dao.RefundDao;
import com.campus.recycle.dao.ReviewDao;
import com.campus.recycle.dao.StatisticsDao;
import com.campus.recycle.dao.UserDao;
import com.campus.recycle.db.DatabaseInitializer;
import com.campus.recycle.service.AdminService;
import com.campus.recycle.service.CategoryService;
import com.campus.recycle.service.CreditService;
import com.campus.recycle.service.FavoriteService;
import com.campus.recycle.service.FlowService;
import com.campus.recycle.service.ItemService;
import com.campus.recycle.service.ProfileService;
import com.campus.recycle.service.RefundService;
import com.campus.recycle.service.ReviewService;
import com.campus.recycle.service.StatisticsService;
import com.campus.recycle.service.UserService;

/**
 * Application composition root: initializes persistence and assembles services.
 */
public final class AppServices {

    private final UserService userService;
    private final ItemService itemService;
    private final CategoryService categoryService;
    private final FavoriteService favoriteService;
    private final FlowService flowService;
    private final ReviewService reviewService;
    private final StatisticsService statisticsService;
    private final AdminService adminService;
    private final CreditService creditService;
    private final ProfileService profileService;
    private final RefundService refundService;

    private AppServices() {
        UserDao userDao = new UserDao();
        CategoryDao categoryDao = new CategoryDao();
        ItemDao itemDao = new ItemDao();
        ItemImageDao itemImageDao = new ItemImageDao();
        FavoriteDao favoriteDao = new FavoriteDao();
        FlowRecordDao flowRecordDao = new FlowRecordDao();
        ReviewDao reviewDao = new ReviewDao();
        RefundDao refundDao = new RefundDao();
        StatisticsDao statisticsDao = new StatisticsDao();
        creditService = new CreditService(userDao);
        userService = new UserService(userDao);
        itemService = new ItemService(itemDao, categoryDao, userDao, itemImageDao);
        categoryService = new CategoryService(categoryDao, itemDao);
        favoriteService = new FavoriteService(favoriteDao, itemDao, userDao);
        flowService = new FlowService(flowRecordDao, itemDao, userDao, creditService);
        reviewService = new ReviewService(reviewDao, flowRecordDao, userDao, creditService,
                refundDao);
        refundService = new RefundService(refundDao, flowRecordDao, itemDao);
        statisticsService = new StatisticsService(statisticsDao);
        adminService = new AdminService(userDao, itemDao, flowRecordDao, categoryService,
                creditService);
        profileService = new ProfileService(userDao, itemDao, flowRecordDao, favoriteDao,
                reviewService);
    }

    public static AppServices initialize() {
        DatabaseInitializer.initSchema();
        DatabaseInitializer.seed();
        return new AppServices();
    }

    public UserService getUserService() {
        return userService;
    }

    public ItemService getItemService() {
        return itemService;
    }

    public CategoryService getCategoryService() {
        return categoryService;
    }

    public FavoriteService getFavoriteService() {
        return favoriteService;
    }

    public FlowService getFlowService() {
        return flowService;
    }

    public ReviewService getReviewService() {
        return reviewService;
    }

    public StatisticsService getStatisticsService() {
        return statisticsService;
    }

    public AdminService getAdminService() {
        return adminService;
    }

    public CreditService getCreditService() {
        return creditService;
    }

    public ProfileService getProfileService() {
        return profileService;
    }

    public RefundService getRefundService() {
        return refundService;
    }
}
