package com.campus.recycle.ui.web.controllers;

import com.campus.recycle.ui.AppServices;
import com.campus.recycle.ui.web.ApiContext;
import com.campus.recycle.ui.web.ApiRouter;
import com.campus.recycle.ui.web.JsonViews;

/** 分类接口：下拉框与分类标签数据。 */
public final class CategoryController {

    private final AppServices services;

    public CategoryController(ApiRouter router, AppServices services) {
        this.services = services;
        router.get("/api/categories", this::list);
    }

    private void list(ApiContext context) throws Exception {
        JsonViews views = new JsonViews(services, context.currentUser());
        context.json(200, views.categories(services.getCategoryService().findAll()));
    }
}
