package com.campus.recycle.service;

import com.campus.recycle.TestDatabaseSupport;
import com.campus.recycle.dao.CategoryDao;
import com.campus.recycle.dao.FavoriteDao;
import com.campus.recycle.dao.FlowRecordDao;
import com.campus.recycle.dao.ItemDao;
import com.campus.recycle.dao.StatisticsDao;
import com.campus.recycle.dao.UserDao;
import com.campus.recycle.model.Category;
import com.campus.recycle.model.FlowRecord;
import com.campus.recycle.model.FlowStatus;
import com.campus.recycle.model.Item;
import com.campus.recycle.model.ItemStatus;
import com.campus.recycle.model.PersonalStatistics;
import com.campus.recycle.model.Statistics;
import com.campus.recycle.model.User;
import com.campus.recycle.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatisticsServiceTest extends TestDatabaseSupport {

    private final UserDao userDao = new UserDao();
    private final CategoryDao categoryDao = new CategoryDao();
    private final ItemDao itemDao = new ItemDao();
    private final FlowRecordDao flowRecordDao = new FlowRecordDao();
    private final FavoriteDao favoriteDao = new FavoriteDao();
    private final StatisticsService statisticsService = new StatisticsService(new StatisticsDao());

    private int sellerId;
    private int buyerId;

    @BeforeEach
    void setUpData() {
        sellerId = userDao.insert(new User(null, "seller", "h", "s", UserRole.STUDENT, 100, null, null, null));
        buyerId = userDao.insert(new User(null, "buyer", "h", "s", UserRole.STUDENT, 100, null, null, null));
        int categoryId = categoryDao.insert(new Category(null, "数码配件", ""));
        int soldItemId = itemDao.insert(new Item(null, sellerId, categoryId, "耳机", "", 100.0,
                ItemStatus.SOLD, List.of(), null, null));
        int availableItemId = itemDao.insert(new Item(null, sellerId, categoryId, "充电器", "", 50.0,
                ItemStatus.AVAILABLE, List.of(), null, null));
        flowRecordDao.insert(new FlowRecord(null, soldItemId, buyerId, sellerId,
                FlowStatus.COMPLETED, null, LocalDateTime.now()));
        flowRecordDao.insert(new FlowRecord(null, availableItemId, buyerId, sellerId,
                FlowStatus.PENDING, null, null));
        favoriteDao.add(buyerId, availableItemId);
    }

    @Test
    void summaryAggregatesItemFlowAndCarbonData() {
        Statistics statistics = statisticsService.summary();

        assertEquals(2, statistics.getTotalItems());
        assertEquals(1, statistics.getAvailableItems());
        assertEquals(1, statistics.getSoldItems());
        assertEquals(2, statistics.getTotalUsers());
        assertEquals(1, statistics.getTotalFavorites());
        assertEquals(2, statistics.getTotalFlows());
        assertEquals(1, statistics.getCompletedFlows());
        assertEquals(8.0, statistics.getCarbonReductionKg());
        assertEquals(1, statistics.getCategories().size());
        assertEquals(2, statistics.getCategories().get(0).getItemCount());
        assertEquals(1, statistics.getCategories().get(0).getCompletedFlows());
    }

    @Test
    void csvContainsCategoryRowsAndTotal() {
        String csv = statisticsService.toCsv(statisticsService.summary());

        assertTrue(csv.startsWith("\uFEFF分类,物品总数,成交流转数"));
        assertTrue(csv.contains("数码配件,2,1"));
        assertTrue(csv.contains("合计,2,1"));
    }

    @Test
    void personalStatsOnlyCoverOwnData() {
        PersonalStatistics personal = statisticsService.personal(sellerId);

        assertEquals(2, personal.getPublishedItems());
        assertEquals(1, personal.getAvailableItems());
        assertEquals(1, personal.getSoldItems());
        assertEquals(0, personal.getCompletedAsBuyer());
        assertEquals(1, personal.getCompletedAsSeller());
        assertEquals(0, personal.getRefundedFlows());
        assertEquals(0, personal.getFavoriteItems());
        assertEquals(8.0, personal.getCarbonReductionKg());
        assertEquals(2, personal.getCategories().get(0).getItemCount());
        assertEquals(1, personal.getCategories().get(0).getCompletedFlows());
    }

    @Test
    void personalStatsForBuyerExcludeOtherSellersItems() {
        PersonalStatistics personal = statisticsService.personal(buyerId);

        assertEquals(0, personal.getPublishedItems());
        assertEquals(1, personal.getCompletedAsBuyer());
        assertEquals(1, personal.getFavoriteItems());
        assertEquals(0.0, personal.getCarbonReductionKg());
    }

    @Test
    void personalCsvContainsOnlyOwnSummary() {
        String csv = statisticsService.toCsv(statisticsService.personal(sellerId));

        assertTrue(csv.contains("发布物品,2"));
        assertTrue(csv.contains("作为卖家成交,1"));
        assertFalse(csv.contains("注册用户"));
    }
}
