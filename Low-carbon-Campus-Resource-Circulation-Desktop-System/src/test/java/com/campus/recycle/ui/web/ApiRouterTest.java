package com.campus.recycle.ui.web;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 路由匹配测试：方法、模板参数与不匹配场景。 */
class ApiRouterTest {

    private final ApiRouter router = new ApiRouter();

    @Test
    void matchesTemplateAndExtractsPathParameters() {
        router.get("/api/items/{id}/favorite", context -> {
        });

        Optional<ApiRouter.Match> match = router.match("GET", "/api/items/42/favorite");

        assertTrue(match.isPresent());
        assertEquals("42", match.orElseThrow().params().get("id"));
    }

    @Test
    void matchesMultipleParametersAndExactPaths() {
        router.post("/api/admin/categories/{id}/delete", context -> {
        });
        router.get("/api/items/mine", context -> {
        });

        assertEquals("7", router.match("POST", "/api/admin/categories/7/delete")
                .orElseThrow().params().get("id"));
        assertTrue(router.match("GET", "/api/items/mine").isPresent());
    }

    @Test
    void rejectsWrongMethodAndExtraSegments() {
        router.get("/api/items/{id}/favorite", context -> {
        });

        assertFalse(router.match("DELETE", "/api/items/42/favorite").isPresent());
        assertFalse(router.match("GET", "/api/items/42/favorite/extra").isPresent());
        assertFalse(router.match("GET", "/api/items/42").isPresent());
    }
}
