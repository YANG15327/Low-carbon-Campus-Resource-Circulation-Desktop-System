package com.campus.recycle.ui.web.controllers;

import com.campus.recycle.model.Category;
import com.campus.recycle.model.User;
import com.campus.recycle.ui.AppServices;
import com.campus.recycle.ui.web.ApiContext;
import com.campus.recycle.ui.web.ApiRouter;
import com.campus.recycle.ui.web.Json;
import com.campus.recycle.ui.web.JsonViews;

/** 管理员后台接口：用户、物品与分类维护。 */
public final class AdminController {

    private final AppServices services;

    public AdminController(ApiRouter router, AppServices services) {
        this.services = services;
        router.get("/api/admin/users", this::users);
        router.get("/api/admin/items", this::items);
        router.post("/api/admin/items/{id}/remove", this::removeItem);
        router.post("/api/admin/categories", this::createCategory);
        router.post("/api/admin/categories/{id}/delete", this::deleteCategory);
    }

    private void users(ApiContext context) throws Exception {
        User admin = context.requireAdmin();
        JsonViews views = new JsonViews(services, admin);
        context.json(200, views.users(services.getAdminService().listUsers(admin.getId())));
    }

    private void items(ApiContext context) throws Exception {
        User admin = context.requireAdmin();
        JsonViews views = new JsonViews(services, admin);
        context.json(200, views.items(services.getAdminService().listItems(admin.getId())));
    }

    private void removeItem(ApiContext context) throws Exception {
        User admin = context.requireAdmin();
        services.getAdminService().removeItem(context.pathInt("id"), admin.getId());
        context.json(200, Json.obj().put("ok", true));
    }

    private void createCategory(ApiContext context) throws Exception {
        User admin = context.requireAdmin();
        Category category = services.getAdminService().createCategory(admin.getId(),
                context.form("name"), context.form("description"));
        context.json(200, new JsonViews(services, admin).category(category));
    }

    private void deleteCategory(ApiContext context) throws Exception {
        User admin = context.requireAdmin();
        services.getAdminService().deleteCategory(admin.getId(), context.pathInt("id"));
        context.json(200, Json.obj().put("ok", true));
    }
}
