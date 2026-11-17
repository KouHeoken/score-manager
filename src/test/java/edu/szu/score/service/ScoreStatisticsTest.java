/*
Exp2-IV
为ScoreStatistic生成单元测试，仅覆盖新增功能，覆盖正常值、边界值、异常值（如果有）
 */

package edu.szu.score.service;

import edu.szu.score.model.Student;
import edu.szu.score.repository.FileStudentRepository;
import edu.szu.score.repository.StudentRepository;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** ScoreStatistics 单元测试：所有统计均通过内存桩仓储驱动，文件相关用临时文件验证。 */
@DisplayName("ScoreStatistics 类测试")
class ScoreStatisticsTest {

    /** 内存桩 */
    static class StubStudentRepository implements StudentRepository {
        private final List<Student> data;

        StubStudentRepository(List<Student> data) {
            this.data = data;
        }

        @Override
        public List<Student> readAll() {
            return data;
        }
    }

    private List<Student> studentList;
    private ScoreStatistics stats;

    private final ByteArrayOutputStream outContent = new ByteArrayOutputStream();
    private final PrintStream originalOut = System.out;

    @BeforeEach
    void setUp() {
        // 1001 张三: 90, 80, 70（全及格）
        // 1002 李四: 80, 80, 80（全及格）
        // 1003 王五: 100, 90, 50（英语不及格）
        studentList = new ArrayList<>();
        studentList.add(new Student(1001, "张三", 90, 80, 70));
        studentList.add(new Student(1002, "李四", 80, 80, 80));
        studentList.add(new Student(1003, "王五", 100, 90, 50));

        stats = new ScoreStatistics(new StubStudentRepository(studentList));
        System.setOut(new PrintStream(outContent, true, StandardCharsets.UTF_8));
    }

    @AfterEach
    void tearDown() {
        System.setOut(originalOut);
        stats = null;
        studentList = null;
    }

    private String getOutput() {
        return outContent.toString(StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    // ==========================================================
    // 构造与数据源
    // ==========================================================
    @Nested
    @DisplayName("构造与数据源")
    class ConstructorTests {

        @Test
        @DisplayName("异常：repository 为 null 抛 IllegalArgumentException")
        void nullRepositoryThrows() {
            assertThrows(IllegalArgumentException.class, () -> new ScoreStatistics(null));
        }

        @Test
        @DisplayName("统计基于 repository：桩数据变化后结果随之变化")
        void statsFollowRepository() {
            double[][] before = stats.stats();
            assertEquals(90.0, before[ScoreStatistics.CHINESE][ScoreStatistics.AVG], 0.01);

            studentList.add(new Student(1004, "赵六", 50, 50, 50));
            double[][] after = stats.stats();
            assertEquals((90 + 80 + 100 + 50) / 4.0,
                    after[ScoreStatistics.CHINESE][ScoreStatistics.AVG], 0.01);
        }

        @Test
        @DisplayName("courseName：课程名规范化，兼容中文名与 1/2/3 别名")
        void courseNameMapping() {
            assertEquals("语文", ScoreStatistics.courseName("语文"));
            assertEquals("数学", ScoreStatistics.courseName("数学"));
            assertEquals("英语", ScoreStatistics.courseName("英语"));
            assertEquals("语文", ScoreStatistics.courseName("1"));
            assertEquals("数学", ScoreStatistics.courseName("math"));
            assertThrows(IllegalArgumentException.class, () -> ScoreStatistics.courseName("体育"));
            assertThrows(IllegalArgumentException.class, () -> ScoreStatistics.courseName(""));
        }
    }

    // ==========================================================
    // stats：二维数组综合统计
    // ==========================================================
    @Nested
    @DisplayName("stats 综合统计")
    class StatsTests {

        @Test
        @DisplayName("正常值：三科的平均分、最高分、最低分")
        void statsNormal() {
            double[][] result = stats.stats();
            assertEquals(3, result.length);
            assertEquals(90.0, result[ScoreStatistics.CHINESE][ScoreStatistics.AVG], 0.01);
            assertEquals(100.0, result[ScoreStatistics.CHINESE][ScoreStatistics.MAX]);
            assertEquals(80.0, result[ScoreStatistics.CHINESE][ScoreStatistics.MIN]);
            assertEquals((70 + 80 + 50) / 3.0,
                    result[ScoreStatistics.ENGLISH][ScoreStatistics.AVG], 0.01);
            assertEquals(80.0, result[ScoreStatistics.ENGLISH][ScoreStatistics.MAX]);
            assertEquals(50.0, result[ScoreStatistics.ENGLISH][ScoreStatistics.MIN]);
        }

        @Test
        @DisplayName("异常：空学生列表抛 IllegalStateException")
        void statsEmpty() {
            ScoreStatistics empty = new ScoreStatistics(new StubStudentRepository(new ArrayList<>()));
            assertThrows(IllegalStateException.class, empty::stats);
        }
    }

    // ==========================================================
    // 成绩单（从 StudentManager 迁入）
    // ==========================================================
    @Nested
    @DisplayName("成绩单排名")
    class RankingTests {

        @Test
        @DisplayName("按总分降序，同分按学号升序")
        void sortOrder() {
            // 原有三人总分都是 240；追加一名总分 300 的学生验证降序
            studentList.add(new Student(1004, "赵六", 100, 100, 100));
            List<Student> ranked = stats.getRankedStudents();

            assertEquals(4, ranked.size());
            assertEquals(1004, ranked.get(0).getId(), "赵六总分 300，排第一");
            assertEquals(1001, ranked.get(1).getId(), "总分同为 240，学号小的在前");
            assertEquals(1002, ranked.get(2).getId());
            assertEquals(1003, ranked.get(3).getId());
        }

        @Test
        @DisplayName("返回新列表，不影响仓储中的原始顺序")
        void doesNotAffectSource() {
            stats.getRankedStudents();
            assertEquals(1001, studentList.get(0).getId());
            assertEquals(1002, studentList.get(1).getId());
        }

        @Test
        @DisplayName("空列表返回空成绩单")
        void emptyRanking() {
            ScoreStatistics empty = new ScoreStatistics(new StubStudentRepository(new ArrayList<>()));
            assertTrue(empty.getRankedStudents().isEmpty());
        }

        @Test
        @DisplayName("printRankedStudents：表头含语文/数学/英语，且排名顺序正确")
        void printRanking() {
            stats.printRankedStudents();
            String out = getOutput();

            assertTrue(out.contains("成绩单"));
            assertTrue(out.contains("排名"));
            assertTrue(out.contains("语文"));
            assertTrue(out.contains("数学"));
            assertTrue(out.contains("英语"));
            // 三人总分均为 240，按学号升序输出
            assertTrue(out.indexOf("张三") < out.indexOf("李四"));
            assertTrue(out.indexOf("李四") < out.indexOf("王五"));
        }

        @Test
        @DisplayName("printRankedStudents：空列表输出提示")
        void printEmptyRanking() {
            ScoreStatistics empty = new ScoreStatistics(new StubStudentRepository(new ArrayList<>()));
            empty.printRankedStudents();
            assertTrue(getOutput().contains("暂无学生信息，无法生成成绩单"));
        }
    }

    // ==========================================================
    // getSingleCourseScores
    // ==========================================================
    @Nested
    @DisplayName("getSingleCourseScores 方法")
    class GetSingleCourseScoresTests {

        @Test
        @DisplayName("正常值：语文成绩 Map 与插入顺序")
        void testChinese() {
            Map<String, Integer> map = stats.getSingleCourseScores("语文");
            assertEquals(3, map.size());
            assertArrayEquals(
                    new String[] { "张三(1001)", "李四(1002)", "王五(1003)" },
                    map.keySet().toArray());
            assertEquals(90, map.get("张三(1001)"));
            assertEquals(80, map.get("李四(1002)"));
            assertEquals(100, map.get("王五(1003)"));
        }

        @Test
        @DisplayName("正常值：数学、英语成绩取值正确")
        void testMathAndEnglish() {
            assertEquals(90, stats.getSingleCourseScores("数学").get("王五(1003)"));
            assertEquals(50, stats.getSingleCourseScores("英语").get("王五(1003)"));
        }

        @Test
        @DisplayName("边界值：空学生列表返回空 Map")
        void testEmptyStudents() {
            ScoreStatistics empty = new ScoreStatistics(new StubStudentRepository(new ArrayList<>()));
            Map<String, Integer> map = empty.getSingleCourseScores("语文");
            assertNotNull(map);
            assertTrue(map.isEmpty());
        }

        @ParameterizedTest
        @ValueSource(strings = { "体育", "", "0", "4" })
        @DisplayName("异常值：非法课程名抛出 IllegalArgumentException")
        void testInvalidCourseName(String courseName) {
            assertThrows(IllegalArgumentException.class, () -> stats.getSingleCourseScores(courseName));
        }
    }

    // ==========================================================
    // calculateStats
    // ==========================================================
    @Nested
    @DisplayName("calculateStats 方法")
    class CalculateStatsTests {

        @Test
        @DisplayName("正常值：英语统计平均/最高/最低/及格率")
        void testNormalStats() {
            double[] res = stats.calculateStats(stats.getSingleCourseScores("英语"));

            assertEquals(66.67, res[ScoreStatistics.STAT_AVG], 0.01);
            assertEquals(80, res[ScoreStatistics.STAT_MAX]);
            assertEquals(50, res[ScoreStatistics.STAT_MIN]);
            assertEquals(66.67, res[ScoreStatistics.STAT_PASS_RATE], 0.01);
        }

        @Test
        @DisplayName("边界值：全 100 与全 0")
        void testBoundaryStats() {
            Map<String, Integer> full = new HashMap<>();
            full.put("A", 100);
            full.put("B", 100);
            assertArrayEquals(new double[] { 100.0, 100.0, 100.0, 100.0 },
                    stats.calculateStats(full));

            Map<String, Integer> zero = new HashMap<>();
            zero.put("A", 0);
            zero.put("B", 0);
            assertArrayEquals(new double[] { 0.0, 0.0, 0.0, 0.0 },
                    stats.calculateStats(zero));
        }

        @Test
        @DisplayName("边界值：60 算及格，59 不算")
        void testPassRateBoundary() {
            Map<String, Integer> map = new HashMap<>();
            map.put("Pass", 60);
            map.put("Fail", 59);
            assertEquals(50.0, stats.calculateStats(map)[ScoreStatistics.STAT_PASS_RATE]);
        }

        @Test
        @DisplayName("异常值：null 抛 IllegalArgumentException，空 Map 抛 IllegalStateException")
        void testInvalidMaps() {
            assertThrows(IllegalArgumentException.class, () -> stats.calculateStats(null));
            assertThrows(IllegalStateException.class,
                    () -> stats.calculateStats(Collections.emptyMap()));
        }
    }

    // ==========================================================
    // calculateGradeDistribution
    // ==========================================================
    @Nested
    @DisplayName("calculateGradeDistribution 方法")
    class GradeDistributionTests {

        @Test
        @DisplayName("正常值：覆盖全部等级")
        void testAllGrades() {
            Map<String, Integer> map = new HashMap<>();
            map.put("优秀", 95);
            map.put("优秀2", 90);
            map.put("良好", 85);
            map.put("中等", 75);
            map.put("及格", 65);
            map.put("不及格", 55);

            int[] dist = stats.calculateGradeDistribution(map);
            assertEquals(2, dist[ScoreStatistics.GRADE_EXCELLENT]);
            assertEquals(1, dist[ScoreStatistics.GRADE_GOOD]);
            assertEquals(1, dist[ScoreStatistics.GRADE_AVERAGE]);
            assertEquals(1, dist[ScoreStatistics.GRADE_PASS]);
            assertEquals(1, dist[ScoreStatistics.GRADE_FAIL]);
        }

        @Test
        @DisplayName("边界值：90/89/80/79/70/69/60/59/0 的归类")
        void testGradeBoundaries() {
            Map<String, Integer> map = new HashMap<>();
            map.put("90", 90);
            map.put("89", 89);
            map.put("80", 80);
            map.put("79", 79);
            map.put("70", 70);
            map.put("69", 69);
            map.put("60", 60);
            map.put("59", 59);
            map.put("0", 0);

            int[] dist = stats.calculateGradeDistribution(map);
            assertEquals(1, dist[ScoreStatistics.GRADE_EXCELLENT]);
            assertEquals(2, dist[ScoreStatistics.GRADE_GOOD]);
            assertEquals(2, dist[ScoreStatistics.GRADE_AVERAGE]);
            assertEquals(2, dist[ScoreStatistics.GRADE_PASS]);
            assertEquals(2, dist[ScoreStatistics.GRADE_FAIL]);
        }

        @Test
        @DisplayName("异常值：null 与空 Map")
        void testInvalidMaps() {
            assertThrows(IllegalArgumentException.class,
                    () -> stats.calculateGradeDistribution(null));
            assertThrows(IllegalStateException.class,
                    () -> stats.calculateGradeDistribution(Collections.emptyMap()));
        }
    }

    // ==========================================================
    // printCourseReport
    // ==========================================================
    @Nested
    @DisplayName("printCourseReport 方法")
    class PrintCourseReportTests {

        @Test
        @DisplayName("正常值：英语报告含降序排名、统计信息、等级分布")
        void testPrintNormal() {
            stats.printCourseReport("英语");
            String out = getOutput();

            assertTrue(out.contains("英语成绩报告"));
            assertTrue(out.indexOf("李四(1002)") < out.indexOf("张三(1001)"));
            assertTrue(out.indexOf("张三(1001)") < out.indexOf("王五(1003)"));
            assertTrue(out.contains("平均分: 66.67"));
            assertTrue(out.contains("最高分: 80"));
            assertTrue(out.contains("最低分: 50"));
            assertTrue(out.contains("及格率: 66.67%"));
            assertTrue(out.contains("不及格(<60) : 1 人"));
        }

        @Test
        @DisplayName("边界值：空学生列表输出提示")
        void testPrintEmptyStudents() {
            ScoreStatistics empty = new ScoreStatistics(new StubStudentRepository(new ArrayList<>()));
            empty.printCourseReport("语文");
            assertTrue(getOutput().contains("暂无学生数据，无法生成课程报告"));
        }

        @ParameterizedTest
        @ValueSource(strings = { "体育", "", "0", "4" })
        @DisplayName("异常值：非法课程名抛出 IllegalArgumentException")
        void testPrintInvalidCourse(String courseName) {
            assertThrows(IllegalArgumentException.class, () -> stats.printCourseReport(courseName));
        }
    }

    // ==========================================================
    // 导出及格学生：制表符分隔、无表头
    // ==========================================================
    @Nested
    @DisplayName("exportPassingStudents 方法")
    class ExportTests {

        @Test
        @DisplayName("筛选三科均及格的学生，并按新格式写入 passing.csv")
        void testExportFormat(@TempDir Path tempDir) throws IOException {
            Path outputFile = tempDir.resolve("passing.csv");

            stats.exportPassingStudents(outputFile.toString());

            assertTrue(Files.exists(outputFile));
            List<String> lines = Files.readAllLines(outputFile, StandardCharsets.UTF_8);
            assertArrayEquals(new String[] {
                    "1001\t张三\t90\t80\t70",
                    "1002\t李四\t80\t80\t80"
            }, lines.toArray(String[]::new));
            assertFalse(lines.stream().anyMatch(line -> line.contains("王五")), "英语不及格的学生不应导出");
            assertFalse(lines.get(0).contains(","), "不应使用逗号分隔");
        }

        @Test
        @DisplayName("边界值：没有及格学生时不生成文件")
        void testNoPassingStudents(@TempDir Path tempDir) {
            ScoreStatistics failing = new ScoreStatistics(new StubStudentRepository(
                    List.of(new Student(1001, "张三", 0, 0, 0))));
            Path outputFile = tempDir.resolve("passing.csv");

            failing.exportPassingStudents(outputFile.toString());

            assertFalse(Files.exists(outputFile));
            assertTrue(getOutput().contains("暂无及格学生，未生成文件"));
        }

        @Test
        @DisplayName("导出文件可被 FileStudentRepository 读回")
        void testExportRoundTrip(@TempDir Path tempDir) throws IOException {
            Path outputFile = tempDir.resolve("passing.csv");
            stats.exportPassingStudents(outputFile.toString());

            List<Student> loaded = new FileStudentRepository(outputFile.toString()).readAll();
            assertEquals(2, loaded.size());
            assertEquals("李四", loaded.get(1).getName());
        }

        @Test
        @DisplayName("异常：空白路径抛 IllegalArgumentException，非法路径抛 RuntimeException")
        void testInvalidPaths(@TempDir Path tempDir) {
            assertThrows(IllegalArgumentException.class, () -> stats.exportPassingStudents("  "));
            assertThrows(RuntimeException.class, () -> stats.exportPassingStudents(tempDir.toString()));
        }
    }

    // ==========================================================
    // 文件格式：FileStudentRepository 的读写约定
    // ==========================================================
    @Nested
    @DisplayName("文件格式（FileStudentRepository）")
    class FileFormatTests {

        @Test
        @DisplayName("formatLine / parseLine 互为逆操作")
        void formatAndParse() {
            Student s = new Student(2021150001, "张三", 90, 85, 78);
            String line = FileStudentRepository.formatLine(s);

            assertEquals("2021150001\t张三\t90\t85\t78", line);
            assertEquals(s, FileStudentRepository.parseLine(line));
            assertEquals(85, FileStudentRepository.parseLine(line).getMath());
        }

        @Test
        @DisplayName("parseLine：格式错误、非数字、成绩越界时返回 null")
        void parseInvalidLines() {
            assertNull(FileStudentRepository.parseLine("1001,张三,90,80,70")); // 逗号分隔
            assertNull(FileStudentRepository.parseLine("1001\t张三\t90\t80")); // 字段不足
            assertNull(FileStudentRepository.parseLine("1001\t张三\tA\t80\t70")); // 非数字
            assertNull(FileStudentRepository.parseLine("1001\t张三\t101\t80\t70")); // 越界
            assertNull(FileStudentRepository.parseLine(""));
        }

        @Test
        @DisplayName("readAll：跳过格式错误行与空行，保留合法行")
        void readAllSkipsBadLines(@TempDir Path tempDir) throws IOException {
            Path file = tempDir.resolve("students.csv");
            Files.writeString(file,
                    "1001\t张三\t90\t80\t70\n"
                            + "\n"
                            + "bad,line,with,commas\n"
                            + "1002\t李四\t80\t80\t80\n",
                    StandardCharsets.UTF_8);

            List<Student> students = new FileStudentRepository(file.toString()).readAll();
            assertEquals(2, students.size());
            assertEquals("张三", students.get(0).getName());
            assertEquals("李四", students.get(1).getName());
            assertTrue(getOutput().contains("跳过格式错误行"));
        }

        @Test
        @DisplayName("文件不存在时返回空列表并给出警告")
        void readAllMissingFile(@TempDir Path tempDir) {
            Path missing = tempDir.resolve("students.csv");
            assertTrue(new FileStudentRepository(missing.toString()).readAll().isEmpty());
            assertTrue(getOutput().contains("警告：文件不存在"));
        }
    }
}
