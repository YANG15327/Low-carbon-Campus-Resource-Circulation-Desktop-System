package com.campus.recycle.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 命令行参数解析测试（部署与自动化脚本依赖）。 */
class CampusRecycleAppTest {

    @Test
    void parsesPortDatabaseAndNoBrowser() {
        CampusRecycleApp.CommandLineOptions options = CampusRecycleApp.CommandLineOptions.parse(
                new String[]{"--port", "18080", "--db", "data/demo.db", "--no-browser"});

        assertEquals(18080, options.port());
        assertEquals("data/demo.db", options.database());
        assertTrue(options.noBrowser());
    }

    @Test
    void defaultsToRandomPortAndCurrentDatabase() {
        CampusRecycleApp.CommandLineOptions options = CampusRecycleApp.CommandLineOptions.parse(
                new String[]{});

        assertEquals(0, options.port());
        assertEquals(null, options.database());
        assertTrue(!options.noBrowser());
    }

    @Test
    void rejectsUnknownOptionAndMissingValue() {
        assertThrows(IllegalArgumentException.class,
                () -> CampusRecycleApp.CommandLineOptions.parse(new String[]{"--unknown"}));
        assertThrows(IllegalArgumentException.class,
                () -> CampusRecycleApp.CommandLineOptions.parse(new String[]{"--port"}));
        assertThrows(IllegalArgumentException.class,
                () -> CampusRecycleApp.CommandLineOptions.parse(
                        new String[]{"--port", "70000"}));
    }
}
