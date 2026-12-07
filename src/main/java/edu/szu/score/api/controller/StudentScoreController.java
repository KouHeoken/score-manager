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
按审定清单给 ①⑤ 两个有请求体的接口加 @Valid，并把 ①⑤ 的响应包进 Result；⑥ 保持 204 无体。
 */
package edu.szu.score.api.controller;

import edu.szu.score.api.AuthInterceptor;
import edu.szu.score.api.dto.ApiModels.ModifyResult;
import edu.szu.score.api.dto.ApiModels.ScoreCreateRequest;
import edu.szu.score.api.dto.ApiModels.ScoreUpdateRequest;
import edu.szu.score.api.dto.Result;
import edu.szu.score.service.StudentCommandService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * ①⑤⑥ 学生成绩写操作入口。
 *
 * <p>职责边界：录入不计修改次数、不写日志；PATCH 是唯一触发 ⑧⑨ 副作用的接口；
 * DELETE 只删学号 1001 的学生主记录，审计数据保留，成功返回 204 无响应体。</p>
 */
@RestController
@RequestMapping("/api/students")
public class StudentScoreController {

    private final StudentCommandService commands;

    public StudentScoreController(StudentCommandService commands) {
        this.commands = commands;
    }

    /** ① POST /api/students/{studentId}/scores → 201 Created */
    @PostMapping("/{studentId}/scores")
    public ResponseEntity<Result<Void>> createScore(@PathVariable("studentId") int studentId,
                                                    @Valid @RequestBody ScoreCreateRequest request) {
        commands.createScore(studentId, request.studentName(), request.courseName(), request.score());
        return ResponseEntity.status(HttpStatus.CREATED).body(Result.ok("已录入成绩", null));
    }

    /** ⑤ PATCH /api/students/{studentId}/scores/{courseName} → 200 OK */
    @PatchMapping("/{studentId}/scores/{courseName}")
    public ResponseEntity<Result<ModifyResult>> updateScore(
            @PathVariable("studentId") int studentId,
            @PathVariable("courseName") String courseName,
            @Valid @RequestBody ScoreUpdateRequest request,
            @RequestAttribute(AuthInterceptor.ACCOUNT_ATTRIBUTE) String operator) {
        return ResponseEntity.ok(Result.ok("成绩已修改",
                commands.updateScore(studentId, courseName, request.score(), operator)));
    }

    /** ⑥ DELETE /api/students/1001 → 204 No Content */
    @DeleteMapping("/1001")
    public ResponseEntity<Void> deleteStudent() {
        commands.deleteStudent(StudentCommandService.DELETABLE_STUDENT_ID);
        return ResponseEntity.noContent().build();
    }
}
