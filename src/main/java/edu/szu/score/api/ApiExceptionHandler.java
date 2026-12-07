/*
W14-I-i
按审定清单把错误响应统一为 Result：继承 ResponseEntityExceptionHandler，逐个覆盖 405/415/400 等框架异常，避免 @ExceptionHandler(Exception.class) 兜底把它们吞成 500；业务异常 warn、系统异常 error+堆栈，响应体不回显内部细节。
*/
package edu.szu.score.api;

import edu.szu.score.api.dto.FieldErrorDetail;
import edu.szu.score.api.dto.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;

import java.util.List;

/** 全局异常处理器：所有 /api/** 的错误都返回 Result，状态码保持框架原意。 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    // ==================== 业务异常：4xx 记 warn ====================

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Object> handleApiException(ApiException e) {
        log.warn("业务异常 status={} message={}", e.getStatus().value(), e.getMessage());
        return build(e.getStatus(), e.getMessage(), List.of());
    }

    /** 课程名非法、成绩越界等遗留校验逻辑抛出的异常统一归为 400 */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Object> handleIllegalArgument(IllegalArgumentException e) {
        log.warn("参数非法 message={}", e.getMessage());
        return build(HttpStatus.BAD_REQUEST, e.getMessage(), List.of());
    }

    // ==================== 系统异常：5xx 记 error + 堆栈 ====================

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Object> handleIllegalState(IllegalStateException e) {
        log.error("系统状态异常（文件读写 / 基础设施故障）", e);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "服务器内部错误", List.of());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpected(Exception e) {
        log.error("未预期异常", e);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "服务器内部错误", List.of());
    }

    // ==================== 框架异常：逐个覆盖，防止被兜底吞成 500 ====================

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                  HttpHeaders headers,
                                                                  HttpStatusCode status,
                                                                  WebRequest request) {
        List<FieldErrorDetail> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(this::toDetail)
                .toList();
        log.warn("请求体校验失败 errors={}", errors);
        return build(HttpStatus.BAD_REQUEST, "参数校验失败", errors);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
                                                                  HttpHeaders headers,
                                                                  HttpStatusCode status,
                                                                  WebRequest request) {
        log.warn("请求体 JSON 无法解析 message={}", ex.getMessage());
        return build(HttpStatus.BAD_REQUEST, "请求体 JSON 格式错误",
                List.of(FieldErrorDetail.of("request", "JSON 格式或字段类型错误")));
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex,
                                                        HttpHeaders headers,
                                                        HttpStatusCode status,
                                                        WebRequest request) {
        log.warn("路径/查询参数类型错误 type={} value={}", ex.getRequiredType(), ex.getValue());
        return build(HttpStatus.BAD_REQUEST, "请求参数类型错误",
                List.of(FieldErrorDetail.of("param", "参数类型错误")));
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(
            MissingServletRequestParameterException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        log.warn("缺少必填参数 name={}", ex.getParameterName());
        return build(HttpStatus.BAD_REQUEST, "缺少必填参数",
                List.of(FieldErrorDetail.of(ex.getParameterName(), "缺少必填参数")));
    }

    @Override
    protected ResponseEntity<Object> handleHttpRequestMethodNotSupported(
            HttpRequestMethodNotSupportedException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        log.warn("方法不支持 method={} uri={}", ex.getMethod(), request.getDescription(false));
        return build(HttpStatus.METHOD_NOT_ALLOWED, "请求方法不支持", List.of());
    }

    @Override
    protected ResponseEntity<Object> handleHttpMediaTypeNotSupported(
            HttpMediaTypeNotSupportedException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        log.warn("媒体类型不支持 contentType={}", ex.getContentType());
        return build(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "请求媒体类型不支持", List.of());
    }

    @Override
    protected ResponseEntity<Object> handleHttpMediaTypeNotAcceptable(
            HttpMediaTypeNotAcceptableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        log.warn("Accept 不可满足 uri={}", request.getDescription(false));
        return build(HttpStatus.NOT_ACCEPTABLE, "Accept 类型不可满足", List.of());
    }

    // ==================== 工具 ====================

    private FieldErrorDetail toDetail(FieldError error) {
        return FieldErrorDetail.of(error.getField(), error.getDefaultMessage());
    }

    private static ResponseEntity<Object> build(HttpStatus status, String message,
                                                List<FieldErrorDetail> errors) {
        return ResponseEntity.status(status).body(Result.fail(message, errors));
    }
}
