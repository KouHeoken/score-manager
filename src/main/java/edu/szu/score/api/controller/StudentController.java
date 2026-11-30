/*
W12-I-i
@scene#54:"代码开发" @"D:/新建文件夹/课/大二/JAVA/第12周AI日志.docx" 文档中的任务一的场景提到的 StudentController，在这个项目里没有。使用 RESTful API 编写出这个“承担了全部学生管理功能”的 Controller
 */

package edu.szu.score.api.controller;

import edu.szu.score.model.Student;
import org.springframework.beans.factory.annotation.Value;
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

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 学生管理 RESTful API（W11 式“胖 Controller”）。
 *
 * <p>刻意把四件事放在同一个类里，作为 W12 分层重构的“拆之前”样本：</p>
 * <ol>
 *     <li>收请求：Spring MVC 的路径变量、查询参数、请求体解析；</li>
 *     <li>查重 / 查找：遍历学生列表比对学号；</li>
 *     <li>读写文件：直接解析、写出 students.csv（制表符分隔、无表头、UTF-8）；</li>
 *     <li>拼响应：手工组装 LinkedHashMap，决定 200/201/400/404/409 的语义。</li>
 * </ol>
 *
 * <p>数据文件可通过 {@code students.file} 配置（默认 {@code students.csv}）。
 * 所有写操作都是“读全表 → 修改 → 整表写回”，并用 synchronized 避免单实例内的交错写。</p>
 */
@RestController
@RequestMapping("/api/students")
public class StudentController {

    private final Path dataFile;

    /** filePath 由 Spring 按配置注入；单测里可直接 new StudentController(tempPath)。 */
    public StudentController(@Value("${students.file:students.csv}") String filePath) {
        if (filePath == null || filePath.isBlank()) {
            throw new IllegalArgumentException("学生数据文件路径不能为空");
        }
        this.dataFile = Path.of(filePath);
    }

    // ==================== 查：列表 / 按学号 / 按姓名模糊 ====================

    /** GET /api/students[?name=张] —— 列出全部学生，或按姓名模糊筛选 */
    @GetMapping
    public ResponseEntity<Map<String, Object>> list(
            @RequestParam(name = "name", required = false) String name) {
        List<Student> students = readAllFromFile();
        List<Map<String, Object>> items = new ArrayList<>();
        for (Student student : students) {
            if (name == null || name.isBlank() || student.getName().contains(name.trim())) {
                items.add(toMap(student));
            }
        }
        Map<String, Object> body = envelope(true, "查询成功");
        body.put("count", items.size());
        body.put("students", items);
        return ResponseEntity.ok(body);
    }

    /** GET /api/students/{id} —— 按学号查询，不存在返回 404 */
    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> findById(@PathVariable("id") int id) {
        Student student = findIn(readAllFromFile(), id);
        if (student == null) {
            return notFound("学号 " + id + " 的学生不存在");
        }
        Map<String, Object> body = envelope(true, "查询成功");
        body.put("student", toMap(student));
        return ResponseEntity.ok(body);
    }

    // ==================== 增：查重后整表写回 ====================

    /** POST /api/students —— 新增学生；学号重复返回 409，成绩越界返回 400 */
    @PostMapping
    public synchronized ResponseEntity<Map<String, Object>> add(
            @RequestBody Map<String, Object> request) {
        final Student candidate;
        try {
            candidate = toStudent(request);
        } catch (IllegalArgumentException e) {
            return badRequest(e.getMessage());
        }

        List<Student> students = readAllFromFile();
        for (Student existing : students) {
            if (existing.getId() == candidate.getId()) {
                return conflict("学号 " + candidate.getId() + " 的学生已存在");
            }
        }
        students.add(candidate);
        writeAllToFile(students);

        Map<String, Object> body = envelope(true, "已添加学生 " + candidate.getName());
        body.put("student", toMap(candidate));
        body.put("count", students.size());
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    // ==================== 改：整体更新 / 单科成绩更新 ====================

    /**
     * PUT /api/students/{id} —— 更新姓名和/或三科成绩。
     * 未提交的字段保持原值；构造新 Student 时一次性校验，避免半更新。
     */
    @PutMapping("/{id}")
    public synchronized ResponseEntity<Map<String, Object>> update(
            @PathVariable("id") int id, @RequestBody Map<String, Object> request) {
        List<Student> students = readAllFromFile();
        int index = indexOf(students, id);
        if (index < 0) {
            return notFound("学号 " + id + " 的学生不存在，无法修改");
        }

        Map<String, Object> req = request == null ? Map.of() : request;
        final Student updated;
        try {
            Student old = students.get(index);
            Object nameValue = req.get("name");
            String name = old.getName();
            if (nameValue != null) {
                if (!(nameValue instanceof String text) || text.isBlank()) {
                    throw new IllegalArgumentException("姓名不能为空");
                }
                name = text.trim();
            }
            updated = new Student(
                    id,
                    name,
                    orInt(req, "chinese", old.getChinese()),
                    orInt(req, "math", old.getMath()),
                    orInt(req, "english", old.getEnglish()));
        } catch (IllegalArgumentException e) {
            return badRequest(e.getMessage());
        }

        students.set(index, updated);
        writeAllToFile(students);
        Map<String, Object> body = envelope(true, "已更新学号 " + id + " 的学生信息");
        body.put("student", toMap(updated));
        return ResponseEntity.ok(body);
    }

    /**
     * PUT /api/students/{id}/scores/{course} —— 修改单科成绩。
     * course 支持 语文/数学/英语、1/2/3、chinese/math/english；请求体 {"score": 90}。
     */
    @PutMapping("/{id}/scores/{course}")
    public synchronized ResponseEntity<Map<String, Object>> updateScore(
            @PathVariable("id") int id,
            @PathVariable("course") String course,
            @RequestBody Map<String, Object> request) {
        final String courseName;
        final int score;
        try {
            courseName = normalizeCourse(course);
            score = requiredInt(request, "score");
        } catch (IllegalArgumentException e) {
            return badRequest(e.getMessage());
        }

        List<Student> students = readAllFromFile();
        Student student = findIn(students, id);
        if (student == null) {
            return notFound("学号 " + id + " 的学生不存在，无法修改成绩");
        }
        try {
            switch (courseName) {
                case "语文" -> student.setChinese(score);
                case "数学" -> student.setMath(score);
                case "英语" -> student.setEnglish(score);
                default -> throw new IllegalArgumentException("课程名只能是 语文/数学/英语");
            }
        } catch (IllegalArgumentException e) {
            return badRequest(e.getMessage());
        }

        writeAllToFile(students);
        Map<String, Object> body = envelope(true, "已将学号 " + id + " 的" + courseName + "更新为 " + score);
        body.put("student", toMap(student));
        return ResponseEntity.ok(body);
    }

    // ==================== 删：重复删除返回 404 ====================

    /** DELETE /api/students/{id} —— 按学号删除；不存在返回 404 */
    @DeleteMapping("/{id}")
    public synchronized ResponseEntity<Map<String, Object>> delete(@PathVariable("id") int id) {
        List<Student> students = readAllFromFile();
        Student student = findIn(students, id);
        if (student == null) {
            return notFound("学号 " + id + " 的学生不存在，无需删除");
        }
        students.remove(student);
        writeAllToFile(students);
        Map<String, Object> body = envelope(true, "已删除学号 " + id + " 的学生");
        body.put("count", students.size());
        return ResponseEntity.ok(body);
    }

    /** POST /api/students/reload —— 重新读取 students.csv（外部改动后同步） */
    @PostMapping("/reload")
    public ResponseEntity<Map<String, Object>> reload() {
        List<Student> students = readAllFromFile();
        Map<String, Object> body = envelope(true, "已从 " + dataFile + " 重新加载");
        body.put("count", students.size());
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

    /** Jackson 解析请求体失败等漏网之鱼也由本类兜底，仍只在这一个类里拼响应 */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> onIllegalArgument(IllegalArgumentException e) {
        return badRequest(e.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> onIllegalState(IllegalStateException e) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(envelope(false, e.getMessage()));
    }

    // ==================== 文件读写：本类直接完成，不经过任何 Service ====================

    /** 读全表；文件不存在时视为空表；格式错误行跳过（与 FileStudentRepository 的约定一致） */
    private List<Student> readAllFromFile() {
        if (!Files.exists(dataFile)) {
            return new ArrayList<>();
        }
        List<Student> students = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(dataFile, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                Student student = parseLine(line);
                if (student != null) {
                    students.add(student);
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("读取学生文件失败: " + dataFile, e);
        }
        return students;
    }

    /** 整表覆盖写回，每行：学号\t姓名\t语文\t数学\t英语 */
    private void writeAllToFile(List<Student> students) {
        try {
            Path parent = dataFile.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (BufferedWriter writer = Files.newBufferedWriter(
                    dataFile, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING,
                    StandardOpenOption.WRITE)) {
                for (Student student : students) {
                    writer.write(formatLine(student));
                    writer.newLine();
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("写入学生文件失败: " + dataFile, e);
        }
    }

    private static String formatLine(Student student) {
        return student.getId() + "\t" + student.getName() + "\t"
                + student.getChinese() + "\t" + student.getMath() + "\t" + student.getEnglish();
    }

    private static Student parseLine(String line) {
        if (line == null || line.isBlank()) {
            return null;
        }
        String[] parts = line.split("\t", -1);
        if (parts.length != 5) {
            return null;
        }
        try {
            String name = parts[1].trim();
            if (name.isEmpty()) {
                return null;
            }
            return new Student(
                    Integer.parseInt(parts[0].trim()), name,
                    Integer.parseInt(parts[2].trim()),
                    Integer.parseInt(parts[3].trim()),
                    Integer.parseInt(parts[4].trim()));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // ==================== 请求解析 / 响应拼装的小工具 ====================

    private static Student toStudent(Map<String, Object> request) {
        int id = requiredInt(request, "id");
        String name = requiredName(request);
        // Student 构造器负责成绩范围校验（0~100），越界抛 IllegalArgumentException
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

    private static int orInt(Map<String, Object> request, String field, int defaultValue) {
        return request.containsKey(field) ? requiredInt(request, field) : defaultValue;
    }

    private static String normalizeCourse(String course) {
        if (course == null) {
            throw new IllegalArgumentException("课程名不能为空");
        }
        return switch (course.trim().toLowerCase()) {
            case "语文", "1", "chinese" -> "语文";
            case "数学", "2", "math" -> "数学";
            case "英语", "3", "english" -> "英语";
            default -> throw new IllegalArgumentException(
                    "课程名只能是 语文/数学/英语（也支持 1/2/3、chinese/math/english）");
        };
    }

    private static int indexOf(List<Student> students, int id) {
        for (int i = 0; i < students.size(); i++) {
            if (students.get(i).getId() == id) {
                return i;
            }
        }
        return -1;
    }

    private static Student findIn(List<Student> students, int id) {
        int index = indexOf(students, id);
        return index < 0 ? null : students.get(index);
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
