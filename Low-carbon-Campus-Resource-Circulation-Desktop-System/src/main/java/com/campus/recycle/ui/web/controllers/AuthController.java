package com.campus.recycle.ui.web.controllers;

import com.campus.recycle.model.User;
import com.campus.recycle.ui.AppServices;
import com.campus.recycle.ui.web.ApiContext;
import com.campus.recycle.ui.web.ApiException;
import com.campus.recycle.ui.web.ApiRouter;
import com.campus.recycle.ui.web.Json;
import com.campus.recycle.ui.web.JsonViews;
import com.campus.recycle.ui.web.SessionStore;

/** 认证相关接口：登录、注册、当前用户、退出登录。 */
public final class AuthController {

    private final AppServices services;
    private final SessionStore sessions;

    public AuthController(ApiRouter router, AppServices services, SessionStore sessions) {
        this.services = services;
        this.sessions = sessions;
        router.get("/api/me", this::me);
        router.post("/api/login", this::login);
        router.post("/api/register", this::register);
        router.post("/api/logout", this::logout);
    }

    private void me(ApiContext context) throws Exception {
        User user = context.currentUser();
        if (user == null) {
            context.json(200, Json.obj());
            return;
        }
        context.json(200, new JsonViews(services, user).user(user));
    }

    private void login(ApiContext context) throws Exception {
        User user = services.getUserService().login(context.form("username"), context.form("password"));
        String token = sessions.create(user.getId());
        context.addHeader("Set-Cookie", SessionStore.sessionCookie(token));
        context.json(200, new JsonViews(services, user).user(user));
    }

    private void register(ApiContext context) throws Exception {
        if (!context.form("password").equals(context.form("confirm"))) {
            throw new ApiException(400, "两次输入的密码不一致");
        }
        User user = services.getUserService().register(
                context.form("username"), context.form("password"),
                context.form("nickname"), context.form("email"));
        String token = sessions.create(user.getId());
        context.addHeader("Set-Cookie", SessionStore.sessionCookie(token));
        context.json(200, new JsonViews(services, user).user(user));
    }

    private void logout(ApiContext context) throws Exception {
        sessions.invalidate(context.sessionToken());
        context.addHeader("Set-Cookie", SessionStore.clearCookie());
        context.json(200, Json.obj().put("ok", true));
    }
}
