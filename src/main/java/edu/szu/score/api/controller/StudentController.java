/*
W12-I-i
@scene#54:"代码开发" @"D:/新建文件夹/课/大二/JAVA/第12周AI日志.docx" 文档中的任务一的场景提到的 StudentController，在这个项目里没有。使用 RESTful API 编写出这个“承担了全部学生管理功能”的 Controller
 */
/*
W14-I-i
按 W14 §5 审定清单：① 七个端点全部返回 ResponseEntity<Result<...>>；② 请求体改为 StudentRequest/StudentUpdateRequest/ScoreUpdateRequest + @Valid；③ 删掉本类的 3 个局部 @ExceptionHandler 和所有手写 if 校验，失败统一抛 ApiException 交给全局处理器；④ 响应数据用 StudentResponse，不再直接拼 Map。
 */
package edu.szu.score.api.controller;

import edu.szu.score.api.ApiException;
import edu.szu.score.api.dto.ApiModels.ScoreUpdateRequest;
import edu.szu.score.api.dto.Result;
import edu.szu.score.api.dto.StudentRequest;
import edu.szu.score.api.dto.StudentResponse;
import edu.szu.score.api.dto.StudentUpdateRequest;
import edu.szu.score.model.Student;
import edu.szu.score.service.StudentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Optional;

/**
 * 学生管理 RESTful API（W14 契约版）。
 *
 * <p>Controller 只做三件事：解析 HTTP 参数、调用 {@link StudentService}、返回统一 Result。
 * 查重、课程名归一化、文件读写在 Service / Repository；校验在 DTO；异常映射在全局 Handler。</p>
 */
@RestController
@RequestMapping("/api/students")
public class StudentController {

    private final StudentService service;

    /** 只依赖接口；容器注入 StudentServiceImpl，单测可注入桩或真实 Service */
    public StudentController(StudentService service) {
        if (service == null) {
            throw new IllegalArgumentException("StudentService 不能为 null");
        }
        this.service = service;
    }

    // ==================== 查：列表 / 按学号 ====================

    /** GET /api/students[?name=张] —— 列出全部学生，或按姓名模糊筛选 */
    @GetMapping
    public ResponseEntity<Result<List<StudentResponse>>> list(
            @RequestParam(name = "name", required = false) String name) {
        List<StudentResponse> items = service.listAll(name).stream()
                .map(StudentResponse::from)
                .toList();
        return ResponseEntity.ok(Result.ok("查询成功", items));
    }

    /** GET /api/students/{id} —— 按学号查询，不存在抛 404 */
    @GetMapping("/{id}")
    public ResponseEntity<Result<StudentResponse>> findById(@PathVariable("id") int id) {
        Optional<Student> found = service.findById(id);
        if (found.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "学号 " + id + " 的学生不存在");
        }
        return ResponseEntity.ok(Result.ok("查询成功", StudentResponse.from(found.get())));
    }

    // ==================== 增 ====================

    /** POST /api/students —— 新增学生；学号重复 409，字段非法 400 */
    @PostMapping
    public ResponseEntity<Result<StudentResponse>> add(@Valid @RequestBody StudentRequest request) {
        Student candidate = new Student(request.id(), request.name().trim(),
                request.chinese(), request.math(), request.english());
        if (!service.add(candidate)) {
            throw new ApiException(HttpStatus.CONFLICT, "学号 " + candidate.getId() + " 的学生已存在");
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Result.ok("已添加学生 " + candidate.getName(), StudentResponse.from(candidate)));
    }

    // ==================== 改：整体更新 / 单科成绩更新 ====================

    /** PUT /api/students/{id} —— 部分字段更新，未提交的字段保持原值 */
    @PutMapping("/{id}")
    public ResponseEntity<Result<StudentResponse>> update(
            @PathVariable("id") int id, @Valid @RequestBody StudentUpdateRequest request) {
        Optional<Student> result = service.update(id,
                request.name() == null ? null : request.name().trim(),
                request.chinese(), request.math(), request.english());
        if (result.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "学号 " + id + " 的学生不存在，无法修改");
        }
        return ResponseEntity.ok(Result.ok("已更新学号 " + id + " 的学生信息",
                StudentResponse.from(result.get())));
    }

    /** PUT /api/students/{id}/scores/{course} —— 修改单科成绩，请求体 {"score": 90} */
    @PutMapping("/{id}/scores/{course}")
    public ResponseEntity<Result<StudentResponse>> updateScore(
            @PathVariable("id") int id,
            @PathVariable("course") String course,
            @Valid @RequestBody ScoreUpdateRequest request) {
        Optional<Student> result = service.updateScore(id, course, request.score());
        if (result.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "学号 " + id + " 的学生不存在，无法修改成绩");
        }
        return ResponseEntity.ok(Result.ok("已更新学号 " + id + " 的成绩为 " + request.score(),
                StudentResponse.from(result.get())));
    }

    // ==================== 删 / 重新加载 ====================

    /** DELETE /api/students/{id} —— 按学号删除；不存在抛 404 */
    @DeleteMapping("/{id}")
    public ResponseEntity<Result<Integer>> delete(@PathVariable("id") int id) {
        Optional<Student> removed = service.deleteById(id);
        if (removed.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "学号 " + id + " 的学生不存在，无需删除");
        }
        return ResponseEntity.ok(Result.ok("已删除学号 " + id + " 的学生", service.listAll(null).size()));
    }

    /** POST /api/students/reload —— 兼容旧路径；Service 每次都读仓储，这里只回读一次数量 */
    @PostMapping("/reload")
    public ResponseEntity<Result<Integer>> reload() {
        return ResponseEntity.ok(Result.ok("已重新加载", service.listAll(null).size()));
    }
}
