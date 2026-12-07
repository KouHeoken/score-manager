/*
W14-I-i
按审定方案补充字段级错误明细，供 @Valid / BindingResult 与 JSON 解析失败时填充 errors 数组。
*/
package edu.szu.score.api.dto;

/** 字段级错误明细：P18 要求 errors 里至少能看见 field 与 message。 */
public record FieldErrorDetail(String field, String message) {

    public static FieldErrorDetail of(String field, String message) {
        return new FieldErrorDetail(field, message);
    }
}
