/*
W12-I-i
@scene#54:"代码开发" @"D:/新建文件夹/课/大二/JAVA/第12周AI日志.docx" 文档中的任务一的场景提到的 StudentController，在这个项目里没有。使用 RESTful API 编写出这个“承担了全部学生管理功能”的 Controller
 */

package edu.szu.score.api.controller;

import edu.szu.score.model.Student;
import edu.szu.score.service.StudentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 学生管理 RESTful API（W12 分层后的表现层）。
 *
 * <p>只做三件事：解析 HTTP 参数、调用 {@link StudentService}、把结果拼成 JSON 与状态码。
 * 查重、课程名归一化、文件读写均已下沉到 Service / Repository。</p>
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
    public ResponseEntity<Map<String, Object>> list(
            @RequestParam(name = "name", required = false) String name) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (Student student : service.listAll(name)) {
            items.add(toMap(student));
        }
        Map<String, Object> body = envelope(true, "查询成功");
        body.put("count", items.size());
        body.put("students", items);
        return ResponseEntity.ok(body);
    }

    /** GET /api/students/{id} —— 按学号查询，不存在返回 404 */
    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> findById(@PathVariable("id") int id) {
        Optional<Student> found = service.findById(id);
        if (found.isEmpty()) {
            return notFound("学号 " + id + " 的学生不存在");
        }
        Map<String, Object> body = envelope(true, "查询成功");
        body.put("student", toMap(found.get()));
        return ResponseEntity.ok(body);
    }

    // ==================== 增 ====================

    /** POST /api/students —— 新增学生；学号重复返回 409，成绩越界返回 400 */
    @PostMapping
    public ResponseEntity<Map<String, Object>> add(@RequestBody Map<String, Object> request) {
        final Student candidate;
        try {
            candidate = toStudent(request);
        } catch (IllegalArgumentException e) {
            return badRequest(e.getMessage());
        }
        if (!service.add(candidate)) {
            return conflict("学号 " + candidate.getId() + " 的学生已存在");
        }
        Map<String, Object> body = envelope(true, "已添加学生 " + candidate.getName());
        body.put("student", toMap(candidate));
        body.put("count", service.listAll(null).size());
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    // ==================== 改：整体更新 / 单科成绩更新 ====================

    /** PUT /api/students/{id} —— 部分字段更新，未提交的字段保持原值 */
    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> update(
            @PathVariable("id") int id, @RequestBody Map<String, Object> request) {
        Map<String, Object> req = request == null ? Map.of() : request;
        final String name;
        try {
            name = optionalName(req);
        } catch (IllegalArgumentException e) {
            return badRequest(e.getMessage());
        }
        final Optional<Student> result;
        try {
            result = service.update(id, name,
                    optionalInt(req, "chinese"),
                    optionalInt(req, "math"),
                    optionalInt(req, "english"));
        } catch (IllegalArgumentException e) {
            return badRequest(e.getMessage());
        }
        if (result.isEmpty()) {
            return notFound("学号 " + id + " 的学生不存在，无法修改");
        }
        Map<String, Object> body = envelope(true, "已更新学号 " + id + " 的学生信息");
        body.put("student", toMap(result.get()));
        return ResponseEntity.ok(body);
    }

    /** PUT /api/students/{id}/scores/{course} —— 修改单科成绩，请求体 {"score": 90} */
    @PutMapping("/{id}/scores/{course}")
    public ResponseEntity<Map<String, Object>> updateScore(
            @PathVariable("id") int id,
            @PathVariable("course") String course,
            @RequestBody Map<String, Object> request) {
        final int score;
        try {
            score = requiredInt(request, "score");
        } catch (IllegalArgumentException e) {
            return badRequest(e.getMessage());
        }
        final Optional<Student> result;
        try {
            result = service.updateScore(id, course, score);
        } catch (IllegalArgumentException e) {
            return badRequest(e.getMessage());
        }
        if (result.isEmpty()) {
            return notFound("学号 " + id + " 的学生不存在，无法修改成绩");
        }
        Map<String, Object> body = envelope(true, "已更新学号 " + id + " 的成绩为 " + score);
        body.put("student", toMap(result.get()));
        return ResponseEntity.ok(body);
    }

    // ==================== 删 / 重新加载 ====================

    /** DELETE /api/students/{id} —— 按学号删除；不存在返回 404 */
    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable("id") int id) {
        Optional<Student> removed = service.deleteById(id);
        if (removed.isEmpty()) {
            return notFound("学号 " + id + " 的学生不存在，无需删除");
        }
        Map<String, Object> body = envelope(true, "已删除学号 " + id + " 的学生");
        body.put("count", service.listAll(null).size());
        return ResponseEntity.ok(body);
    }

    /** POST /api/students/reload —— 兼容旧路径；Service 每次都读仓储，这里只回读一次数量 */
    @PostMapping("/reload")
    public ResponseEntity<Map<String, Object>> reload() {
        Map<String, Object> body = envelope(true, "已重新加载");
        body.put("count", service.listAll(null).size());
        return ResponseEntity.ok(body);
    }

    // ==================== 失败语义：统一拼成 JSON ====================

    private static ResponseEntity<Map<String, Object>> badRequest(String message) {
        return ResponseEntity.badRequest().body(envelope(false, message));
    }

    private static ResponseEntity<Map<String, Object>> notFound(String message) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(envelope(false, message));
    }

    private static ResponseEntity<Map<String, Object>> conflict(String message) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(envelope(false, message));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> onIllegalArgument(IllegalArgumentException e) {
        return badRequest(e.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> onIllegalState(IllegalStateException e) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(envelope(false, e.getMessage()));
    }

    @ExceptionHandler(UnsupportedOperationException.class)
    public ResponseEntity<Map<String, Object>> onUnsupportedOperation(UnsupportedOperationException e) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(envelope(false, e.getMessage()));
    }

    // ==================== 仅保留请求解析与响应拼装 ====================

    private static Student toStudent(Map<String, Object> request) {
        int id = requiredInt(request, "id");
        String name = requiredName(request);
        return new Student(id, name,
                requiredInt(request, "chinese"),
                requiredInt(request, "math"),
                requiredInt(request, "english"));
    }

    private static String requiredName(Map<String, Object> request) {
        Object value = request == null ? null : request.get("name");
        if (!(value instanceof String text) || text.isBlank()) {
            throw new IllegalArgumentException("缺少字段：name");
        }
        return text.trim();
    }

    private static String optionalName(Map<String, Object> request) {
        if (!request.containsKey("name")) {
            return null;
        }
        Object value = request.get("name");
        if (!(value instanceof String text) || text.isBlank()) {
            throw new IllegalArgumentException("姓名不能为空");
        }
        return text.trim();
    }

    private static int requiredInt(Map<String, Object> request, String field) {
        Object value = request == null ? null : request.get(field);
        if (value == null) {
            throw new IllegalArgumentException("缺少字段：" + field);
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text && text.matches("-?\\d+")) {
            return Integer.parseInt(text);
        }
        throw new IllegalArgumentException("字段 " + field + " 必须是整数");
    }

    private static Integer optionalInt(Map<String, Object> request, String field) {
        return request.containsKey(field) ? requiredInt(request, field) : null;
    }

    private static Map<String, Object> envelope(boolean success, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", success);
        body.put("message", message);
        return body;
    }

    private static Map<String, Object> toMap(Student student) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", student.getId());
        item.put("name", student.getName());
        item.put("chinese", student.getChinese());
        item.put("math", student.getMath());
        item.put("english", student.getEnglish());
        item.put("total", student.getTotal());
        item.put("average", student.getAverage());
        return item;
    }
}
