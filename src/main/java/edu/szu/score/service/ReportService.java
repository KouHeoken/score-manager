package edu.szu.score.service;

import edu.szu.score.api.ApiException;
import edu.szu.score.api.dto.ApiModels.CourseReport;
import edu.szu.score.api.dto.ApiModels.CourseScoreEntry;
import edu.szu.score.api.dto.ApiModels.GradeDistribution;
import edu.szu.score.api.dto.ApiModels.StudentReport;
import edu.szu.score.model.Student;
import edu.szu.score.repository.StudentRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * ②③④ 只读报告服务：把既有的 StudentManager / ScoreStatistics 能力
 * 组装为 API 可直接返回的结构化数据，并生成可读报告文本。
 *
 * <p>本类不修改任何成绩数据，也不触发修改次数或操作日志。</p>
 */
@Service
public class ReportService {

    private final StudentManager manager;
    private final StudentRepository repository;
    private final ScoreStatistics statistics;

    public ReportService(StudentManager manager, StudentRepository repository, ScoreStatistics statistics) {
        if (manager == null || repository == null || statistics == null) {
            throw new IllegalArgumentException("依赖不能为 null");
        }
        this.manager = manager;
        this.repository = repository;
        this.statistics = statistics;
    }

    /** ② 按学号查询单个学生的成绩单 */
    public StudentReport studentReport(int studentId) {
        Student student = manager.findById(studentId);
        if (student == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "学号 " + studentId + " 不存在");
        }
        return toReport(student);
    }

    /** ③ 全部学生成绩单：平均分降序，平均分相同按学号升序；空列表返回空数组 */
    public List<StudentReport> allStudentReports() {
        return repository.readAll().stream()
                .map(ReportService::toReport)
                .sorted(Comparator.comparingDouble(StudentReport::average).reversed()
                        .thenComparingInt(StudentReport::studentId))
                .toList();
    }

    /** ④ 课程成绩报告：成绩降序、统计信息、等级分布、可读文本 */
    public CourseReport courseReport(String courseName) {
        String course = ScoreStatistics.courseName(courseName);
        List<Student> students = repository.readAll();

        // 复用 ScoreStatistics 的单科统计方法，Map 的 key 规则与其 getSingleCourseScores 一致
        Map<String, Integer> scores = new LinkedHashMap<>();
        for (Student s : students) {
            scores.put(s.getName() + "(" + s.getId() + ")", StudentCommandService.scoreOf(s, course));
        }

        double[] stats = students.isEmpty()
                ? new double[ScoreStatistics.STAT_PASS_RATE + 1]
                : statistics.calculateStats(scores);
        int[] dist = students.isEmpty()
                ? new int[ScoreStatistics.GRADE_FAIL + 1]
                : statistics.calculateGradeDistribution(scores);

        // 成绩降序，同分按学号升序（比原控制台版同分按姓名排序更适合 API）
        List<Student> ranked = new ArrayList<>(students);
        ranked.sort(Comparator.comparingInt((Student s) -> StudentCommandService.scoreOf(s, course)).reversed()
                .thenComparingInt(Student::getId));
        List<CourseScoreEntry> entries = ranked.stream()
                .map(s -> new CourseScoreEntry(s.getName(), s.getId(), StudentCommandService.scoreOf(s, course)))
                .toList();

        GradeDistribution distribution = new GradeDistribution(
                dist[ScoreStatistics.GRADE_EXCELLENT], dist[ScoreStatistics.GRADE_GOOD],
                dist[ScoreStatistics.GRADE_AVERAGE], dist[ScoreStatistics.GRADE_PASS],
                dist[ScoreStatistics.GRADE_FAIL]);

        return new CourseReport(course, entries,
                stats[ScoreStatistics.STAT_AVG], stats[ScoreStatistics.STAT_MAX],
                stats[ScoreStatistics.STAT_MIN], stats[ScoreStatistics.STAT_PASS_RATE],
                distribution, buildReportText(course, entries, stats, distribution));
    }

    private static StudentReport toReport(Student s) {
        return new StudentReport(s.getId(), s.getName(), s.getChinese(), s.getMath(), s.getEnglish(), s.getAverage());
    }

    /** 生成与控制台版 printCourseReport 风格一致的可读文本 */
    private static String buildReportText(String course, List<CourseScoreEntry> entries,
                                          double[] stats, GradeDistribution dist) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.ROOT, "%n========== %s成绩报告 ==========%n", course));
        if (entries.isEmpty()) {
            sb.append("（暂无学生数据，无法生成课程报告）").append(System.lineSeparator());
            return sb.toString();
        }

        sb.append("【成绩列表（降序）】").append(System.lineSeparator());
        int rank = 1;
        for (CourseScoreEntry entry : entries) {
            sb.append(String.format(Locale.ROOT, "  第%2d名  %s(%d) : %3d 分%n",
                    rank++, entry.studentName(), entry.studentId(), entry.score()));
        }

        sb.append(System.lineSeparator()).append("【统计信息】").append(System.lineSeparator());
        sb.append(String.format(Locale.ROOT, "  平均分: %.2f%n", stats[ScoreStatistics.STAT_AVG]));
        sb.append(String.format(Locale.ROOT, "  最高分: %.0f%n", stats[ScoreStatistics.STAT_MAX]));
        sb.append(String.format(Locale.ROOT, "  最低分: %.0f%n", stats[ScoreStatistics.STAT_MIN]));
        sb.append(String.format(Locale.ROOT, "  及格率: %.2f%%%n", stats[ScoreStatistics.STAT_PASS_RATE]));

        sb.append(System.lineSeparator()).append("【等级分布】").append(System.lineSeparator());
        sb.append("  优秀 (≥90)  : ").append(dist.excellent()).append(" 人").append(System.lineSeparator());
        sb.append("  良好 (80-89): ").append(dist.good()).append(" 人").append(System.lineSeparator());
        sb.append("  中等 (70-79): ").append(dist.average()).append(" 人").append(System.lineSeparator());
        sb.append("  及格 (60-69): ").append(dist.pass()).append(" 人").append(System.lineSeparator());
        sb.append("  不及格(<60) : ").append(dist.fail()).append(" 人").append(System.lineSeparator());
        sb.append("==========================================");
        return sb.toString();
    }
}
