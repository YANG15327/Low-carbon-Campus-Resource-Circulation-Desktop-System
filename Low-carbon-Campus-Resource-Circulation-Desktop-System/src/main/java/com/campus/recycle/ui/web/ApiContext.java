package com.campus.recycle.ui.web;

import com.campus.recycle.model.User;
import com.campus.recycle.ui.AppServices;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * 一次 HTTP 请求的上下文：封装路径参数、查询串、表单、当前用户与响应输出，
 * 让控制器只关注业务参数，不再重复处理 HttpExchange 样板代码。
 */
public final class ApiContext {

    private static final int MAX_FORM_BYTES = 12 * 1024 * 1024;

    private final HttpExchange exchange;
    private final AppServices services;
    private final User currentUser;
    private final String sessionToken;
    private Map<String, String> pathParams = Map.of();
    private Map<String, String> query;
    private Map<String, String> form;

    public ApiContext(HttpExchange exchange, AppServices services, User currentUser,
                      String sessionToken) {
        this.exchange = exchange;
        this.services = services;
        this.currentUser = currentUser;
        this.sessionToken = sessionToken;
    }

    public AppServices services() {
        return services;
    }

    public String method() {
        return exchange.getRequestMethod();
    }

    public String path() {
        return exchange.getRequestURI().getPath();
    }

    public User currentUser() {
        return currentUser;
    }

    public String sessionToken() {
        return sessionToken;
    }

    /** 当前登录用户；未登录时抛出业务异常。 */
    public User requireUser() {
        if (currentUser == null) {
            throw new ApiException(400, "请先登录");
        }
        return currentUser;
    }

    /** 当前管理员；非管理员时抛出业务异常。 */
    public User requireAdmin() {
        User user = requireUser();
        if (!user.isAdmin()) {
            throw new ApiException(400, "仅管理员可访问后台");
        }
        return user;
    }

    public String pathParam(String name) {
        return pathParams.get(name);
    }

    public int pathInt(String name) {
        String value = pathParams.get(name);
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new ApiException(400, "路径参数不合法: " + name);
        }
    }

    public String query(String name) {
        return query().getOrDefault(name, "");
    }

    public String query(String name, String defaultValue) {
        String value = query().get(name);
        return value == null ? defaultValue : value;
    }

    public Map<String, String> query() {
        if (query == null) {
            query = parse(exchange.getRequestURI().getRawQuery());
        }
        return query;
    }

    public String form(String name) {
        return form().getOrDefault(name, "");
    }

    public String form(String name, String defaultValue) {
        String value = form().get(name);
        return value == null ? defaultValue : value;
    }

    public Map<String, String> form() {
        if (form == null) {
            form = parse(readBody());
        }
        return form;
    }

    private String readBody() {
        try (InputStream input = exchange.getRequestBody()) {
            byte[] bytes = input.readAllBytes();
            if (bytes.length > MAX_FORM_BYTES) {
                throw new ApiException(400, "上传内容过大");
            }
            return new String(bytes, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ApiException(400, "读取请求内容失败");
        }
    }

    private static Map<String, String> parse(String raw) {
        Map<String, String> values = new HashMap<>();
        if (raw == null || raw.isBlank()) {
            return values;
        }
        for (String pair : raw.split("&")) {
            int separator = pair.indexOf('=');
            String key = separator >= 0 ? pair.substring(0, separator) : pair;
            String value = separator >= 0 ? pair.substring(separator + 1) : "";
            values.put(URLDecoder.decode(key, StandardCharsets.UTF_8),
                    URLDecoder.decode(value, StandardCharsets.UTF_8));
        }
        return values;
    }

    void setPathParams(Map<String, String> params) {
        this.pathParams = params;
    }

    public boolean isResponseSent() {
        return exchange.getResponseCode() != -1;
    }

    public void json(int status, Object payload) throws IOException {
        text(status, "application/json; charset=UTF-8", Json.write(payload));
    }

    public void error(int status, String message) throws IOException {
        json(status, Json.obj().put("error", message == null ? "操作失败" : message));
    }

    public void csv(String filename, String content) throws IOException {
        setHeader("Content-Disposition", "attachment; filename=\"" + filename + "\"");
        text(200, "text/csv; charset=UTF-8", content);
    }

    public void text(int status, String contentType, String body) throws IOException {
        bytes(status, contentType, body.getBytes(StandardCharsets.UTF_8));
    }

    public void bytes(int status, String contentType, byte[] body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
        exchange.getResponseBody().close();
    }

    public void setHeader(String name, String value) {
        exchange.getResponseHeaders().set(name, value);
    }

    public void addHeader(String name, String value) {
        exchange.getResponseHeaders().add(name, value);
    }

    public void close() {
        exchange.close();
    }
}
