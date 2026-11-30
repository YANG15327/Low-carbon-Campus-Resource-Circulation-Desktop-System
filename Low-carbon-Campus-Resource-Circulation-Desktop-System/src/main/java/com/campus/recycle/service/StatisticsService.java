package com.campus.recycle.service;

import com.campus.recycle.dao.StatisticsDao;
import com.campus.recycle.dao.UserDao;
import com.campus.recycle.exception.NotFoundException;
import com.campus.recycle.model.CategoryStat;
import com.campus.recycle.model.FlowStatus;
import com.campus.recycle.model.ItemStatus;
import com.campus.recycle.model.PersonalStatistics;
import com.campus.recycle.model.Statistics;
import com.campus.recycle.model.User;

/**
 * 数据统计业务逻辑。
 *
 * <p>平台级统计（全站物品、用户、流转）仅供管理员查看；普通学生只能查看与
 * 自己相关的个人统计，避免暴露他人数据。</p>
 */
public class StatisticsService {

    private final StatisticsDao statisticsDao;
    private final UserDao userDao;

    public StatisticsService(StatisticsDao statisticsDao) {
        this(statisticsDao, new UserDao());
    }

    public StatisticsService(StatisticsDao statisticsDao, UserDao userDao) {
        this.statisticsDao = statisticsDao;
        this.userDao = userDao;
    }

    /** 全平台统计（仅管理员使用）。 */
    public Statistics summary() {
        return new Statistics(
                statisticsDao.countItems(),
                statisticsDao.countItemsByStatus(ItemStatus.AVAILABLE),
                statisticsDao.countItemsByStatus(ItemStatus.RESERVED),
                statisticsDao.countItemsByStatus(ItemStatus.SOLD),
                statisticsDao.countItemsByStatus(ItemStatus.REMOVED),
                statisticsDao.countUsers(),
                statisticsDao.countFavorites(),
                statisticsDao.countFlows(),
                statisticsDao.countFlowsByStatus(FlowStatus.COMPLETED),
                statisticsDao.countRefunds(),
                statisticsDao.carbonReductionKg(),
                statisticsDao.categoryStats());
    }

    /** 个人统计：只包含本人发布、成交、退货、收藏与减排数据。 */
    public PersonalStatistics personal(int userId) {
        User user = userDao.findById(userId)
                .orElseThrow(() -> new NotFoundException("用户不存在: id=" + userId));
        return new PersonalStatistics(
                user.getNickname() == null || user.getNickname().isBlank()
                        ? user.getUsername() : user.getNickname(),
                statisticsDao.countItemsBySeller(userId, null),
                statisticsDao.countItemsBySeller(userId, ItemStatus.AVAILABLE),
                statisticsDao.countItemsBySeller(userId, ItemStatus.SOLD),
                statisticsDao.countItemsBySeller(userId, ItemStatus.REMOVED),
                statisticsDao.countCompletedFlows(userId, true),
                statisticsDao.countCompletedFlows(userId, false),
                statisticsDao.countRefundsByBuyer(userId),
                statisticsDao.countFavoritesByUser(userId),
                statisticsDao.carbonReductionBySeller(userId),
                statisticsDao.categoryStatsBySeller(userId));
    }

    /** 生成分类流转统计 CSV（含 UTF-8 BOM，便于 Excel 正确识别中文）。 */
    public String toCsv(Statistics statistics) {
        StringBuilder csv = new StringBuilder("\uFEFF");
        csv.append("分类,物品总数,成交流转数\n");
        for (CategoryStat category : statistics.getCategories()) {
            csv.append(escapeCsv(category.getCategoryName())).append(',')
                    .append(category.getItemCount()).append(',')
                    .append(category.getCompletedFlows()).append('\n');
        }
        csv.append("合计,").append(statistics.getTotalItems()).append(',')
                .append(statistics.getCompletedFlows()).append('\n');
        return csv.toString();
    }

    /** 生成个人统计 CSV：只包含本人发布物品与卖出数据。 */
    public String toCsv(PersonalStatistics statistics) {
        StringBuilder csv = new StringBuilder("\uFEFF");
        csv.append(statistics.getNickname()).append(" 的个人统计\n");
        csv.append("指标,数值\n");
        csv.append("发布物品,").append(statistics.getPublishedItems()).append('\n');
        csv.append("在售物品,").append(statistics.getAvailableItems()).append('\n');
        csv.append("已售出,").append(statistics.getSoldItems()).append('\n');
        csv.append("已下架,").append(statistics.getRemovedItems()).append('\n');
        csv.append("作为买家成交,").append(statistics.getCompletedAsBuyer()).append('\n');
        csv.append("作为卖家成交,").append(statistics.getCompletedAsSeller()).append('\n');
        csv.append("退货退款,").append(statistics.getRefundedFlows()).append('\n');
        csv.append("收藏物品,").append(statistics.getFavoriteItems()).append('\n');
        csv.append("低碳减排估算(kg CO2e),").append(statistics.getCarbonReductionKg()).append('\n');
        csv.append('\n').append("分类,我发布的物品数,我卖出的次数\n");
        for (CategoryStat category : statistics.getCategories()) {
            csv.append(escapeCsv(category.getCategoryName())).append(',')
                    .append(category.getItemCount()).append(',')
                    .append(category.getCompletedFlows()).append('\n');
        }
        return csv.toString();
    }

    private static String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return '"' + value.replace("\"", "\"\"") + '"';
        }
        return value;
    }
}
