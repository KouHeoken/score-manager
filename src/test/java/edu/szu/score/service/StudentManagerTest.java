/*
Exp2-II
生成StudentManager的单元测试，覆盖所有方法。覆盖正常值、边界值、异常行为（如果有）。运用@BeforeEach, @AfterEach等注解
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
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * StudentManager 类单元测试。
 * 用桩仓储隔离文件依赖；文件相关行为用 @TempDir 中的临时文件验证。
 */
@DisplayName("StudentManager 类测试")
class StudentManagerTest {

    @TempDir
    Path tempDir;

    private StudentManager manager;
    private Student s1; // 1001, 张三, 90, 80, 70（总分 240）
    private Student s2; // 1002, 李四, 80, 80, 80（总分 240）
    private Student s3; // 1003, 王五, 100, 90, 80（总分 270）

    private final ByteArrayOutputStream outContent = new ByteArrayOutputStream();
    private final PrintStream originalOut = System.out;

    /** 内存桩：替代真实文件仓储 */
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

    @BeforeEach
    void setUp() {
        s1 = new Student(1001, "张三", 90, 80, 70);
        s2 = new Student(1002, "李四", 80, 80, 80);
        s3 = new Student(1003, "王五", 100, 90, 80);
        manager = new StudentManager(new StubStudentRepository(new ArrayList<>()));
        System.setOut(new PrintStream(outContent, true, StandardCharsets.UTF_8));
    }

    @AfterEach
    void tearDown() {
        System.setOut(originalOut);
        manager = null;
    }

    private String getOutput() {
        return outContent.toString(StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    // ==========================================================
    // 构造方法：通过 StudentRepository 读取数据
    // ==========================================================
    @Nested
    @DisplayName("构造方法与数据加载")
    class ConstructorTests {

        @Test
        @DisplayName("从指定文件的仓储读取学生数据")
        void loadFromFileRepository(@TempDir Path dir) throws IOException {
            Path file = dir.resolve("students.csv");
            Files.writeString(file,
                    "1001\t张三\t90\t80\t70\n1002\t李四\t80\t80\t80\n",
                    StandardCharsets.UTF_8);

            StudentManager loaded = new StudentManager(new FileStudentRepository(file.toString()));

            assertEquals(2, loaded.getAll().size());
            assertAll(
                    () -> assertEquals("张三", loaded.findById(1001).getName()),
                    () -> assertEquals(90, loaded.findById(1001).getChinese()),
                    () -> assertEquals(80, loaded.findById(1001).getMath()),
                    () -> assertEquals(70, loaded.findById(1001).getEnglish()));
        }

        @Test
        @DisplayName("文件路径构造：与注入 FileStudentRepository 等价")
        void loadByFilePath(@TempDir Path dir) throws IOException {
            Path file = dir.resolve("students.csv");
            Files.writeString(file, "2001\t赵六\t60\t60\t60\n", StandardCharsets.UTF_8);

            StudentManager loaded = new StudentManager(file.toString());
            assertEquals(1, loaded.getAll().size());
            assertEquals(2001, loaded.getAll().get(0).getId());
        }

        @Test
        @DisplayName("文件不存在时得到空列表，不抛异常")
        void missingFileGivesEmptyList(@TempDir Path dir) {
            Path missing = dir.resolve("not-exists.csv");
            StudentManager loaded = new StudentManager(missing.toString());
            assertTrue(loaded.getAll().isEmpty());
            assertTrue(getOutput().contains("警告：文件不存在"));
        }

        @Test
        @DisplayName("reload：repository 字段用于从数据源重新读取，替换当前数据")
        void reloadFromRepository(@TempDir Path dir) throws IOException {
            Path file = dir.resolve("students.csv");
            Files.writeString(file, "1001\t张三\t90\t80\t70\n", StandardCharsets.UTF_8);
            StudentManager loaded = new StudentManager(new FileStudentRepository(file.toString()));
            assertEquals(1, loaded.getAll().size());

            // 模拟外部修改了数据源
            Files.writeString(file, "2002\t李四\t60\t60\t60\n", StandardCharsets.UTF_8);
            loaded.reload();

            assertEquals(1, loaded.getAll().size());
            assertNull(loaded.findById(1001), "旧数据应被替换");
            assertEquals("李四", loaded.findById(2002).getName());
        }

        @Test
        @DisplayName("异常：repository 为 null 抛 IllegalArgumentException")
        void nullRepositoryThrows() {
            assertThrows(IllegalArgumentException.class, () -> new StudentManager((StudentRepository) null));
        }
    }

    // ==========================================================
    // add
    // ==========================================================
    @Nested
    @DisplayName("add 方法")
    class AddTests {

        @Test
        @DisplayName("正常值：添加成功，列表长度增加")
        void addNormal() {
            assertTrue(manager.add(s1));
            assertTrue(manager.add(s2));
            assertEquals(2, manager.getAll().size());
            assertTrue(manager.getAll().contains(s1));
        }

        @Test
        @DisplayName("重复学号：添加失败，返回 false，原记录不变")
        void addDuplicateId() {
            manager.add(s1);
            Student duplicate = new Student(1001, "张三-克隆", 60, 60, 60);

            assertFalse(manager.add(duplicate));
            assertEquals(1, manager.getAll().size());
            assertEquals("张三", manager.findById(1001).getName());
        }

        @Test
        @DisplayName("异常：添加 null 抛 IllegalArgumentException")
        void addNullThrows() {
            assertThrows(IllegalArgumentException.class, () -> manager.add(null));
        }
    }

    // ==========================================================
    // removeById
    // ==========================================================
    @Nested
    @DisplayName("removeById 方法")
    class RemoveTests {

        @Test
        @DisplayName("正常值：删除存在学号，返回 true")
        void removeExisting() {
            manager.add(s1);
            manager.add(s2);
            assertTrue(manager.removeById(1001));
            assertEquals(1, manager.getAll().size());
            assertNull(manager.findById(1001));
        }

        @Test
        @DisplayName("边界值：删除不存在的学号，返回 false 不抛异常")
        void removeNonExisting() {
            manager.add(s1);
            assertFalse(manager.removeById(9999));
            assertEquals(1, manager.getAll().size());
        }
    }

    // ==========================================================
    // updateScore
    // ==========================================================
    @Nested
    @DisplayName("updateScore 方法")
    class UpdateScoreTests {

        @BeforeEach
        void addData() {
            manager.add(s1);
        }

        // 3 科成绩分别用语文、数学、英语表示
        @Test
        @DisplayName("单科：正常更新语文成绩")
        void updateSingleNormal() {
            assertTrue(manager.updateScore(1001, "语文", 95));
            assertEquals(95, manager.findById(1001).getChinese());
        }

        @ParameterizedTest
        @ValueSource(ints = { 0, 100 })
        @DisplayName("单科：边界值 0 与 100 合法")
        void updateSingleBoundary(int score) {
            assertTrue(manager.updateScore(1001, "数学", score));
            assertEquals(score, manager.findById(1001).getMath());
        }

        @Test
        @DisplayName("单科：找不到学号返回 false")
        void updateSingleNotFound() {
            assertFalse(manager.updateScore(9999, "语文", 95));
        }

        @ParameterizedTest
        @ValueSource(ints = { -1, 101 })
        @DisplayName("单科：成绩越界抛 IllegalArgumentException 并传播")
        void updateSingleOutOfRange(int score) {
            assertThrows(IllegalArgumentException.class, () -> manager.updateScore(1001, "语文", score));
        }

        @Test
        @DisplayName("单科：非法课程名抛 IllegalArgumentException")
        void updateSingleInvalidCourse() {
            assertThrows(IllegalArgumentException.class, () -> manager.updateScore(1001, "体育", 90));
        }

        @Test
        @DisplayName("三科：正常原子更新")
        void updateAllNormal() {
            assertTrue(manager.updateScore(1001, 60, 70, 80));
            Student s = manager.findById(1001);
            assertAll(
                    () -> assertEquals(60, s.getChinese()),
                    () -> assertEquals(70, s.getMath()),
                    () -> assertEquals(80, s.getEnglish()));
        }

        @Test
        @DisplayName("三科：越界抛异常，且原成绩不被部分修改")
        void updateAllOutOfRangeAtomicity() {
            // s1 原成绩 90, 80, 70；第二科越界
            assertThrows(IllegalArgumentException.class,
                    () -> manager.updateScore(1001, 100, 101, 100));

            Student s = manager.findById(1001);
            assertAll(
                    () -> assertEquals(90, s.getChinese(), "语文不应被修改"),
                    () -> assertEquals(80, s.getMath(), "数学不应被修改"),
                    () -> assertEquals(70, s.getEnglish(), "英语不应被修改"));
        }
    }

    // ==========================================================
    // findById / getAll / listAll
    // ==========================================================
    @Nested
    @DisplayName("查询与打印")
    class QueryAndPrintTests {

        @Test
        @DisplayName("findById：找到返回引用，修改反映到列表中")
        void findExisting() {
            manager.add(s1);
            Student found = manager.findById(1001);
            assertNotNull(found);
            assertEquals("张三", found.getName());

            found.setChinese(100);
            assertEquals(100, manager.getAll().get(0).getChinese());
        }

        @Test
        @DisplayName("findById：找不到返回 null")
        void findNonExisting() {
            assertNull(manager.findById(8888));
        }

        @Test
        @DisplayName("getAll：返回只读视图，修改抛 UnsupportedOperationException")
        void getAllIsUnmodifiable() {
            manager.add(s1);
            List<Student> list = manager.getAll();
            assertEquals(1, list.size());
            assertThrows(UnsupportedOperationException.class, () -> list.add(s2));
            assertThrows(UnsupportedOperationException.class, () -> list.clear());
        }

        @Test
        @DisplayName("listAll：空列表提示，有数据打印学生信息")
        void testListAll() {
            manager.listAll();
            assertTrue(getOutput().contains("暂无学生信息"));

            outContent.reset();
            manager.add(s1);
            manager.listAll();
            assertTrue(getOutput().contains("张三"));
            assertTrue(getOutput().contains("1001"));
            assertTrue(getOutput().contains("语文"));
        }
    }

    // ==========================================================
    // writeToFile：制表符分隔、无表头
    // ==========================================================
    @Nested
    @DisplayName("writeToFile 方法")
    class WriteTests {

        @Test
        @DisplayName("按 学号\\t姓名\\t语文\\t数学\\t英语 写入，无表头")
        void writeExactFormat(@TempDir Path dir) throws IOException {
            manager.add(s1);
            manager.add(s2);
            Path file = dir.resolve("students.csv");

            manager.writeToFile(file.toString());

            assertTrue(Files.exists(file));
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            assertArrayEquals(new String[] {
                    "1001\t张三\t90\t80\t70",
                    "1002\t李四\t80\t80\t80"
            }, lines.toArray(String[]::new));
            assertFalse(lines.get(0).contains(","), "不应使用逗号分隔");
        }

        @Test
        @DisplayName("写出的文件可被 FileStudentRepository 原样读回")
        void roundTrip(@TempDir Path dir) throws IOException {
            manager.add(s1);
            manager.add(s3);
            Path file = dir.resolve("students.csv");
            manager.writeToFile(file.toString());

            StudentManager loaded = new StudentManager(file.toString());
            assertEquals(2, loaded.getAll().size());
            assertEquals(100, loaded.findById(1003).getChinese());
            assertEquals(90, loaded.findById(1003).getMath());
            assertEquals(80, loaded.findById(1003).getEnglish());
        }

        @Test
        @DisplayName("边界值：空列表写出空文件")
        void writeEmpty(@TempDir Path dir) throws IOException {
            Path file = dir.resolve("students.csv");
            manager.writeToFile(file.toString());
            assertTrue(Files.exists(file));
            assertEquals(0, Files.readAllLines(file, StandardCharsets.UTF_8).size());
        }

        @Test
        @DisplayName("异常：路径为目录时抛 RuntimeException")
        void writeToInvalidPathThrows() {
            assertThrows(RuntimeException.class, () -> manager.writeToFile(tempDir.toString()));
        }

        @Test
        @DisplayName("异常：路径为 null/空白时抛 IllegalArgumentException")
        void writeToBlankPathThrows() {
            assertThrows(IllegalArgumentException.class, () -> manager.writeToFile((String) null));
            assertThrows(IllegalArgumentException.class, () -> manager.writeToFile("   "));
        }
    }
}
