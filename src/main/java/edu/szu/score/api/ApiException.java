package edu.szu.score.api;

import org.springframework.http.HttpStatus;

/**
 * API 层统一异常：携带期望的 HTTP 状态码，由 {@link ApiExceptionHandler} 转成错误响应体。
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        if (status == null) {
            throw new IllegalArgumentException("状态码不能为 null");
        }
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
