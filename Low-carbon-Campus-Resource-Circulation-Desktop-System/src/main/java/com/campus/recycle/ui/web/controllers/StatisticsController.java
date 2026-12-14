package com.campus.recycle.ui.web.controllers;

import com.campus.recycle.model.Statistics;
import com.campus.recycle.model.User;
import com.campus.recycle.ui.AppServices;
import com.campus.recycle.ui.web.ApiContext;
import com.campus.recycle.ui.web.ApiRouter;
import com.campus.recycle.ui.web.JsonViews;

/** 数据统计接口：按角色返回平台 / 个人统计，并支持 CSV 导出。 */
public final class StatisticsController {

    private final AppServices services;

    public StatisticsController(ApiRouter router, AppServices services) {
        this.services = services;
        router.get("/api/stats", this::read);
        router.get("/api/stats/export", this::export);
    }

    private void read(ApiContext context) throws Exception {
        User user = context.requireUser();
        JsonViews views = new JsonViews(services, user);
        if (user.isAdmin()) {
            context.json(200, views.statistics(services.getStatisticsService().summary()));
        } else {
            context.json(200, views.personalStatistics(
                    services.getStatisticsService().personal(user.getId())));
        }
    }

    private void export(ApiContext context) throws Exception {
        User user = context.requireUser();
        if (user.isAdmin()) {
            Statistics statistics = services.getStatisticsService().summary();
            context.csv("campus-stats.csv", services.getStatisticsService().toCsv(statistics));
        } else {
            context.csv("my-stats.csv", services.getStatisticsService().toCsv(
                    services.getStatisticsService().personal(user.getId())));
        }
    }
}
