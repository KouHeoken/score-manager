/*
W14-I-i
用 StudentRequest 替代 @RequestBody Map<String,Object>，把姓名/成绩校验从 Controller 的 if 搬到 DTO 注解。
*/
package edu.szu.score.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** 新增学生的请求体；DTO 与实体隔离，学号由路径/请求体共同确定。 */
public record StudentRequest(@NotNull(message = "学号不能为空") Integer id,
                             @NotBlank(message = "姓名不能为空") String name,
                             @NotNull(message = "语文成绩不能为空") @Min(0) @Max(100) Integer chinese,
                             @NotNull(message = "数学成绩不能为空") @Min(0) @Max(100) Integer math,
                             @NotNull(message = "英语成绩不能为空") @Min(0) @Max(100) Integer english) {
}
