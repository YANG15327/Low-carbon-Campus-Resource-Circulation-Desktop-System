package com.campus.recycle.ui.web;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 会话存储测试：签发、解析、失效与 Cookie 属性。 */
class SessionStoreTest {

    private final SessionStore sessions = new SessionStore();

    @Test
    void createsResolvesAndInvalidatesSession() {
        String token = sessions.create(7);

        assertEquals(7, sessions.userId(token));
        assertNull(sessions.userId("unknown-token"));
        assertNull(sessions.userId(null));

        sessions.invalidate(token);
        assertNull(sessions.userId(token));
    }

    @Test
    void cookieHeadersCarrySecurityAttributes() {
        String cookie = SessionStore.sessionCookie("abc");

        assertTrue(cookie.contains("CAMPUS_SID=abc"));
        assertTrue(cookie.contains("Path=/"));
        assertTrue(cookie.contains("HttpOnly"));
        assertTrue(cookie.contains("SameSite=Lax"));
        assertTrue(cookie.contains("Max-Age="));

        String cleared = SessionStore.clearCookie();
        assertTrue(cleared.contains("Max-Age=0"));
    }
}
