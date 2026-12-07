/*
W14-I-i
@scene#55:"代码审查与改进" 审查 W13 已有的 RESTful API：响应结构不统一、异常直接落到 Spring 默认错误页、参数校验散落在 Controller。
按 W14 审定方案补齐统一响应 Result{success,message,data,errors}、DTO 隔离、@Valid 参数校验、全局异常处理与 warn/error 日志。
*/
package edu.szu.score.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * W14 统一响应信封：所有 /api/** 接口（204 无体接口除外）一律返回该结构。
 *
 * <p>{@code @JsonInclude} 只标在 errors 字段上：成功响应的空 errors 被省略，
 * 但 data 为 null 时仍然保留， schema 不会因字段被整体裁剪而漂移。</p>
 */
public record Result<T>(boolean success,
                        String message,
                        T data,
                        @JsonInclude(JsonInclude.Include.NON_EMPTY) List<FieldErrorDetail> errors) {

    public static <T> Result<T> ok(T data) {
        return new Result<>(true, "操作成功", data, List.of());
    }

    public static <T> Result<T> ok(String message, T data) {
        return new Result<>(true, message, data, List.of());
    }

    public static <T> Result<T> fail(String message) {
        return new Result<>(false, message, null, List.of());
    }

    public static <T> Result<T> fail(String message, List<FieldErrorDetail> errors) {
        return new Result<>(false, message, null, errors == null ? List.of() : errors);
    }
}
