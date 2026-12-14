package com.campus.recycle.ui.web;

import com.sun.net.httpserver.HttpExchange;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 轻量会话管理（Cookie + 内存会话表）。
 *
 * <p>迭代 3 的服务器把当前登录用户保存在单个 {@code volatile} 字段中，同一浏览器
 * 多标签页或换用户登录会互相覆盖。本类改为标准会话 Cookie：登录签发随机令牌，
 * 每次请求根据 Cookie 解析用户，退出登录立即失效，并设置 8 小时滑动过期。</p>
 */
public final class SessionStore {

    /** 会话 Cookie 名称。 */
    public static final String COOKIE_NAME = "CAMPUS_SID";

    private static final Duration TTL = Duration.ofHours(8);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    /** 创建会话并返回令牌。 */
    public String create(int userId) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sessions.put(token, new Session(userId, Instant.now().plus(TTL)));
        return token;
    }

    /** 根据令牌解析用户 ID；令牌不存在或过期时返回 null。 */
    public Integer userId(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        Session session = sessions.get(token);
        if (session == null) {
            return null;
        }
        if (Instant.now().isAfter(session.expiresAt())) {
            sessions.remove(token);
            return null;
        }
        // 滑动过期：每次访问续期，长时间停留不会被突然踢出
        sessions.put(token, new Session(session.userId(), Instant.now().plus(TTL)));
        return session.userId();
    }

    /** 使令牌失效。 */
    public void invalidate(String token) {
        if (token != null) {
            sessions.remove(token);
        }
    }

    /** 构造登录成功时下发的 Cookie。 */
    public static String sessionCookie(String token) {
        return COOKIE_NAME + "=" + token + "; Path=/; HttpOnly; SameSite=Lax; Max-Age="
                + TTL.toSeconds();
    }

    /** 构造退出登录时清除 Cookie 的响应头。 */
    public static String clearCookie() {
        return COOKIE_NAME + "=; Path=/; HttpOnly; SameSite=Lax; Max-Age=0";
    }

    /** 从请求头解析会话令牌。 */
    public static String tokenFrom(HttpExchange exchange) {
        String header = exchange.getRequestHeaders().getFirst("Cookie");
        if (header == null || header.isBlank()) {
            return null;
        }
        for (String part : header.split(";")) {
            String candidate = part.trim();
            if (candidate.startsWith(COOKIE_NAME + "=")) {
                String value = candidate.substring(COOKIE_NAME.length() + 1).trim();
                // 部分客户端会按 RFC 2109 给值加双引号
                if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
                    value = value.substring(1, value.length() - 1);
                }
                return value.isEmpty() ? null : value;
            }
        }
        return null;
    }

    private record Session(int userId, Instant expiresAt) {
    }
}
