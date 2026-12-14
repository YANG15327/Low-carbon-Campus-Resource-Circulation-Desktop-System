package com.campus.recycle.ui.web;

/** 带 HTTP 状态码的接口异常，由服务器统一转换为 JSON 错误响应。 */
public class ApiException extends RuntimeException {

    private final int status;

    public ApiException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }
}
