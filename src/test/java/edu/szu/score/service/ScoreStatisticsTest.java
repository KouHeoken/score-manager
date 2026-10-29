/*
Exp2-IV
为ScoreStatistic生成单元测试，仅覆盖新增功能，覆盖正常值、边界值、异常值（如果有）
 */

package edu.szu.score.service;

import edu.szu.score.model.Student;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ScoreStatistics 新增功能单元测试
 *
 * <p>
 * 仅覆盖：单科成绩获取、统计信息计算、等级分布计算、课程报告打印。
 * 使用 @BeforeEach 初始化通用数据，@AfterEach 恢复标准输出流。
 * </p>
 */
@DisplayName("ScoreStatistics 新增功能测试")
class ScoreStatisticsTest {

    private List<Student> studentList;
    private ScoreStatistics stats;

    // 用于捕获控制台输出
    private final ByteArrayOutputStream outContent = new ByteArrayOutputStream();
    private final PrintStream originalOut = System.out;

    @BeforeEach
    void setUp() {
        // 准备 3 个学生，覆盖不同分数段
        // 1001 张三: 90, 80, 70
        // 1002 李四: 80, 80, 80
        // 1003 王五: 100, 90, 50 (Course3 不及格)
        studentList = new ArrayList<>();
        studentList.add(new Student(1001, "张三", 90, 80, 70));
        studentList.add(new Student(1002, "李四", 80, 80, 80));
        studentList.add(new Student(1003, "王五", 100, 90, 50));

        stats = new ScoreStatistics(studentList);

        // 重定向 System.out
        System.setOut(new PrintStream(outContent));
    }

    @AfterEach
    void tearDown() {
        System.setOut(originalOut);
        stats = null;
        studentList = null;
    }

    private String getOutput() {
        return outContent.toString().replace("\r\n", "\n");
    }

    // ==========================================================
    // 1. getSingleCourseScores
    // ==========================================================
    @Nested
    @DisplayName("1. getSingleCourseScores 方法")
    class GetSingleCourseScoresTests {

        @Test
        @DisplayName("正常值：获取 Course1 成绩，返回正确 Map 和顺序")
        void testCourse1() {
            Map<String, Integer> map = stats.getSingleCourseScores(1);
            assertEquals(3, map.size());
            // LinkedHashMap 保证插入顺序
            assertArrayEquals(
                    new String[] { "张三(1001)", "李四(1002)", "王五(1003)" },
                    map.keySet().toArray());
            assertEquals(90, map.get("张三(1001)"));
            assertEquals(80, map.get("李四(1002)"));
            assertEquals(100, map.get("王五(1003)"));
        }

        @Test
        @DisplayName("正常值：获取 Course3 成绩，校验取值正确")
        void testCourse3() {
            Map<String, Integer> map = stats.getSingleCourseScores(3);
            assertEquals(70, map.get("张三(1001)"));
            assertEquals(80, map.get("李四(1002)"));
            assertEquals(50, map.get("王五(1003)"));
        }

        @Test
        @DisplayName("边界值：空学生列表返回空 Map")
        void testEmptyStudents() {
            ScoreStatistics emptyStats = new ScoreStatistics(new ArrayList<>());
            Map<String, Integer> map = emptyStats.getSingleCourseScores(1);
            assertNotNull(map);
            assertTrue(map.isEmpty());
        }

        @ParameterizedTest
        @ValueSource(ints = { 0, 4, -1 })
        @DisplayName("异常值：非法课程号抛出 IllegalArgumentException")
        void testInvalidCourseNo(int courseNo) {
            assertThrows(IllegalArgumentException.class, () -> stats.getSingleCourseScores(courseNo));
        }
    }

    // ==========================================================
    // 2. calculateStats
    // ==========================================================
    @Nested
    @DisplayName("2. calculateStats 方法")
    class CalculateStatsTests {

        @Test
        @DisplayName("正常值：统计平均/最高/最低/及格率")
        void testNormalStats() {
            // Course3 成绩: 70, 80, 50
            Map<String, Integer> map = stats.getSingleCourseScores(3);
            double[] res = stats.calculateStats(map);

            // 平均: (70+80+50)/3 = 66.67
            assertEquals(66.67, res[ScoreStatistics.STAT_AVG], 0.01);
            assertEquals(80, res[ScoreStatistics.STAT_MAX]);
            assertEquals(50, res[ScoreStatistics.STAT_MIN]);
            // 及格: 70, 80，共 2 人，2/3 = 66.67%
            assertEquals(66.67, res[ScoreStatistics.STAT_PASS_RATE], 0.01);
        }

        @Test
        @DisplayName("边界值：全部满分（100），及格率 100%，最值相同")
        void testAllFullMarks() {
            Map<String, Integer> map = new HashMap<>();
            map.put("A", 100);
            map.put("B", 100);
            double[] res = stats.calculateStats(map);

            assertEquals(100.0, res[ScoreStatistics.STAT_AVG]);
            assertEquals(100.0, res[ScoreStatistics.STAT_MAX]);
            assertEquals(100.0, res[ScoreStatistics.STAT_MIN]);
            assertEquals(100.0, res[ScoreStatistics.STAT_PASS_RATE]);
        }

        @Test
        @DisplayName("边界值：全部 0 分，及格率 0%")
        void testAllZero() {
            Map<String, Integer> map = new HashMap<>();
            map.put("A", 0);
            map.put("B", 0);
            double[] res = stats.calculateStats(map);

            assertEquals(0.0, res[ScoreStatistics.STAT_AVG]);
            assertEquals(0.0, res[ScoreStatistics.STAT_MAX]);
            assertEquals(0.0, res[ScoreStatistics.STAT_MIN]);
            assertEquals(0.0, res[ScoreStatistics.STAT_PASS_RATE]);
        }

        @Test
        @DisplayName("边界值：恰好 60 分算及格，59 分算不及格")
        void testPassRateBoundary() {
            Map<String, Integer> map = new HashMap<>();
            map.put("Pass", 60);
            map.put("Fail", 59);
            double[] res = stats.calculateStats(map);

            // 1 人及格，1 人不及格，及格率 50%
            assertEquals(50.0, res[ScoreStatistics.STAT_PASS_RATE]);
        }

        @Test
        @DisplayName("异常值：传入 null 抛出 IllegalArgumentException")
        void testNullMap() {
            assertThrows(IllegalArgumentException.class, () -> stats.calculateStats(null));
        }

        @Test
        @DisplayName("异常值：传入空 Map 抛出 IllegalStateException")
        void testEmptyMap() {
            assertThrows(IllegalStateException.class, () -> stats.calculateStats(Collections.emptyMap()));
        }
    }

    // ==========================================================
    // 3. calculateGradeDistribution
    // ==========================================================
    @Nested
    @DisplayName("3. calculateGradeDistribution 方法")
    class CalculateGradeDistributionTests {

        @Test
        @DisplayName("正常值：覆盖所有等级")
        void testAllGrades() {
            Map<String, Integer> map = new HashMap<>();
            map.put("优秀", 95);
            map.put("良好", 85);
            map.put("中等", 75);
            map.put("及格", 65);
            map.put("不及格", 55);
            map.put("优秀2", 90);

            int[] dist = stats.calculateGradeDistribution(map);

            assertEquals(2, dist[ScoreStatistics.GRADE_EXCELLENT]);
            assertEquals(1, dist[ScoreStatistics.GRADE_GOOD]);
            assertEquals(1, dist[ScoreStatistics.GRADE_AVERAGE]);
            assertEquals(1, dist[ScoreStatistics.GRADE_PASS]);
            assertEquals(1, dist[ScoreStatistics.GRADE_FAIL]);
        }

        @Test
        @DisplayName("边界值：各等级临界点分数归类")
        void testGradeBoundaries() {
            Map<String, Integer> map = new HashMap<>();
            map.put("90", 90); // 优
            map.put("89", 89); // 良
            map.put("80", 80); // 良
            map.put("79", 79); // 中
            map.put("70", 70); // 中
            map.put("69", 69); // 及格
            map.put("60", 60); // 及格
            map.put("59", 59); // 不及格
            map.put("0", 0); // 不及格

            int[] dist = stats.calculateGradeDistribution(map);

            assertEquals(1, dist[ScoreStatistics.GRADE_EXCELLENT]);
            assertEquals(2, dist[ScoreStatistics.GRADE_GOOD]);
            assertEquals(2, dist[ScoreStatistics.GRADE_AVERAGE]);
            assertEquals(2, dist[ScoreStatistics.GRADE_PASS]);
            assertEquals(2, dist[ScoreStatistics.GRADE_FAIL]);
        }

        @Test
        @DisplayName("异常值：传入 null 抛出 IllegalArgumentException")
        void testNullMap() {
            assertThrows(IllegalArgumentException.class, () -> stats.calculateGradeDistribution(null));
        }

        @Test
        @DisplayName("异常值：传入空 Map 抛出 IllegalStateException")
        void testEmptyMap() {
            assertThrows(IllegalStateException.class, () -> stats.calculateGradeDistribution(Collections.emptyMap()));
        }
    }

    // ==========================================================
    // 4. printCourseReport
    // ==========================================================
    @Nested
    @DisplayName("4. printCourseReport 方法")
    class PrintCourseReportTests {

        @Test
        @DisplayName("正常值：输出报告包含排名、统计信息、等级分布")
        void testPrintNormal() {
            stats.printCourseReport(3); // Course3: 70, 80, 50
            String out = getOutput();

            // 1. 验证标题
            assertTrue(out.contains("Course3 成绩报告"));
            // 2. 验证降序排名 (李四 80 -> 张三 70 -> 王五 50)
            assertTrue(out.indexOf("李四(1002)") < out.indexOf("张三(1001)"));
            assertTrue(out.indexOf("张三(1001)") < out.indexOf("王五(1003)"));
            // 3. 验证统计信息
            assertTrue(out.contains("平均分: 66.67"));
            assertTrue(out.contains("最高分: 80"));
            assertTrue(out.contains("最低分: 50"));
            assertTrue(out.contains("及格率: 66.67%"));
            // 4. 验证等级分布
            assertTrue(out.contains("不及格(<60) : 1 人"));
        }

        @Test
        @DisplayName("边界值：空学生列表输出提示信息")
        void testPrintEmptyStudents() {
            ScoreStatistics emptyStats = new ScoreStatistics(new ArrayList<>());
            emptyStats.printCourseReport(1);

            assertTrue(getOutput().contains("暂无学生数据，无法生成课程报告"));
        }

        @ParameterizedTest
        @ValueSource(ints = { 0, 4 })
        @DisplayName("异常值：非法课程号抛出 IllegalArgumentException")
        void testPrintInvalidCourse(int courseNo) {
            assertThrows(IllegalArgumentException.class, () -> stats.printCourseReport(courseNo));
        }
    }
}