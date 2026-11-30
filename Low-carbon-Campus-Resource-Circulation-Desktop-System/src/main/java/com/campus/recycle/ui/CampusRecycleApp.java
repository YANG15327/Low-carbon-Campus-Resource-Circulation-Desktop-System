package com.campus.recycle.ui;

import com.campus.recycle.exception.BusinessException;
import com.campus.recycle.util.DBManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.sun.net.httpserver.HttpServer;
import java.awt.Desktop;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;

/** Desktop application entry point. */
public final class CampusRecycleApp {

    private static final Logger log = LoggerFactory.getLogger(CampusRecycleApp.class);

    private CampusRecycleApp() {
    }

    public static void main(String[] args) {
        try {
            AppServices services = AppServices.initialize();
            HtmlAppServer server = new HtmlAppServer(services);
            server.start();
            URI uri = URI.create("http://127.0.0.1:" + server.getPort() + "/");
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(uri);
            } else {
                log.info("请在浏览器中打开 {}", uri);
            }
        } catch (BusinessException | IllegalStateException | IOException e) {
            log.error("桌面应用启动失败", e);
            DBManager.getInstance().close();
        }
    }
}
