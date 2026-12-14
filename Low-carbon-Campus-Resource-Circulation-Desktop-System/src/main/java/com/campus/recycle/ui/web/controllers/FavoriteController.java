package com.campus.recycle.ui.web.controllers;

import com.campus.recycle.model.User;
import com.campus.recycle.ui.AppServices;
import com.campus.recycle.ui.web.ApiContext;
import com.campus.recycle.ui.web.ApiRouter;
import com.campus.recycle.ui.web.Json;
import com.campus.recycle.ui.web.JsonViews;

/** 收藏接口：我的收藏列表与收藏 / 取消收藏。 */
public final class FavoriteController {

    private final AppServices services;

    public FavoriteController(ApiRouter router, AppServices services) {
        this.services = services;
        router.get("/api/favorites", this::list);
        router.post("/api/items/{id}/favorite", context -> toggle(context, true));
        router.delete("/api/items/{id}/favorite", context -> toggle(context, false));
    }

    private void list(ApiContext context) throws Exception {
        User user = context.requireUser();
        JsonViews views = new JsonViews(services, user);
        context.json(200, views.items(services.getFavoriteService().list(user.getId())));
    }

    private void toggle(ApiContext context, boolean favorite) throws Exception {
        User user = context.requireUser();
        int itemId = context.pathInt("id");
        if (favorite) {
            services.getFavoriteService().add(user.getId(), itemId);
        } else {
            services.getFavoriteService().remove(user.getId(), itemId);
        }
        context.json(200, Json.obj().put("ok", true).put("favorited", favorite));
    }
}
