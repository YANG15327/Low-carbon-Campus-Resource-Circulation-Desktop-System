package com.campus.recycle.ui.web;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** JSON 构建器测试：转义、嵌套、空值与数字格式。 */
class JsonTest {

    @Test
    void serializesObjectArrayAndSpecialCharacters() {
        Json.Arr tags = Json.arr().add("二手").add("教材");
        Json.Obj object = Json.obj()
                .put("name", "他说\"你好\"\n第二行\t制表")
                .put("price", 12.5)
                .put("stock", 3)
                .put("free", true)
                .put("description", null)
                .put("tags", tags);

        String json = Json.write(object);

        assertEquals("{\"name\":\"他说\\\"你好\\\"\\n第二行\\t制表\",\"price\":12.5,"
                + "\"stock\":3,\"free\":true,\"description\":null,"
                + "\"tags\":[\"二手\",\"教材\"]}", json);
    }

    @Test
    void escapesControlCharactersAndBackslashes() {
        assertEquals("\"a\\\\b\\u0001c\"", Json.write("a\\b\u0001c"));
    }

    @Test
    void rendersNonFiniteNumbersAsNull() {
        assertEquals("{\"value\":null}", Json.write(Json.obj().put("value", Double.NaN)));
    }
}
