/*
Exp2-II
生成StudentManager的单元测试，覆盖所有方法。覆盖正常值、边界值、异常行为（如果有）。运用@BeforeEach, @AfterEach等注解
 */

package edu.szu.score.service;

import edu.szu.score.model.Student;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.util.List;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.*;

/**
 * StudentManager 类单元测试
 *
 * <p>
 * 使用 @BeforeEach 准备测试数据，@AfterEach 恢复 System.out 防止污染其他测试。
 * 打印方法（listAll, printRankedStudents）以及 handleCommand 通过重定向 System.out 来验证输出内容。
 * </p>
 */
@DisplayName("StudentManager 类测试")
class StudentManagerTest {

    private StudentManager manager;
    private Student s1; // 1001, 张三, 90, 80, 70 (总分 240)
    private Student s2; // 1002, 李四, 80, 80, 80 (总分 240)
    private Student s3; // 1003, 王五, 100, 90, 80 (总分 270)

    // 用于捕获控制台输出
    private final ByteArrayOutputStream outContent = new ByteArrayOutputStream();
    private final PrintStream originalOut = System.out;

    @BeforeEach
    void setUp() {
        manager = new StudentManager();
        s1 = new Student(1001, "张三", 90, 80, 70);
        s2 = new Student(1002, "李四", 80, 80, 80);
        s3 = new Student(1003, "王五", 100, 90, 80);

        // 重定向 System.out 以便断言打印结果
        System.setOut(new PrintStream(outContent));
    }

    @AfterEach
    void tearDown() {
        // 恢复标准输出流
        System.setOut(originalOut);
        manager = null;
    }

    /** 辅助方法：获取本次测试的控制台输出内容 */
    private String getOutput() {
        return outContent.toString().replace("\r\n", "\n"); // 兼容 Windows 换行符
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
        @DisplayName("重复学号：添加失败，返回 false")
        void addDuplicateId() {
            manager.add(s1);
            Student duplicate = new Student(1001, "张三-克隆", 60, 60, 60);

            assertFalse(manager.add(duplicate));
            assertEquals(1, manager.getAll().size(), "列表长度不应增加");
            assertEquals("张三", manager.findById(1001).getName(), "原记录不应被覆盖");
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

        @Test
        @DisplayName("单科：正常更新成绩")
        void updateSingleNormal() {
            assertTrue(manager.updateScore(1001, 1, 95));
            assertEquals(95, manager.findById(1001).getCourse1());
        }

        @Test
        @DisplayName("单科：找不到学号返回 false")
        void updateSingleNotFound() {
            assertFalse(manager.updateScore(9999, 1, 95));
        }

        @ParameterizedTest
        @ValueSource(ints = { -1, 101 }) // 边界外
        @DisplayName("单科：成绩越界抛 IllegalArgumentException 并传播")
        void updateSingleOutOfRange(int score) {
            assertThrows(IllegalArgumentException.class, () -> manager.updateScore(1001, 1, score));
        }

        @Test
        @DisplayName("单科：非法课程号抛 IllegalArgumentException")
        void updateSingleInvalidCourse() {
            assertThrows(IllegalArgumentException.class, () -> manager.updateScore(1001, 4, 90));
        }

        @Test
        @DisplayName("三科：正常原子更新")
        void updateAllNormal() {
            assertTrue(manager.updateScore(1001, 60, 70, 80));
            Student s = manager.findById(1001);
            assertAll(
                    () -> assertEquals(60, s.getCourse1()),
                    () -> assertEquals(70, s.getCourse2()),
                    () -> assertEquals(80, s.getCourse3()));
        }

        @Test
        @DisplayName("三科：越界抛异常，且保证原子性（原成绩不被部分修改）")
        void updateAllOutOfRangeAtomicity() {
            // s1 原成绩 90, 80, 70
            // 尝试更新为 100, 101, 100，第二科越界
            assertThrows(IllegalArgumentException.class,
                    () -> manager.updateScore(1001, 100, 101, 100));

            // 验证原子性：三科成绩都不应改变
            Student s = manager.findById(1001);
            assertAll(
                    () -> assertEquals(90, s.getCourse1(), "Course1 不应被修改"),
                    () -> assertEquals(80, s.getCourse2(), "Course2 不应被修改"),
                    () -> assertEquals(70, s.getCourse3(), "Course3 不应被修改"));
        }
    }

    // ==========================================================
    // findById 和 getAll
    // ==========================================================
    @Nested
    @DisplayName("findById 和 getAll 方法")
    class QueryTests {

        @Test
        @DisplayName("findById：找到返回引用，修改反映到列表中")
        void findExisting() {
            manager.add(s1);
            Student found = manager.findById(1001);
            assertNotNull(found);
            assertEquals("张三", found.getName());

            found.setCourse1(100); // 修改引用
            assertEquals(100, manager.getAll().get(0).getCourse1());
        }

        @Test
        @DisplayName("findById：找不到返回 null")
        void findNonExisting() {
            assertNull(manager.findById(8888));
        }

        @Test
        @DisplayName("getAll：返回只读视图，尝试修改抛 UnsupportedOperationException")
        void getAllIsUnmodifiable() {
            manager.add(s1);
            List<Student> list = manager.getAll();
            assertEquals(1, list.size());
            assertThrows(UnsupportedOperationException.class, () -> list.add(s2));
            assertThrows(UnsupportedOperationException.class, () -> list.clear());
        }
    }

    // ==========================================================
    // getRankedStudents
    // ==========================================================
    @Nested
    @DisplayName("getRankedStudents 方法")
    class RankingTests {

        @Test
        @DisplayName("总分降序，总分相同学号升序")
        void sortOrder() {
            // s1: 240分 (1001), s2: 240分 (1002), s3: 270分 (1003)
            manager.add(s2);
            manager.add(s1);
            manager.add(s3);

            List<Student> ranked = manager.getRankedStudents();

            // 期望顺序: s3(1003, 270) -> s1(1001, 240) -> s2(1002, 240)
            assertEquals(3, ranked.size());
            assertEquals(1003, ranked.get(0).getId(), "第一名应是总分最高的 1003");
            assertEquals(1001, ranked.get(1).getId(), "同分时学号小的 1001 排在前面");
            assertEquals(1002, ranked.get(2).getId(), "同分时学号大的 1002 排在后面");
        }

        @Test
        @DisplayName("返回的是副本，不影响原列表顺序")
        void doesNotAffectOriginalList() {
            manager.add(s2);
            manager.add(s1);
            manager.getRankedStudents(); // 获取排序结果

            // 原列表应保持插入顺序: s2(1002) 在前, s1(1001) 在后
            assertEquals(1002, manager.getAll().get(0).getId());
            assertEquals(1001, manager.getAll().get(1).getId());
        }
    }

    // ==========================================================
    // 打印方法测试
    // ==========================================================
    @Nested
    @DisplayName("打印相关方法")
    class PrintTests {

        @Test
        @DisplayName("listAll：空列表打印提示，有数据打印学生信息")
        void testListAll() {
            manager.listAll();
            assertTrue(getOutput().contains("暂无学生信息"));

            outContent.reset(); // 清空输出
            manager.add(s1);
            manager.listAll();
            assertTrue(getOutput().contains("张三"));
            assertTrue(getOutput().contains("1001"));
        }

        @Test
        @DisplayName("printRankedStudents：空列表打印提示，有数据打印成绩单表头")
        void testPrintRankedStudents() {
            manager.printRankedStudents();
            assertTrue(getOutput().contains("暂无学生信息"));

            outContent.reset();
            manager.add(s1);
            manager.printRankedStudents();
            String output = getOutput();
            assertTrue(output.contains("成绩单"));
            assertTrue(output.contains("排名"));
            assertTrue(output.contains("张三"));
        }
    }

    // ==========================================================
    // handleCommand (命令行解析)
    // ==========================================================
    @Nested
    @DisplayName("handleCommand 方法")
    class HandleCommandTests {

        private Scanner scanner;

        @BeforeEach
        void setupScanner() {
            // 模拟用户输入，例如覆盖确认时输入 "y"
            scanner = new Scanner(new StringReader("y\n"));
        }

        @Test
        @DisplayName("add 命令：正常解析并添加")
        void cmdAddNormal() {
            manager.handleCommand("add 1001 张三 90 85 78", scanner);
            assertNotNull(manager.findById(1001));
            assertTrue(getOutput().contains("已添加学生"));
        }

        @Test
        @DisplayName("add 命令：重复学号，读取 y 后覆盖成绩")
        void cmdAddDuplicateAndConfirm() {
            manager.handleCommand("add 1001 张三 90 90 90", scanner);
            outContent.reset();

            // 第二次 add，此时 scanner 会读取到 "y"
            manager.handleCommand("add 1001 张三 100 100 100", scanner);

            assertTrue(getOutput().contains("已存在"));
            assertTrue(getOutput().contains("已更新学号 1001 的成绩"));
            assertEquals(100, manager.findById(1001).getCourse1());
        }

        @Test
        @DisplayName("add 命令：非法成绩越界被拦截，不抛异常")
        void cmdAddOutOfRange() {
            // 不抛异常
            assertDoesNotThrow(() -> manager.handleCommand("add 1002 李四 101 90 90", scanner));
            assertTrue(getOutput().contains("添加失败"));
            assertNull(manager.findById(1002));
        }

        @Test
        @DisplayName("remove 命令：正常删除与找不到")
        void cmdRemove() {
            manager.add(s1);
            manager.handleCommand("remove 1001", scanner);
            assertTrue(getOutput().contains("已删除"));
            assertNull(manager.findById(1001));

            outContent.reset();
            manager.handleCommand("remove 9999", scanner);
            assertTrue(getOutput().contains("未找到"));
        }

        @Test
        @DisplayName("update 命令：正常更新与参数越界")
        void cmdUpdate() {
            manager.add(s1);
            manager.handleCommand("update 1001 1 95", scanner);
            assertTrue(getOutput().contains("已更新"));
            assertEquals(95, manager.findById(1001).getCourse1());

            outContent.reset();
            assertDoesNotThrow(() -> manager.handleCommand("update 1001 2 105", scanner));
            assertTrue(getOutput().contains("更新失败"));
        }

        @Test
        @DisplayName("find 和 list 命令")
        void cmdFindAndList() {
            manager.add(s1);
            manager.handleCommand("find 1001", scanner);
            assertTrue(getOutput().contains("张三"));

            outContent.reset();
            manager.handleCommand("list", scanner);
            assertTrue(getOutput().contains("1001"));
        }

        @Test
        @DisplayName("report 命令")
        void cmdReport() {
            manager.add(s1);
            manager.handleCommand("report", scanner);
            assertTrue(getOutput().contains("成绩单"));
        }

        @ParameterizedTest
        @ValueSource(strings = { "", "   ", "unknown", "add 1001", "add a b c d e" })
        @DisplayName("非法输入拦截：空行、未知命令、参数缺失、类型错误")
        void cmdInvalidInputs(String input) {
            // 都不应抛出异常
            assertDoesNotThrow(() -> manager.handleCommand(input, scanner));
            String out = getOutput();
            assertTrue(out.contains("未知命令") ||
                    out.contains("用法") ||
                    out.contains("必须是整数") ||
                    out.contains("输入为空"));
        }
    }
}