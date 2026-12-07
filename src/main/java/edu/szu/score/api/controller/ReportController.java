/*
W11-I-i
现在要把成绩管理系统改造成RESTful API版。请你设计接口。以下需求是已实现的功能，加上Web化需要的登录与统计功能：
① 录入一条成绩记录（学号、姓名、课程名、成绩）；成绩必须在0~100之间，否则应提示错误。
② 按学号查询某个学生的成绩单：列出该生所有课程及成绩，并给出平均分。
③ 查询全部学生的成绩单列表：按平均分降序排列；平均分相同时按学号升序。
④ 输入课程名，输出该课程的课程成绩报告：成绩列表按成绩降序；给出平均分、最高分、最低分、及格率；给出等级分布（优秀≥90、良好80-89、中等70-79、及格60-69、不及格<60）；并组织成可读的报告文本。
⑤ 修改某个学生某门课程的成绩（0~100）；成功时返回明确的处理结果。
⑥ 删除学号1001的学生；成功时返回204。
⑦ 教师登录：教师凭账号和密码登录系统；系统**不提供**教师自助注册。提供“当前在线教师人数”查询接口：教师登录时人数加1、退出时减1。
⑧ 统计每个学生成绩被修改的累计次数，并提供查询接口。
⑨ 记录每次成绩修改的操作日志（修改人、时间、修改前后成绩），并提供按学号查询历史记录的接口。
要求：
检查已经实现的功能，设计并输出“方法 + 路径 + 成功状态码 + 职责边界”的接口清单，输出为md文件，**不要直接写代码**。
本轮提示词不记录（仅本轮）
*/
/*
W11-I-ii
根据`restful-api-design.md`中的设计，生成Controller（及必要的Service）。
把本轮和上一轮的提示词（编号为W11-I-i）一起记录到Controller的源文件中
*/
/*
W14-I-i
按审定清单把 ②③④ 的 JSON 响应统一包进 Result；text/plain 的报告文本仍按 Accept 原样返回。
 */
package edu.szu.score.api.controller;

import edu.szu.score.api.dto.ApiModels.CourseReport;
import edu.szu.score.api.dto.ApiModels.StudentReport;
import edu.szu.score.api.dto.Result;
import edu.szu.score.service.ReportService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * ②③④ 只读报告入口。
 *
 * <p>职责边界：所有 GET 均无副作用，不排序之外地改动数据、不生成课程报告文本
 * 之外的额外文件；查不到学号返回 404，空列表返回空数组。</p>
 */
@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reports;

    public ReportController(ReportService reports) {
        this.reports = reports;
    }

    /** ② GET /api/reports/students/{studentId} → 200 OK */
    @GetMapping("/students/{studentId}")
    public ResponseEntity<Result<StudentReport>> studentReport(@PathVariable("studentId") int studentId) {
        return ResponseEntity.ok(Result.ok("查询成功", reports.studentReport(studentId)));
    }

    /** ③ GET /api/reports/students → 200 OK，按平均分降序、同分按学号升序 */
    @GetMapping("/students")
    public ResponseEntity<Result<List<StudentReport>>> allStudentReports() {
        return ResponseEntity.ok(Result.ok("查询成功", reports.allStudentReports()));
    }

    /**
     * ④ GET /api/reports/courses/{courseName} → 200 OK
     * 默认返回 JSON；Accept: text/plain 时直接返回可读报告文本。
     */
    @GetMapping(value = "/courses/{courseName}",
            produces = { MediaType.APPLICATION_JSON_VALUE, MediaType.TEXT_PLAIN_VALUE })
    public ResponseEntity<Object> courseReport(@PathVariable("courseName") String courseName,
                                               @RequestHeader(value = "Accept", required = false,
                                                       defaultValue = MediaType.APPLICATION_JSON_VALUE) String accept) {
        CourseReport report = reports.courseReport(courseName);
        if (accept.contains(MediaType.TEXT_PLAIN_VALUE)) {
            return ResponseEntity.ok()
                    .contentType(new MediaType(MediaType.TEXT_PLAIN, StandardCharsets.UTF_8))
                    .body(report.reportText());
        }
        return ResponseEntity.ok(Result.ok("查询成功", report));
    }
}
