package com.campus.recycle.ui;

import com.campus.recycle.exception.BusinessException;
import com.campus.recycle.model.User;
import com.campus.recycle.ui.web.ApiContext;
import com.campus.recycle.ui.web.ApiException;
import com.campus.recycle.ui.web.ApiRouter;
import com.campus.recycle.ui.web.SessionStore;
import com.campus.recycle.ui.web.StaticFiles;
import com.campus.recycle.ui.web.controllers.AdminController;
import com.campus.recycle.ui.web.controllers.AuthController;
import com.campus.recycle.ui.web.controllers.CategoryController;
import com.campus.recycle.ui.web.controllers.FavoriteController;
import com.campus.recycle.ui.web.controllers.FlowController;
import com.campus.recycle.ui.web.controllers.ItemController;
import com.campus.recycle.ui.web.controllers.ProfileController;
import com.campus.recycle.ui.web.controllers.StatisticsController;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 本地工作台 HTTP 服务器。
 *
 * <p>迭代 4 重构后只保留服务器生命周期与请求分发：静态资源交给
 * {@link StaticFiles}，接口由 {@link ApiRouter} 按“方法 + 路径模板”分发到各控制器，
 * 登录态由 {@link SessionStore} 的 Cookie 会话维护。</p>
 */
final class HtmlAppServer {

    private static final Logger log = LoggerFactory.getLogger(HtmlAppServer.class);

    private final AppServices services;
    private final SessionStore sessions = new SessionStore();
    private final ApiRouter router = new ApiRouter();
    private final HttpServer server;
    private final ExecutorService executor;

    HtmlAppServer(AppServices services) throws IOException {
        this(services, 0);
    }

    HtmlAppServer(AppServices services, int port) throws IOException {
        this.services = services;
        this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        // 单线程执行：SQLite 使用单连接，顺序处理请求可避免事务交叉
        this.executor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "campus-recycle-http");
            thread.setDaemon(true);
            return thread;
        });
        server.setExecutor(executor);
        server.createContext("/", this::handle);
        registerControllers();
    }

    private void registerControllers() {
        new AuthController(router, services, sessions);
        new ItemController(router, services);
        new CategoryController(router, services);
        new FavoriteController(router, services);
        new FlowController(router, services);
        new ProfileController(router, services);
        new StatisticsController(router, services);
        new AdminController(router, services);
    }

    int getPort() {
        return server.getAddress().getPort();
    }

    void start() {
        server.start();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> server.stop(0)));
        log.info("本地工作台已启动: http://127.0.0.1:{}/", getPort());
    }

    void stop() {
        server.stop(0);
        executor.shutdownNow();
    }

    private void handle(HttpExchange exchange) {
        String token = SessionStore.tokenFrom(exchange);
        User user = null;
        if (token != null) {
            Integer userId = sessions.userId(token);
            if (userId != null) {
                user = services.getUserService().findById(userId).orElse(null);
            }
        }
        ApiContext context = new ApiContext(exchange, services, user, token);
        try {
            if (StaticFiles.handle(context)) {
                return;
            }
            if (!router.dispatch(context)) {
                context.error(404, "接口不存在");
            }
        } catch (ApiException e) {
            fail(context, e.getStatus(), e.getMessage());
        } catch (BusinessException | IllegalArgumentException e) {
            fail(context, 400, e.getMessage());
        } catch (Exception e) {
            log.error("接口处理失败: {} {}", exchange.getRequestMethod(),
                    exchange.getRequestURI(), e);
            fail(context, 500, "服务器内部错误");
        } finally {
            context.close();
        }
    }

    private void fail(ApiContext context, int status, String message) {
        if (context.isResponseSent()) {
            return;
        }
        try {
            context.error(status, message);
        } catch (IOException e) {
            log.warn("写出错误响应失败", e);
        }
    }
}
