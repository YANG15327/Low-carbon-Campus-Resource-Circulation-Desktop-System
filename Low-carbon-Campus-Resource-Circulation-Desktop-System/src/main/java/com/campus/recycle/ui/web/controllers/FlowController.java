package com.campus.recycle.ui.web.controllers;

import com.campus.recycle.model.FlowRecord;
import com.campus.recycle.model.Review;
import com.campus.recycle.model.User;
import com.campus.recycle.ui.AppServices;
import com.campus.recycle.ui.web.ApiContext;
import com.campus.recycle.ui.web.ApiRouter;
import com.campus.recycle.ui.web.Json;
import com.campus.recycle.ui.web.JsonViews;

/** 交易流转接口：预订、购买、取消、退货与互评。 */
public final class FlowController {

    private final AppServices services;

    public FlowController(ApiRouter router, AppServices services) {
        this.services = services;
        router.get("/api/flows/mine", this::mine);
        router.post("/api/items/{id}/reserve", this::reserve);
        router.post("/api/items/{id}/purchase", this::purchase);
        router.post("/api/flows/{id}/cancel", this::cancel);
        router.post("/api/flows/{id}/refund", this::refund);
        router.post("/api/flows/{id}/review", this::review);
    }

    private void mine(ApiContext context) throws Exception {
        User user = context.requireUser();
        JsonViews views = new JsonViews(services, user);
        context.json(200, views.flows(services.getFlowService().listMine(user.getId())));
    }

    private void reserve(ApiContext context) throws Exception {
        User user = context.requireUser();
        FlowRecord flow = services.getFlowService().reserve(context.pathInt("id"), user.getId());
        context.json(200, new JsonViews(services, user).flow(flow));
    }

    private void purchase(ApiContext context) throws Exception {
        User user = context.requireUser();
        FlowRecord flow = services.getFlowService().purchase(context.pathInt("id"), user.getId());
        context.json(200, new JsonViews(services, user).flow(flow));
    }

    private void cancel(ApiContext context) throws Exception {
        User user = context.requireUser();
        services.getFlowService().cancel(context.pathInt("id"), user.getId());
        context.json(200, Json.obj().put("ok", true));
    }

    private void refund(ApiContext context) throws Exception {
        User user = context.requireUser();
        services.getRefundService().request(context.pathInt("id"), user.getId(),
                context.form("reason"));
        context.json(200, Json.obj().put("ok", true));
    }

    private void review(ApiContext context) throws Exception {
        User user = context.requireUser();
        int rating;
        try {
            rating = Integer.parseInt(context.form("rating", "0"));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("评分必须为 1-5 星");
        }
        Review review = services.getReviewService().submit(
                context.pathInt("id"), user.getId(), rating, context.form("comment"));
        context.json(200, new JsonViews(services, user).review(review));
    }
}
