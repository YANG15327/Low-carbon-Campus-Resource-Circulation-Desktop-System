package com.campus.recycle.ui.web;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 基于模板路径的极简路由表。
 *
 * <p>替代 {@code HtmlAppServer} 中长达数百行的 if/else 分发链：每个控制器只声明
 * “方法 + 路径模板 + 处理器”，路径参数（如 {@code /api/items/{id}/favorite}）
 * 由路由统一抽取。新增接口只需注册一行，符合开闭原则。</p>
 */
public final class ApiRouter {

    @FunctionalInterface
    public interface Handler {
        void handle(ApiContext context) throws Exception;
    }

    private final List<Route> routes = new ArrayList<>();

    public void get(String template, Handler handler) {
        add("GET", template, handler);
    }

    public void post(String template, Handler handler) {
        add("POST", template, handler);
    }

    public void put(String template, Handler handler) {
        add("PUT", template, handler);
    }

    public void delete(String template, Handler handler) {
        add("DELETE", template, handler);
    }

    /** 分发请求；未命中任何路由时返回 false。 */
    public boolean dispatch(ApiContext context) throws Exception {
        Optional<Match> match = match(context.method(), context.path());
        if (match.isEmpty()) {
            return false;
        }
        context.setPathParams(match.get().params());
        match.get().handler().handle(context);
        return true;
    }

    /** 只做路由匹配，便于单元测试与将来复用。 */
    public Optional<Match> match(String method, String path) {
        for (Route route : routes) {
            if (!route.method().equals(method)) {
                continue;
            }
            Matcher matcher = route.pattern().matcher(path);
            if (!matcher.matches()) {
                continue;
            }
            Map<String, String> params = new HashMap<>();
            for (int i = 0; i < route.names().size(); i++) {
                params.put(route.names().get(i), matcher.group(i + 1));
            }
            return Optional.of(new Match(params, route.handler()));
        }
        return Optional.empty();
    }

    public record Match(Map<String, String> params, Handler handler) {
    }

    private void add(String method, String template, Handler handler) {
        routes.add(compile(method, template, handler));
    }

    private static Route compile(String method, String template, Handler handler) {
        StringBuilder regex = new StringBuilder("^");
        List<String> names = new ArrayList<>();
        Matcher matcher = Pattern.compile("\\{([a-zA-Z][a-zA-Z0-9]*)}").matcher(template);
        int last = 0;
        while (matcher.find()) {
            regex.append(Pattern.quote(template.substring(last, matcher.start())));
            regex.append("([^/]+)");
            names.add(matcher.group(1));
            last = matcher.end();
        }
        regex.append(Pattern.quote(template.substring(last))).append('$');
        return new Route(method, Pattern.compile(regex.toString()), List.copyOf(names), handler);
    }

    private record Route(String method, Pattern pattern, List<String> names, Handler handler) {
    }
}
