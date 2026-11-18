package edu.szu.score.service;

import edu.szu.score.api.ApiException;
import edu.szu.score.api.dto.ApiModels.ModifyResult;
import edu.szu.score.model.Student;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * ①⑤⑥ 学生成绩写操作的统一编排：录入、修改、删除 + 持久化。
 *
 * <p>职责边界与接口设计保持一致：</p>
 * <ul>
 *   <li>录入成绩只写数据，不增加修改次数、不写操作日志；</li>
 *   <li>只有 {@link #updateScore} 会同时触发 ⑧ 计数与 ⑨ 日志；</li>
 *   <li>删除只移除学生主记录，审计数据保留；</li>
 *   <li>每次写操作后把当前学生列表同步写回数据文件。</li>
 * </ul>
 */
@Service
public class StudentCommandService {

    /** 设计文档限定的可删除学号 */
    public static final int DELETABLE_STUDENT_ID = 1001;

    private final StudentManager manager;
    private final ScoreModificationService modifications;
    private final String dataFilePath;

    public StudentCommandService(StudentManager manager,
                                 ScoreModificationService modifications,
                                 @Value("${score.data.file:students.csv}") String dataFilePath) {
        if (manager == null || modifications == null) {
            throw new IllegalArgumentException("依赖不能为 null");
        }
        if (dataFilePath == null || dataFilePath.isBlank()) {
            throw new IllegalArgumentException("数据文件路径不能为空");
        }
        this.manager = manager;
        this.modifications = modifications;
        this.dataFilePath = dataFilePath;
    }

    /**
     * ① 录入一条成绩记录。
     *
     * <p>底层模型一个学生固定有三科成绩：学号不存在时以给定姓名建生，
     * 目标科目录入给定成绩、其余两科初始化为 0；学号已存在时，
     * 仅允许为仍为 0 的科目补录，已有非零成绩则返回 409 引导改用 PATCH。</p>
     */
    public void createScore(int studentId, String studentName, String courseName, int score) {
        String course = ScoreStatistics.courseName(courseName); // 课程名非法 -> 400
        validateScore(score);                                    // 成绩越界 -> 400
        if (studentName == null || studentName.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "姓名不能为空");
        }

        Student student = manager.findById(studentId);
        if (student == null) {
            Student created = switch (course) {
                case "语文" -> new Student(studentId, studentName, score, 0, 0);
                case "数学" -> new Student(studentId, studentName, 0, score, 0);
                default -> new Student(studentId, studentName, 0, 0, score);
            };
            manager.add(created);
        } else {
            if (scoreOf(student, course) != 0) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "学号 " + studentId + " 的" + course + "成绩已录入，请改用 PATCH 修改");
            }
            manager.updateScore(studentId, course, score); // 补录不计入修改次数
        }
        save();
    }

    /**
     * ⑤ 修改某生某科成绩；这是唯一会累加修改次数并写操作日志的方法。
     *
     * @param operator 当前登录教师账号，来自认证拦截器
     */
    public ModifyResult updateScore(int studentId, String courseName, int score, String operator) {
        String course = ScoreStatistics.courseName(courseName);
        validateScore(score);

        Student student = manager.findById(studentId);
        if (student == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "学号 " + studentId + " 不存在");
        }

        int before = scoreOf(student, course);
        manager.updateScore(studentId, course, score); // setter 校验后赋值
        int count = modifications.record(studentId, operator, course, before, score);
        save();

        return new ModifyResult(studentId, course, before, score, count);
    }

    /** ⑥ 仅删除学号 1001 的学生；审计计数与日志不级联删除 */
    public void deleteStudent(int studentId) {
        if (studentId != DELETABLE_STUDENT_ID) {
            throw new ApiException(HttpStatus.NOT_FOUND, "仅支持删除学号 1001 的学生");
        }
        if (!manager.removeById(studentId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "学号 " + studentId + " 不存在");
        }
        save();
    }

    /** 按规范课程名读取学生该科成绩 */
    public static int scoreOf(Student student, String courseName) {
        return switch (ScoreStatistics.courseName(courseName)) {
            case "语文" -> student.getChinese();
            case "数学" -> student.getMath();
            case "英语" -> student.getEnglish();
            default -> throw new IllegalArgumentException("课程名只能是 语文/数学/英语，当前：" + courseName);
        };
    }

    /** 成绩必须在 0~100，否则 400 */
    public static void validateScore(int score) {
        if (score < Student.MIN_SCORE || score > Student.MAX_SCORE) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "成绩必须在 " + Student.MIN_SCORE + "~" + Student.MAX_SCORE + " 之间，当前值：" + score);
        }
    }

    private void save() {
        manager.writeToFile(dataFilePath);
    }
}
