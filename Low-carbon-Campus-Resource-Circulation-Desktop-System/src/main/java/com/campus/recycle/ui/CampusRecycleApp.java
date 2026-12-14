package com.campus.recycle.ui;

import com.campus.recycle.exception.BusinessException;
import com.campus.recycle.util.DBManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;

/**
 * 桌面应用入口。
 *
 * <p>支持命令行参数，便于部署与演示：</p>
 * <pre>
 * --port &lt;端口&gt;   指定工作台端口（默认自动分配空闲端口）
 * --db &lt;文件&gt;     指定 SQLite 数据库文件（默认当前目录 campus_recycle.db）
 * --no-browser     启动后不自动打开浏览器
 * --help           打印帮助
 * </pre>
 */
public final class CampusRecycleApp {

    private static final Logger log = LoggerFactory.getLogger(CampusRecycleApp.class);

    private CampusRecycleApp() {
    }

    public static void main(String[] args) {
        CommandLineOptions options;
        try {
            options = CommandLineOptions.parse(args);
        } catch (IllegalArgumentException e) {
            System.err.println("参数错误: " + e.getMessage());
            System.err.println(CommandLineOptions.usage());
            return;
        }
        if (options.help()) {
            System.out.println(CommandLineOptions.usage());
            return;
        }
        if (options.database() != null) {
            DBManager.getInstance().configure("jdbc:sqlite:" + options.database());
        }
        try {
            AppServices services = AppServices.initialize();
            HtmlAppServer server = new HtmlAppServer(services, options.port());
            server.start();
            URI uri = URI.create("http://127.0.0.1:" + server.getPort() + "/");
            System.out.println("循环校园工作台已启动: " + uri);
            System.out.println("按 Ctrl+C 停止服务；数据库文件: "
                    + (options.database() == null ? "campus_recycle.db" : options.database()));
            if (!options.noBrowser()
                    && Desktop.isDesktopSupported()
                    && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(uri);
            }
        } catch (BusinessException | IllegalStateException | IOException e) {
            log.error("桌面应用启动失败", e);
            System.err.println("启动失败: " + e.getMessage());
            DBManager.getInstance().close();
        }
    }

    /** 命令行选项解析结果。 */
    record CommandLineOptions(int port, String database, boolean noBrowser, boolean help) {

        static CommandLineOptions parse(String[] args) {
            int port = 0;
            String database = null;
            boolean noBrowser = false;
            boolean help = false;
            for (int i = 0; i < args.length; i++) {
                String arg = args[i];
                switch (arg) {
                    case "--port" -> {
                        port = Integer.parseInt(requireValue(args, ++i, "--port"));
                        if (port < 0 || port > 65535) {
                            throw new IllegalArgumentException("端口必须在 0-65535 之间");
                        }
                    }
                    case "--db" -> database = requireValue(args, ++i, "--db");
                    case "--no-browser" -> noBrowser = true;
                    case "--help", "-h" -> help = true;
                    default -> throw new IllegalArgumentException("未知参数: " + arg);
                }
            }
            return new CommandLineOptions(port, database, noBrowser, help);
        }

        private static String requireValue(String[] args, int index, String name) {
            if (index >= args.length) {
                throw new IllegalArgumentException(name + " 缺少参数值");
            }
            return args[index];
        }

        static String usage() {
            return """
                    循环校园 · Resource Loop
                    用法: java -jar campus-recycle.jar [选项]
                      --port <端口>   指定工作台端口（默认自动分配）
                      --db <文件>     指定 SQLite 数据库文件（默认 campus_recycle.db）
                      --no-browser    启动后不自动打开浏览器
                      --help, -h      显示本帮助
                    """;
        }
    }
}
