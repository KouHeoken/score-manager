package edu.szu.score.api.dto;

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
    public record ScoreCreateRequest(String studentName, String courseName, int score) {
    }

    /** PATCH /api/students/{studentId}/scores/{courseName}：修改单科成绩 */
    public record ScoreUpdateRequest(int score) {
    }

    /** POST /api/auth/login：教师登录（无注册接口） */
    public record LoginRequest(String account, String password) {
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
