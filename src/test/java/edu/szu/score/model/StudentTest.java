/*
W8-I
为Student类编写JUnit测试，覆盖所有方法。灵活运用@BeforeEach, @AfterEach等注解。覆盖正常值、边界值、异常行为（如果有）
 */
package edu.szu.score.model;

import org.junit.jupiter.api.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Student 类单元测试
 *
 * <p>
 * 覆盖范围：构造方法、getter、setter、getTotal、getAverage、
 * toString、equals、hashCode；每组都包含正常值、边界值、异常行为。
 * </p>
 *
 * <p>
 * 用 @Nested 按“被测方法”分组，用 @BeforeEach/@AfterEach 统一
 * 创建与清理测试对象，并借助 @AfterEach 做“成绩始终在合法区间”的
 * 不变式检查。
 * </p>
 */
@DisplayName("Student 类测试")
class StudentTest {

    private static final int VALID_ID = 2021150001;
    private static final String VALID_NAME = "张三";
    private static final int VALID_CHINESE = 90;
    private static final int VALID_MATH = 85;
    private static final int VALID_ENGLISH = 78;
    private static final int VALID_TOTAL = VALID_CHINESE + VALID_MATH + VALID_ENGLISH; // 253

    private Student student;

    @BeforeEach
    void setUp() {
        student = new Student(VALID_ID, VALID_NAME, VALID_CHINESE, VALID_MATH, VALID_ENGLISH);
        System.out.println("[BeforeEach] 创建测试对象: " + student);
    }

    @AfterEach
    void tearDown() {
        // Student 无外部资源（无文件/网络/DB 句柄），这里做两件事：
        // 1) 不变式检查：任何测试结束后，成绩必须仍在 [0, 100]
        // （异常测试中 setter 抛异常但原值不变，所以这里依然成立）
        // 2) 释放引用，帮助 GC
        assertAll(
                () -> assertTrue(isInRange(student.getChinese()), "语文越界"),
                () -> assertTrue(isInRange(student.getMath()), "数学越界"),
                () -> assertTrue(isInRange(student.getEnglish()), "英语越界"));
        student = null;
        System.out.println("[AfterEach] 清理完毕\n");
    }

    private static boolean isInRange(int score) {
        return score >= Student.MIN_SCORE && score <= Student.MAX_SCORE;
    }

    // ==========================================================
    // 构造方法
    // ==========================================================
    @Nested
    @DisplayName("构造方法")
    class ConstructorTests {

        @Test
        @DisplayName("正常值：字段被正确赋值")
        void constructorWithNormalValues() {
            Student s = new Student(1, "李四", 60, 70, 80);
            assertAll(
                    () -> assertEquals(1, s.getId()),
                    () -> assertEquals("李四", s.getName()),
                    () -> assertEquals(60, s.getChinese()),
                    () -> assertEquals(70, s.getMath()),
                    () -> assertEquals(80, s.getEnglish()));
        }

        @Test
        @DisplayName("边界值：0 与 100 均合法")
        void constructorWithBoundaryValues() {
            assertAll(
                    () -> assertDoesNotThrow(() -> new Student(1, "全0", 0, 0, 0)),
                    () -> assertDoesNotThrow(() -> new Student(2, "全100", 100, 100, 100)),
                    () -> assertDoesNotThrow(() -> new Student(3, "混合", 0, 50, 100)));
        }

        @Test
        @DisplayName("异常：成绩为 -1 抛 IllegalArgumentException，异常信息含科目名与非法值")
        void constructorWithNegativeScore() {
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> new Student(1, "x", -1, 60, 60));
            assertTrue(ex.getMessage().contains("语文"));
            assertTrue(ex.getMessage().contains("-1"));

            ex = assertThrows(IllegalArgumentException.class, () -> new Student(1, "x", 60, -1, 60));
            assertTrue(ex.getMessage().contains("数学"));
            ex = assertThrows(IllegalArgumentException.class, () -> new Student(1, "x", 60, 60, -1));
            assertTrue(ex.getMessage().contains("英语"));
        }

        @Test
        @DisplayName("异常：成绩为 101 抛 IllegalArgumentException")
        void constructorWithOverMaxScore() {
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> new Student(1, "x", 101, 60, 60));
            assertTrue(ex.getMessage().contains("101"));

            assertThrows(IllegalArgumentException.class, () -> new Student(1, "x", 60, 101, 60));
            assertThrows(IllegalArgumentException.class, () -> new Student(1, "x", 60, 60, 101));
        }

        @Test
        @DisplayName("异常：Integer.MIN_VALUE / MAX_VALUE 这类极端值也抛")
        void constructorWithExtremeValues() {
            assertThrows(IllegalArgumentException.class,
                    () -> new Student(1, "x", Integer.MIN_VALUE, 60, 60));
            assertThrows(IllegalArgumentException.class,
                    () -> new Student(1, "x", Integer.MAX_VALUE, 60, 60));
        }
    }

    // ==========================================================
    // getter
    // ==========================================================
    @Nested
    @DisplayName("getter 方法")
    class GetterTests {

        @Test
        @DisplayName("getId / getName 返回构造时的值")
        void idAndNameGetters() {
            assertEquals(VALID_ID, student.getId());
            assertEquals(VALID_NAME, student.getName());
        }

        @Test
        @DisplayName("三门课 getter 返回构造时的值")
        void scoreGetters() {
            assertAll(
                    () -> assertEquals(VALID_CHINESE, student.getChinese()),
                    () -> assertEquals(VALID_MATH, student.getMath()),
                    () -> assertEquals(VALID_ENGLISH, student.getEnglish()));
        }
    }

    // ==========================================================
    // setter
    // ==========================================================
    @Nested
    @DisplayName("setter 方法")
    class SetterTests {

        @Test
        @DisplayName("正常值：setter 更新成功")
        void setterWithNormalValues() {
            student.setChinese(50);
            student.setMath(60);
            student.setEnglish(70);
            assertAll(
                    () -> assertEquals(50, student.getChinese()),
                    () -> assertEquals(60, student.getMath()),
                    () -> assertEquals(70, student.getEnglish()));
        }

        @Test
        @DisplayName("边界值：0 与 100 都能设置")
        void setterWithBoundaryValues() {
            assertDoesNotThrow(() -> student.setChinese(Student.MIN_SCORE));
            assertEquals(0, student.getChinese());

            assertDoesNotThrow(() -> student.setChinese(Student.MAX_SCORE));
            assertEquals(100, student.getChinese());

            assertDoesNotThrow(() -> student.setMath(0));
            assertEquals(0, student.getMath());

            assertDoesNotThrow(() -> student.setEnglish(100));
            assertEquals(100, student.getEnglish());
        }

        @Test
        @DisplayName("异常：语文越界抛异常且原值不变")
        void setterChineseOutOfRange() {
            int original = student.getChinese();
            assertThrows(IllegalArgumentException.class, () -> student.setChinese(-1));
            assertThrows(IllegalArgumentException.class, () -> student.setChinese(101));
            assertEquals(original, student.getChinese(), "异常抛出后原值不应被修改");
        }

        @Test
        @DisplayName("异常：数学越界抛异常且原值不变")
        void setterMathOutOfRange() {
            int original = student.getMath();
            assertThrows(IllegalArgumentException.class, () -> student.setMath(-1));
            assertThrows(IllegalArgumentException.class, () -> student.setMath(101));
            assertEquals(original, student.getMath());
        }

        @Test
        @DisplayName("异常：英语越界抛异常且原值不变")
        void setterEnglishOutOfRange() {
            int original = student.getEnglish();
            assertThrows(IllegalArgumentException.class, () -> student.setEnglish(-1));
            assertThrows(IllegalArgumentException.class, () -> student.setEnglish(101));
            assertEquals(original, student.getEnglish());
        }
    }

    // ==========================================================
    // getTotal
    // ==========================================================
    @Nested
    @DisplayName("getTotal")
    class TotalTests {

        @Test
        @DisplayName("正常值：三门课求和")
        void totalWithNormalValues() {
            assertEquals(VALID_TOTAL, student.getTotal()); // 90+85+78 = 253
        }

        @Test
        @DisplayName("边界值：全 0 与全 100")
        void totalWithBoundaryValues() {
            assertEquals(0, new Student(1, "a", 0, 0, 0).getTotal());
            assertEquals(300, new Student(2, "b", 100, 100, 100).getTotal());
        }

        @Test
        @DisplayName("setter 修改后总分同步变化")
        void totalAfterSetter() {
            student.setChinese(100);
            assertEquals(100 + VALID_MATH + VALID_ENGLISH, student.getTotal());
        }
    }

    // ==========================================================
    // getAverage
    // ==========================================================
    @Nested
    @DisplayName("getAverage")
    class AverageTests {

        @Test
        @DisplayName("正常值：253/3 ≈ 84.333...（用 delta 比较浮点）")
        void averageWithNormalValues() {
            assertEquals(VALID_TOTAL / 3.0, student.getAverage(), 1e-9);
        }

        @Test
        @DisplayName("边界值：全 0 平均 0，全 100 平均 100")
        void averageWithBoundaryValues() {
            assertEquals(0.0, new Student(1, "a", 0, 0, 0).getAverage(), 1e-9);
            assertEquals(100.0, new Student(2, "b", 100, 100, 100).getAverage(), 1e-9);
        }

        @Test
        @DisplayName("无限小数场景也用 delta 比较")
        void averageWithRepeatingDecimal() {
            // 1+2+2 = 5, 5/3 = 1.666...
            assertEquals(5 / 3.0, new Student(1, "a", 1, 2, 2).getAverage(), 1e-9);
            assertEquals(1.0, new Student(2, "b", 1, 1, 1).getAverage(), 1e-9);
        }
    }

    // ==========================================================
    // toString
    // ==========================================================
    @Nested
    @DisplayName("toString")
    class ToStringTests {

        @Test
        @DisplayName("包含学号、姓名、三门成绩、总分、平均分")
        void toStringContainsAllFields() {
            String s = student.toString();
            assertAll(
                    () -> assertTrue(s.contains(String.valueOf(VALID_ID))),
                    () -> assertTrue(s.contains(VALID_NAME)),
                    () -> assertTrue(s.contains(String.valueOf(VALID_CHINESE))),
                    () -> assertTrue(s.contains(String.valueOf(VALID_MATH))),
                    () -> assertTrue(s.contains(String.valueOf(VALID_ENGLISH))),
                    () -> assertTrue(s.contains(String.valueOf(VALID_TOTAL))),
                    () -> assertTrue(s.contains("84.33")));
        }

        @Test
        @DisplayName("平均分保留两位小数")
        void toStringFormatsAverage() {
            Student s = new Student(1, "x", 100, 100, 100);
            assertTrue(s.toString().contains("100.00"));
        }
    }

    // ==========================================================
    // equals
    // ==========================================================
    @Nested
    @DisplayName("equals")
    class EqualsTests {

        @Test
        @DisplayName("自反性：x.equals(x) 为 true")
        void reflexive() {
            assertTrue(student.equals(student));
        }

        @Test
        @DisplayName("相同 id 视为相等，与姓名、成绩无关")
        void sameIdEquals() {
            Student other = new Student(VALID_ID, "另一个人", 0, 0, 0);
            assertTrue(student.equals(other));
            assertTrue(other.equals(student), "equals 应满足对称性");
        }

        @Test
        @DisplayName("不同 id 不相等")
        void differentIdNotEquals() {
            Student other = new Student(VALID_ID + 1, VALID_NAME, VALID_CHINESE, VALID_MATH, VALID_ENGLISH);
            assertFalse(student.equals(other));
        }

        @Test
        @DisplayName("与 null 比较返回 false")
        void notEqualsNull() {
            assertFalse(student.equals(null));
        }

        @Test
        @DisplayName("与其他类型比较返回 false")
        void notEqualsOtherType() {
            assertFalse(student.equals("2021150001"));
            assertFalse(student.equals(2021150001));
        }
    }

    // ==========================================================
    // hashCode
    // ==========================================================
    @Nested
    @DisplayName("hashCode")
    class HashCodeTests {

        @Test
        @DisplayName("equals 的两个对象 hashCode 必须相等")
        void equalObjectsHaveEqualHashCode() {
            Student other = new Student(VALID_ID, "另一个名字", 10, 20, 30);
            assertEquals(student, other);
            assertEquals(student.hashCode(), other.hashCode());
        }

        @Test
        @DisplayName("同一对象多次调用 hashCode 稳定")
        void stableHashCode() {
            int h1 = student.hashCode();
            int h2 = student.hashCode();
            assertEquals(h1, h2);
        }

        @Test
        @DisplayName("不同 id 的 hashCode 不同（本项目实现如此，非 JLS 强制）")
        void differentIdDifferentHashCode() {
            Student other = new Student(VALID_ID + 1, VALID_NAME, VALID_CHINESE, VALID_MATH, VALID_ENGLISH);
            assertNotEquals(student.hashCode(), other.hashCode());
        }
    }
}
