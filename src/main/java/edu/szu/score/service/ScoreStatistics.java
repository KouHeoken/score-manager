/*
W6-III-i
生成 ScoreStatistics类：按科目计算StudentManager中学生的 平均分、最高分、最低分，返回 double[]

W6-III-ii
修改：只保留一个public方法，返回值是二维数组double[][]

Exp2-III
为ScoreStatistic类增加方法：
1. 获取学生单科成绩（根据传入参数决定是哪一科），返回Map<String, Integer>
2. 传入Map，统计平均分、最高分、最低分、及格率，返回double[]
3. 传入Map，统计等级分布：优秀（≥90）、良好（80-89）、中等（70-79）、及格（60-69）、不及格（<60），返回int[]
4. 调用上述方法，输出课程成绩报告，包括成绩列表（按成绩降序）、统计信息、等级分布

W9-I
修改 ScoreStatistic 类：
1. 定义一个接口 StudentRepository，有 readAll() 方法返回 List<Student>；ScoreStatistic 有该私有成员，构造方法传入 StudentRepository 初始化。（目的是用桩隔离文件依赖——真实实现读文件，桩返回预设数据，测试用桩验证筛选逻辑）
2. 定义 FileStudentRepository 实现 StudentRepository 接口，构造方法传入文件`students.csv`读取学生数据（每行格式：学号,姓名,课程,成绩；用`BufferedReader`+`try-with-resources`+UTF-8）
3. ScoreStatistic 新增方法：用Stream筛选出成绩≥60的学生，把及格学生写到`passing.csv`（用`BufferedWriter`+`try-with-resources`+UTF-8）
*/
package edu.szu.score.service;

import edu.szu.score.model.Student;
import edu.szu.score.repository.FileStudentRepository;
import edu.szu.score.repository.StudentRepository;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 成绩统计类：综合统计、单科报告、成绩单排名、及格学生导出。
 * 所有数据都通过构造时注入的 {@link StudentRepository} 获取，不直接依赖具体存储。
 */
public class ScoreStatistics {

    /** 第一维：科目下标 */
    public static final int CHINESE = 0;
    public static final int MATH = 1;
    public static final int ENGLISH = 2;

    /** 第二维：统计量下标 */
    public static final int AVG = 0;
    public static final int MAX = 1;
    public static final int MIN = 2;

    // 统计信息数组的下标
    public static final int STAT_AVG = 0;
    public static final int STAT_MAX = 1;
    public static final int STAT_MIN = 2;
    public static final int STAT_PASS_RATE = 3;

    // 等级分布数组的下标
    public static final int GRADE_EXCELLENT = 0; // 优秀
    public static final int GRADE_GOOD = 1; // 良好
    public static final int GRADE_AVERAGE = 2; // 中等
    public static final int GRADE_PASS = 3; // 及格
    public static final int GRADE_FAIL = 4; // 不及格

    /** 默认导出的及格学生文件名 */
    public static final String DEFAULT_PASSING_FILE = "passing.csv";

    private final StudentRepository repository;

    public ScoreStatistics(StudentRepository repository) {
        if (repository == null) {
            throw new IllegalArgumentException("StudentRepository 不能为 null");
        }
        this.repository = repository;
    }

    /**
     * 校验课程名并返回规范名称。
     * 接受 语文/数学/英语，也兼容 1/2/3 与 chinese/math/english 写法。
     */
    public static String courseName(String courseName) {
        if (courseName == null || courseName.isBlank()) {
            throw new IllegalArgumentException("课程名不能为空");
        }
        return switch (courseName.trim()) {
            case "语文", "1", "chinese", "Chinese" -> "语文";
            case "数学", "2", "math", "Math" -> "数学";
            case "英语", "3", "english", "English" -> "英语";
            default -> throw new IllegalArgumentException("课程名只能是 语文/数学/英语，当前：" + courseName);
        };
    }

    /** 规范课程名对应的科目下标 */
    private static int courseIndex(String name) {
        return switch (name) {
            case "语文" -> CHINESE;
            case "数学" -> MATH;
            case "英语" -> ENGLISH;
            default -> throw new IllegalArgumentException("课程名只能是 语文/数学/英语，当前：" + name);
        };
    }

    // ==================== 综合统计 ====================

    /**
     * 按科目统计平均分、最高分、最低分。
     *
     * @return double[3][3]，第一维为科目，第二维为 {平均分, 最高分, 最低分}
     */
    public double[][] stats() {
        List<Student> students = repository.readAll(); // 每次调用读取仓储最新数据
        int n = students.size();
        if (n == 0)
            throw new IllegalStateException("学生列表为空，无法统计");

        double[] sum = new double[3];
        double[] max = { Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY };
        double[] min = { Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY };

        for (Student s : students) {
            int[] scores = { s.getChinese(), s.getMath(), s.getEnglish() };
            for (int i = 0; i < 3; i++) {
                int v = scores[i];
                sum[i] += v;
                if (v > max[i])
                    max[i] = v;
                if (v < min[i])
                    min[i] = v;
            }
        }

        double[][] result = new double[3][3];
        for (int i = 0; i < 3; i++) {
            result[i][AVG] = sum[i] / n;
            result[i][MAX] = max[i];
            result[i][MIN] = min[i];
        }
        return result;
    }

    // ==================== 成绩单（由 StudentManager 迁入，基于 repository） ====================

    /**
     * 获取成绩单：汇总每个学生的所有课程成绩，按总分降序排列；
     * 总分相同时，按学号升序排列。
     *
     * @return 排序后的新列表，不改变仓储中的原始顺序
     */
    public List<Student> getRankedStudents() {
        List<Student> sorted = new ArrayList<>(repository.readAll());
        sorted.sort(
                Comparator.comparingInt(Student::getTotal).reversed()
                        .thenComparingInt(Student::getId)
        );
        return sorted;
    }

    /** 调用 getRankedStudents() 获取成绩单并打印输出 */
    public void printRankedStudents() {
        List<Student> ranked = getRankedStudents();
        if (ranked.isEmpty()) {
            System.out.println("（暂无学生信息，无法生成成绩单）");
            return;
        }

        System.out.println("========== 成绩单（按总分降序、学号升序） ==========");
        System.out.printf("%-4s %-12s %-8s %-6s %-6s %-6s %-6s %-8s%n",
                "排名", "学号", "姓名", "语文", "数学", "英语", "总分", "平均分");

        int rank = 1;
        for (Student s : ranked) {
            System.out.printf("%-5d %-13d %-9s %-9d %-9d %-9d %-9d %-9.2f%n",
                    rank++,
                    s.getId(),
                    s.getName(),
                    s.getChinese(),
                    s.getMath(),
                    s.getEnglish(),
                    s.getTotal(),
                    s.getAverage());
        }
        System.out.println("====================================================");
    }

    // ==================== 单科数据处理方法 ====================

    /**
     * 1. 获取学生单科成绩列表。
     * Key 使用 "姓名(学号)" 以避免同名同姓覆盖。
     *
     * @param courseName 课程名：语文 / 数学 / 英语
     * @return Map<学生信息, 分数>
     */
    public Map<String, Integer> getSingleCourseScores(String courseName) {
        String name = courseName(courseName);
        int index = courseIndex(name);
        List<Student> students = repository.readAll();
        Map<String, Integer> scoreMap = new LinkedHashMap<>();
        for (Student s : students) {
            int score = switch (index) {
                case CHINESE -> s.getChinese();
                case MATH -> s.getMath();
                case ENGLISH -> s.getEnglish();
                default -> throw new IllegalArgumentException("课程名只能是 语文/数学/英语，当前：" + courseName);
            };
            String key = s.getName() + "(" + s.getId() + ")";
            scoreMap.put(key, score);
        }
        return scoreMap;
    }

    /**
     * 2. 传入单科成绩 Map，统计平均分、最高分、最低分、及格率。
     *
     * @param scores 单科成绩 Map
     * @return double[4]，下标见 STAT_AVG, STAT_MAX, STAT_MIN, STAT_PASS_RATE（及格率以百分比 0-100 计）
     */
    public double[] calculateStats(Map<String, Integer> scores) {
        if (scores == null) {
            throw new IllegalArgumentException("成绩 Map 不能为 null");
        }
        if (scores.isEmpty()) {
            throw new IllegalStateException("成绩数据为空，无法统计");
        }

        int sum = 0;
        int max = Integer.MIN_VALUE;
        int min = Integer.MAX_VALUE;
        int passCount = 0;

        for (int score : scores.values()) {
            sum += score;
            max = Math.max(max, score);
            min = Math.min(min, score);
            if (score >= 60) {
                passCount++;
            }
        }
        int n = scores.size();
        return new double[] {
                (double) sum / n,
                max,
                min,
                (double) passCount / n * 100.0
        };
    }

    /**
     * 3. 传入单科成绩 Map，统计等级分布。
     *
     * @param scores 单科成绩 Map
     * @return int[5]，下标见 GRADE_EXCELLENT, GRADE_GOOD, GRADE_AVERAGE, GRADE_PASS, GRADE_FAIL
     */
    public int[] calculateGradeDistribution(Map<String, Integer> scores) {
        if (scores == null) {
            throw new IllegalArgumentException("成绩 Map 不能为 null");
        }
        if (scores.isEmpty()) {
            throw new IllegalStateException("成绩数据为空，无法统计");
        }

        int[] dist = new int[5];
        for (int score : scores.values()) {
            if (score >= 90)
                dist[GRADE_EXCELLENT]++;
            else if (score >= 80)
                dist[GRADE_GOOD]++;
            else if (score >= 70)
                dist[GRADE_AVERAGE]++;
            else if (score >= 60)
                dist[GRADE_PASS]++;
            else
                dist[GRADE_FAIL]++;
        }
        return dist;
    }

    /**
     * 4. 调用上述方法，输出指定课程的成绩报告。
     * 包含：成绩列表（降序）、统计信息、等级分布。
     *
     * @param courseName 课程名：语文 / 数学 / 英语
     */
    public void printCourseReport(String courseName) {
        String subject = courseName(courseName);
        List<Student> students = repository.readAll();
        if (students.isEmpty()) {
            System.out.println("（暂无学生数据，无法生成课程报告）");
            return;
        }

        Map<String, Integer> scores = getSingleCourseScores(courseName);
        double[] stats = calculateStats(scores);
        int[] dist = calculateGradeDistribution(scores);

        // 按成绩降序排列，成绩相同时按 Key（即姓名+学号）自然升序
        List<Map.Entry<String, Integer>> list = new ArrayList<>(scores.entrySet());
        list.sort(Map.Entry.<String, Integer>comparingByValue().reversed()
                .thenComparing(Map.Entry.comparingByKey()));

        System.out.printf("\n========== %s成绩报告 ==========%n", subject);

        System.out.println("【成绩列表（降序）】");
        int rank = 1;
        for (Map.Entry<String, Integer> entry : list) {
            System.out.printf("  第%2d名  %-15s : %3d 分%n", rank++, entry.getKey(), entry.getValue());
        }

        System.out.println("\n【统计信息】");
        System.out.printf("  平均分: %.2f%n", stats[STAT_AVG]);
        System.out.printf("  最高分: %.0f%n", stats[STAT_MAX]);
        System.out.printf("  最低分: %.0f%n", stats[STAT_MIN]);
        System.out.printf("  及格率: %.2f%%%n", stats[STAT_PASS_RATE]);

        System.out.println("\n【等级分布】");
        System.out.println("  优秀 (≥90)  : " + dist[GRADE_EXCELLENT] + " 人");
        System.out.println("  良好 (80-89): " + dist[GRADE_GOOD] + " 人");
        System.out.println("  中等 (70-79): " + dist[GRADE_AVERAGE] + " 人");
        System.out.println("  及格 (60-69): " + dist[GRADE_PASS] + " 人");
        System.out.println("  不及格(<60) : " + dist[GRADE_FAIL] + " 人");
        System.out.println("==========================================\n");
    }

    // ==================== 导出及格学生 ====================

    /** 筛选三科均 ≥60 的学生，导出到默认的 passing.csv */
    public void exportPassingStudents() {
        exportPassingStudents(DEFAULT_PASSING_FILE);
    }

    /**
     * 筛选三科均 ≥60 的学生，导出到指定文件。
     * 每行格式：学号\t姓名\t语文成绩\t数学成绩\t英语成绩（无表头，UTF-8）。
     */
    public void exportPassingStudents(String outputPath) {
        if (outputPath == null || outputPath.isBlank()) {
            throw new IllegalArgumentException("导出文件路径不能为空");
        }
        List<Student> students = repository.readAll();

        // 使用 Stream 筛选及格学生（所有科目成绩均 ≥ 60）
        List<Student> passingStudents = students.stream()
                .filter(s -> s.getChinese() >= 60 && s.getMath() >= 60 && s.getEnglish() >= 60)
                .collect(Collectors.toList());

        if (passingStudents.isEmpty()) {
            System.out.println("暂无及格学生，未生成文件。");
            return;
        }

        // try-with-resources 自动关闭流，指定 UTF-8
        Path path = Path.of(outputPath);
        try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            for (Student s : passingStudents) {
                writer.write(FileStudentRepository.formatLine(s));
                writer.newLine();
            }
            System.out.println("成功导出 " + passingStudents.size() + " 名及格学生至: " + outputPath);
        } catch (IOException e) {
            throw new RuntimeException("导出及格学生文件失败: " + outputPath, e);
        }
    }
}
