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
import edu.szu.score.repository.StudentRepository;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 成绩统计类。
 * 既保留了原有的二维数组综合统计，又新增了单科详细报告功能。
 */
public class ScoreStatistics {

    /** 第一维：科目下标 */
    public static final int COURSE1 = 0;
    public static final int COURSE2 = 1;
    public static final int COURSE3 = 2;

    /** 第二维：统计量下标 */
    public static final int AVG = 0;
    public static final int MAX = 1;
    public static final int MIN = 2;

    // 新增：统计信息数组的下标
    public static final int STAT_AVG = 0;
    public static final int STAT_MAX = 1;
    public static final int STAT_MIN = 2;
    public static final int STAT_PASS_RATE = 3;

    // 新增：等级分布数组的下标
    public static final int GRADE_EXCELLENT = 0; // 优秀
    public static final int GRADE_GOOD = 1; // 良好
    public static final int GRADE_AVERAGE = 2; // 中等
    public static final int GRADE_PASS = 3; // 及格
    public static final int GRADE_FAIL = 4; // 不及格

    private final StudentRepository repository; // 依赖接口

    // 构造方法注入接口
    public ScoreStatistics(StudentRepository repository) {
        if (repository == null) {
            throw new IllegalArgumentException("StudentRepository 不能为 null");
        }
        this.repository = repository;
    }

    // ==================== 原有的综合统计方法 ====================

    /**
     * 按科目统计平均分、最高分、最低分。
     * 
     * @return double[3][3]，第一维为科目，第二维为 {平均分, 最高分, 最低分}
     */
    public double[][] stats() {
        List<Student> students = repository.readAll(); // 每次调用时获取最新数据
        int n = students.size();
        if (n == 0)
            throw new IllegalStateException("学生列表为空，无法统计");

        double[] sum = new double[3];
        double[] max = { Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY };
        double[] min = { Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY };

        for (Student s : students) {
            int[] scores = { s.getCourse1(), s.getCourse2(), s.getCourse3() };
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

    // ==================== 新增：单科数据处理方法 ====================

    /**
     * 1. 获取学生单科成绩列表。
     * Key 使用 "姓名(学号)" 以避免同名同姓覆盖。
     *
     * @param courseNo 课程编号 1/2/3
     * @return Map<学生信息, 分数>
     */
    public Map<String, Integer> getSingleCourseScores(int courseNo) {
        List<Student> students = repository.readAll();
        Map<String, Integer> scoreMap = new LinkedHashMap<>();
        for (Student s : students) {
            int score = switch (courseNo) {
                case 1 -> s.getCourse1();
                case 2 -> s.getCourse2();
                case 3 -> s.getCourse3();
                default -> throw new IllegalArgumentException("课程编号只能是 1/2/3，当前：" + courseNo);
            };
            // 使用 "姓名(学号)" 作为 Key，保证唯一性
            String key = s.getName() + "(" + s.getId() + ")";
            scoreMap.put(key, score);
        }
        return scoreMap;
    }

    /**
     * 2. 传入单科成绩 Map，统计平均分、最高分、最低分、及格率。
     *
     * @param scores 单科成绩 Map
     * @return double[4]，下标见 STAT_AVG, STAT_MAX, STAT_MIN, STAT_PASS_RATE（及格率以百分比
     *         0-100 计）
     */
    public double[] calculateStats(Map<String, Integer> scores) {
        // 1. 传参错误：抛出 IllegalArgumentException
        if (scores == null) {
            throw new IllegalArgumentException("成绩 Map 不能为 null");
        }
        // 2. 状态错误（没数据）：抛出 IllegalStateException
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
        double avg = (double) sum / n;
        double passRate = (double) passCount / n * 100.0;

        return new double[] { avg, max, min, passRate };
    }

    /**
     * 3. 传入单科成绩 Map，统计等级分布。
     *
     * @param scores 单科成绩 Map
     * @return int[5]，下标见 GRADE_EXCELLENT, GRADE_GOOD, GRADE_AVERAGE, GRADE_PASS,
     *         GRADE_FAIL
     */
    public int[] calculateGradeDistribution(Map<String, Integer> scores) {
        // 1. 传参错误：抛出 IllegalArgumentException
        if (scores == null) {
            throw new IllegalArgumentException("成绩 Map 不能为 null");
        }
        // 2. 状态错误（没数据）：抛出 IllegalStateException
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
     * @param courseNo 课程编号 1/2/3
     */
    public void printCourseReport(int courseNo) {
        List<Student> students = repository.readAll();
        if (students.isEmpty()) {
            System.out.println("（暂无学生数据，无法生成课程报告）");
            return;
        }

        Map<String, Integer> scores = getSingleCourseScores(courseNo);
        double[] stats = calculateStats(scores);
        int[] dist = calculateGradeDistribution(scores);

        // 按成绩降序排列，成绩相同时按 Key（即姓名+学号）自然升序
        List<Map.Entry<String, Integer>> list = new ArrayList<>(scores.entrySet());
        list.sort(Map.Entry.<String, Integer>comparingByValue().reversed()
                .thenComparing(Map.Entry.comparingByKey()));

        System.out.printf("\n========== Course%d 成绩报告 ==========\n", courseNo);

        System.out.println("【成绩列表（降序）】");
        int rank = 1;
        for (Map.Entry<String, Integer> entry : list) {
            System.out.printf("  第%2d名  %-15s : %3d 分\n", rank++, entry.getKey(), entry.getValue());
        }

        System.out.println("\n【统计信息】");
        System.out.printf("  平均分: %.2f\n", stats[STAT_AVG]);
        System.out.printf("  最高分: %.0f\n", stats[STAT_MAX]);
        System.out.printf("  最低分: %.0f\n", stats[STAT_MIN]);
        System.out.printf("  及格率: %.2f%%\n", stats[STAT_PASS_RATE]);

        System.out.println("\n【等级分布】");
        System.out.println("  优秀 (≥90)  : " + dist[GRADE_EXCELLENT] + " 人");
        System.out.println("  良好 (80-89): " + dist[GRADE_GOOD] + " 人");
        System.out.println("  中等 (70-79): " + dist[GRADE_AVERAGE] + " 人");
        System.out.println("  及格 (60-69): " + dist[GRADE_PASS] + " 人");
        System.out.println("  不及格(<60) : " + dist[GRADE_FAIL] + " 人");
        System.out.println("==========================================\n");
    }
    
    // ==================== 新增：导出及格学生 ====================

    /**
     * 筛选成绩≥60的学生，并写入 passing.csv。
     * 筛选规则：判定为及格学生（所有科目成绩均 ≥ 60）。
     */
    public void exportPassingStudents(String outputPath) {
        List<Student> students = repository.readAll();

        // 1. 使用 Stream 筛选及格学生 (各科成绩均大于等于60)
        List<Student> passingStudents = students.stream()
                .filter(s -> s.getCourse1() >= 60 && s.getCourse2() >= 60 && s.getCourse3() >= 60)
                .collect(Collectors.toList());

        if (passingStudents.isEmpty()) {
            System.out.println("暂无及格学生，未生成文件。");
            return;
        }

        // 2. 写入文件，try-with-resources 自动关闭，指定 UTF-8
        Path path = Path.of(outputPath);
        try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            
            // 写入表头
            writer.write("学号,姓名,Course1,Course2,Course3");
            writer.newLine();

            // 写入数据
            for (Student s : passingStudents) {
                writer.write(String.format("%d,%s,%d,%d,%d",
                        s.getId(), s.getName(), s.getCourse1(), s.getCourse2(), s.getCourse3()));
                writer.newLine();
            }
            System.out.println("成功导出 " + passingStudents.size() + " 名及格学生至: " + outputPath);
            
        } catch (IOException e) {
            throw new RuntimeException("导出及格学生文件失败: " + outputPath, e);
        }
    }
}