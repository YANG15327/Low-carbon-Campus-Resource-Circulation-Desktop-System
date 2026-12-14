package com.campus.recycle.ui.web;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

/**
 * 静态资源处理器：把 {@code /} 映射到首页，把 {@code /ui/**} 映射到 classpath
 * 下的同名资源，并按扩展名设置 Content-Type。
 */
public final class StaticFiles {

    private static final Map<String, String> CONTENT_TYPES = Map.ofEntries(
            Map.entry("html", "text/html; charset=UTF-8"),
            Map.entry("css", "text/css; charset=UTF-8"),
            Map.entry("js", "text/javascript; charset=UTF-8"),
            Map.entry("mjs", "text/javascript; charset=UTF-8"),
            Map.entry("json", "application/json; charset=UTF-8"),
            Map.entry("svg", "image/svg+xml"),
            Map.entry("png", "image/png"),
            Map.entry("jpg", "image/jpeg"),
            Map.entry("jpeg", "image/jpeg"),
            Map.entry("webp", "image/webp"),
            Map.entry("gif", "image/gif"),
            Map.entry("ico", "image/x-icon"));

    private StaticFiles() {
    }

    /** 处理静态资源请求；不是静态资源路径时返回 false。 */
    public static boolean handle(ApiContext context) throws IOException {
        String path = context.path();
        if (!path.equals("/") && !path.startsWith("/ui/")) {
            return false;
        }
        String resource = path.equals("/") ? "/ui/index.html" : path;
        if (resource.contains("..")) {
            context.error(404, "页面不存在");
            return true;
        }
        try (InputStream input = StaticFiles.class.getResourceAsStream(resource)) {
            if (input == null) {
                context.error(404, "页面不存在");
                return true;
            }
            byte[] body = input.readAllBytes();
            context.setHeader("Cache-Control", "no-cache");
            context.bytes(200, contentType(resource), body);
            return true;
        } catch (FileNotFoundException e) {
            context.error(404, "页面不存在");
            return true;
        }
    }

    private static String contentType(String resource) {
        int dot = resource.lastIndexOf('.');
        String extension = dot < 0 ? "" : resource.substring(dot + 1).toLowerCase();
        return CONTENT_TYPES.getOrDefault(extension, "application/octet-stream");
    }
}
