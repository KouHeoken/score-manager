/*
W14-I-i
为已有请求 DTO 补 @NotBlank/@Min/@Max/@NotNull 约束，配合 Controller 的 @Valid；响应 DTO 保持不可变。
*/
package edu.szu.score.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * RESTful API 的请求 / 响应模型集中定义（Java record，不可变）。
 *
 * <p>仅承载数据传输，不含业务行为；业务编排在 service 层完成。</p>
 */
public final class ApiModels {

    private ApiModels() {
    }

    // ---------- 请求模型 ----------

    /** POST /api/students/{studentId}/scores：录入一条成绩记录 */
    public record ScoreCreateRequest(@NotBlank(message = "姓名不能为空") String studentName,
                                     @NotBlank(message = "课程名不能为空") String courseName,
                                     @Min(value = 0, message = "成绩不能小于 0")
                                     @Max(value = 100, message = "成绩不能大于 100") int score) {
    }

    /** PATCH /api/students/{studentId}/scores/{courseName}：修改单科成绩 */
    public record ScoreUpdateRequest(@Min(value = 0, message = "成绩不能小于 0")
                                     @Max(value = 100, message = "成绩不能大于 100") int score) {
    }

    /** POST /api/auth/login：教师登录（无注册接口） */
    public record LoginRequest(@NotBlank(message = "账号不能为空") String account,
                               @NotBlank(message = "密码不能为空") String password) {
    }

    // ---------- 响应模型 ----------

    /** 登录成功，返回 Bearer 令牌 */
    public record LoginResponse(String token) {
    }

    /** ② 单个学生的成绩单 */
    public record StudentReport(int studentId, String studentName,
                                int chinese, int math, int english, double average) {
    }

    /** ③ / ④ 成绩条目 */
    public record CourseScoreEntry(String studentName, int studentId, int score) {
    }

    /** ④ 五档等级分布 */
    public record GradeDistribution(int excellent, int good, int average, int pass, int fail) {
    }

    /** ④ 课程成绩报告（结构化字段 + 可读文本） */
    public record CourseReport(String courseName,
                               List<CourseScoreEntry> scores,
                               double average, double max, double min, double passRate,
                               GradeDistribution gradeDistribution,
                               String reportText) {
    }

    /** ⑤ 修改后的明确处理结果 */
    public record ModifyResult(int studentId, String courseName,
                               int beforeScore, int afterScore, int modificationCount) {
    }

    /** ⑧ 修改次数 */
    public record ModificationCount(int studentId, int count) {
    }

    /** ⑨ 修改操作日志 */
    public record ChangeLog(int studentId, String operator, String timestamp,
                            String courseName, int beforeScore, int afterScore) {
    }

    /** ⑦ 在线教师人数 */
    public record OnlineCount(int count) {
    }

    /** 统一错误响应体 */
    public record ErrorResponse(int status, String message) {
    }
}
