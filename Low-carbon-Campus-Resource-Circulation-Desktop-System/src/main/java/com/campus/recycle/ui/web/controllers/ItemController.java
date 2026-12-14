package com.campus.recycle.ui.web.controllers;

import com.campus.recycle.model.Item;
import com.campus.recycle.model.ItemImage;
import com.campus.recycle.model.ItemSearchCriteria;
import com.campus.recycle.model.ItemStatus;
import com.campus.recycle.model.User;
import com.campus.recycle.ui.AppServices;
import com.campus.recycle.ui.web.ApiContext;
import com.campus.recycle.ui.web.ApiException;
import com.campus.recycle.ui.web.ApiRouter;
import com.campus.recycle.ui.web.Json;
import com.campus.recycle.ui.web.JsonViews;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/** 闲置物品接口：检索、发布、编辑、下架与图片读取。 */
public final class ItemController {

    private final AppServices services;

    public ItemController(ApiRouter router, AppServices services) {
        this.services = services;
        router.get("/api/items", this::list);
        router.post("/api/items", this::create);
        router.get("/api/items/mine", this::mine);
        router.get("/api/items/{id}/image", this::image);
        router.put("/api/items/{id}", this::update);
        router.post("/api/items/{id}/remove", this::remove);
    }

    private void list(ApiContext context) throws Exception {
        JsonViews views = new JsonViews(services, context.currentUser());
        context.json(200, views.items(services.getItemService().search(criteria(context))));
    }

    private void mine(ApiContext context) throws Exception {
        User user = context.requireUser();
        JsonViews views = new JsonViews(services, user);
        context.json(200, views.items(services.getItemService().search(
                ItemSearchCriteria.builder().sellerId(user.getId()).build())));
    }

    private void create(ApiContext context) throws Exception {
        User user = context.requireUser();
        Map<String, String> form = context.form();
        Item item = services.getItemService().publish(
                user.getId(), intField(form, "categoryId"), form.get("name"),
                form.getOrDefault("description", ""), doubleField(form, "price"),
                parseTags(form.getOrDefault("tags", "")), readImage(form));
        context.json(200, new JsonViews(services, user).item(item));
    }

    private void update(ApiContext context) throws Exception {
        User user = context.requireUser();
        Map<String, String> form = context.form();
        Item item = services.getItemService().update(
                context.pathInt("id"), user.getId(), intField(form, "categoryId"),
                form.get("name"), form.getOrDefault("description", ""),
                doubleField(form, "price"), parseTags(form.getOrDefault("tags", "")),
                readImage(form),
                Boolean.parseBoolean(form.getOrDefault("removeImage", "false")));
        context.json(200, new JsonViews(services, user).item(item));
    }

    private void remove(ApiContext context) throws Exception {
        User user = context.requireUser();
        services.getItemService().remove(context.pathInt("id"), user.getId());
        context.json(200, Json.obj().put("ok", true));
    }

    private void image(ApiContext context) throws Exception {
        ItemImage image = services.getItemService().findImage(context.pathInt("id")).orElse(null);
        if (image == null) {
            context.error(404, "图片不存在");
            return;
        }
        context.setHeader("Cache-Control", "no-store");
        context.bytes(200, image.getContentType(), image.getData());
    }

    private ItemSearchCriteria criteria(ApiContext context) {
        ItemSearchCriteria.Builder builder = ItemSearchCriteria.builder()
                .keyword(context.query("keyword"));
        if (!context.query("categoryId").isBlank()) {
            builder.categoryId(Integer.valueOf(context.query("categoryId")));
        }
        if (!context.query("status").isBlank()) {
            builder.status(ItemStatus.valueOf(context.query("status")));
        }
        String minPrice = context.query("minPrice");
        String maxPrice = context.query("maxPrice");
        if (!minPrice.isBlank()) {
            builder.priceBetween(Double.valueOf(minPrice),
                    maxPrice.isBlank() ? null : Double.valueOf(maxPrice));
        } else if (!maxPrice.isBlank()) {
            builder.priceBetween(null, Double.valueOf(maxPrice));
        }
        return builder.build();
    }

    private static int intField(Map<String, String> form, String name) {
        try {
            return Integer.parseInt(form.get(name));
        } catch (NumberFormatException | NullPointerException e) {
            throw new ApiException(400, "参数不正确: " + name);
        }
    }

    private static double doubleField(Map<String, String> form, String name) {
        try {
            return Double.parseDouble(form.get(name));
        } catch (NumberFormatException | NullPointerException e) {
            throw new ApiException(400, "参数不正确: " + name);
        }
    }

    private static List<String> parseTags(String text) {
        List<String> tags = new ArrayList<>();
        for (String tag : text.split("[,，]")) {
            if (!tag.trim().isBlank()) {
                tags.add(tag.trim());
            }
        }
        return tags;
    }

    /** 解析前端 FileReader 生成的 data URL，返回原始图片字节。 */
    private static byte[] readImage(Map<String, String> form) {
        String raw = form.get("image");
        if (raw == null || raw.isBlank()) {
            return null;
        }
        int comma = raw.indexOf(',');
        if (!raw.startsWith("data:") || comma < 0
                || !raw.substring("data:".length(), comma).endsWith(";base64")) {
            throw new ApiException(400, "图片数据格式不正确");
        }
        try {
            return Base64.getDecoder().decode(raw.substring(comma + 1));
        } catch (IllegalArgumentException e) {
            throw new ApiException(400, "图片数据格式不正确");
        }
    }
}
