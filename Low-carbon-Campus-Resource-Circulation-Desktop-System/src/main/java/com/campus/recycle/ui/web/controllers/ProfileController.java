package com.campus.recycle.ui.web.controllers;

import com.campus.recycle.model.User;
import com.campus.recycle.ui.AppServices;
import com.campus.recycle.ui.web.ApiContext;
import com.campus.recycle.ui.web.ApiRouter;
import com.campus.recycle.ui.web.Json;
import com.campus.recycle.ui.web.JsonViews;

/** 个人中心接口：资料、密码与个人汇总。 */
public final class ProfileController {

    private final AppServices services;

    public ProfileController(ApiRouter router, AppServices services) {
        this.services = services;
        router.get("/api/profile", this::read);
        router.post("/api/profile", this::update);
        router.post("/api/profile/password", this::password);
    }

    private void read(ApiContext context) throws Exception {
        User user = context.requireUser();
        context.json(200, new JsonViews(services, user)
                .profile(services.getProfileService().summarize(user.getId())));
    }

    private void update(ApiContext context) throws Exception {
        User user = context.requireUser();
        User updated = services.getUserService().updateProfile(user.getId(),
                context.form("nickname"), context.form("email"));
        context.json(200, new JsonViews(services, updated).user(updated));
    }

    private void password(ApiContext context) throws Exception {
        User user = context.requireUser();
        services.getUserService().changePassword(user.getId(),
                context.form("oldPassword"), context.form("newPassword"));
        context.json(200, Json.obj().put("ok", true));
    }
}
