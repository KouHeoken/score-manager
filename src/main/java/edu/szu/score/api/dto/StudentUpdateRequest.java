/*
W14-I-i
PUT /api/students/{id} 是部分更新，单独用可空字段 DTO，避免把 create 的 @NotBlank 误用于 update。
*/
package edu.szu.score.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;

/** 部分更新请求体：未提交的字段保持原值，提交的值仍然做范围校验。 */
public record StudentUpdateRequest(@Pattern(regexp = ".*\\S.*", message = "姓名不能为空白") String name,
                                   @Min(0) @Max(100) Integer chinese,
                                   @Min(0) @Max(100) Integer math,
                                   @Min(0) @Max(100) Integer english) {
}
