/*
W6-II
定义StudentManager类，用 ArrayList<Student>存储学生信息，实现：
- add：传入Student对象，将其添加到列表
- removeById：找不到该学号时返回 false，不要抛异常；只删除第一个匹配项
- updateScore：找不到该学号时返回 false，不要抛异常；设置的分数超出范围时传递抛出的异常
- findById：返回学生对象引用，找不到该学号时返回空
- listAll：打印所有学生信息

W6-IV-i
为StudentManager添加2个方法：
1. 接受命令行输入 add / remove（ById） / update（Score） / find（ById） / list（All）和它们各自所需的参数，switch选择并调用相应方法。非法输入打印提示让用户重输而不抛出异常
2.命令行菜单，do-while 循环

W6-IV-ii
改进add()和handleAdd()：检查学生是否已经存在，如果不存在，正常添加；如果存在，输出提示进行二次确认是否更改

Exp2-I
为StudentManager增加2个方法：
1. 汇总每个学生的所有课程成绩——按总分降序排列；总分相同时，按学号升序。返回成绩单（一个列表）
2. 调用方法1获取成绩单并输出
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
import java.util.Collections;
import java.util.List;

/**
 * 学生信息管理：基于 ArrayList 的增删改查，数据由 StudentRepository 提供，
 * 并可将当前数据写回文件。成绩单/统计功能已迁入 {@link ScoreStatistics}。
 */
public class StudentManager {

    /** 默认数据文件名 */
    public static final String DEFAULT_FILE_PATH = "students.csv";

    private final StudentRepository repository;
    private final List<Student> students;

    /** 默认构造方法：通过 StudentRepository 从 students.csv 读取数据 */
    public StudentManager() {
        this(DEFAULT_FILE_PATH);
    }

    /** 从指定文件读取数据 */
    public StudentManager(String filePath) {
        this(new FileStudentRepository(filePath));
    }

    /** 从任意仓储读取数据（便于测试时注入桩） */
    public StudentManager(StudentRepository repository) {
        if (repository == null) {
            throw new IllegalArgumentException("StudentRepository 不能为 null");
        }
        this.repository = repository;
        this.students = new ArrayList<>(repository.readAll());
    }

    /** 返回只读的学生列表视图（防止外部直接 add/remove 破坏内部状态） */
    public List<Student> getAll() {
        return Collections.unmodifiableList(students);
    }

    /**
     * 从构造时注入的仓储重新读取数据，替换当前内存中的学生列表。
     * 适用于数据源（如 students.csv）在程序外部被修改后需要同步的场景。
     */
    public void reload() {
        students.clear();
        students.addAll(repository.readAll());
    }

    // ==================== 增 ====================

    /**
     * 添加学生；学号已存在时不添加并返回 false。
     *
     * @throws IllegalArgumentException student 为 null 时抛出
     */
    public boolean add(Student student) {
        if (student == null) {
            throw new IllegalArgumentException("待添加的学生不能为 null");
        }
        if (findById(student.getId()) != null) {
            return false;
        }
        students.add(student);
        return true;
    }

    // ==================== 删 ====================

    /** 按学号删除学生，只删除第一个匹配项；找不到返回 false，不抛异常 */
    public boolean removeById(int id) {
        for (int i = 0; i < students.size(); i++) {
            if (students.get(i).getId() == id) {
                students.remove(i);
                return true;
            }
        }
        return false;
    }

    // ==================== 改 ====================

    /**
     * 更新指定一门课的成绩（courseName：语文 / 数学 / 英语，兼容 1/2/3 写法）。
     *
     * @throws IllegalArgumentException 分数越界或课程名非法时抛出
     */
    public boolean updateScore(int id, String courseName, int score) {
        Student student = findById(id);
        if (student == null) {
            return false;
        }
        switch (ScoreStatistics.courseName(courseName)) {
            case "语文" -> student.setChinese(score); // 越界时 setter 抛异常，向上传播
            case "数学" -> student.setMath(score);
            case "英语" -> student.setEnglish(score);
            default -> throw new IllegalArgumentException("课程名只能是 语文/数学/英语，当前：" + courseName);
        }
        return true;
    }

    /** 一次性更新三科成绩（原子更新：全部合法才赋值） */
    public boolean updateScore(int id, int chinese, int math, int english) {
        Student student = findById(id);
        if (student == null) {
            return false;
        }
        // 先全部校验，避免“第一门已改、第二门抛异常”的半更新状态
        validateScore(chinese, "语文");
        validateScore(math, "数学");
        validateScore(english, "英语");
        student.setChinese(chinese);
        student.setMath(math);
        student.setEnglish(english);
        return true;
    }

    /** 校验分数区间，越界抛 IllegalArgumentException（与 Student 内部校验语义一致） */
    private static void validateScore(int score, String subjectName) {
        if (score < Student.MIN_SCORE || score > Student.MAX_SCORE) {
            throw new IllegalArgumentException(
                    subjectName + " 成绩必须在 " + Student.MIN_SCORE + "~" + Student.MAX_SCORE
                            + " 之间，当前值：" + score);
        }
    }

    // ==================== 查 ====================

    /** 按学号查找学生，返回列表中的对象引用；找不到返回 null */
    public Student findById(int id) {
        for (Student s : students) {
            if (s.getId() == id) {
                return s;
            }
        }
        return null;
    }

    // ==================== 打印 ====================

    /** 打印所有学生信息；列表为空时给出提示 */
    public void listAll() {
        if (students.isEmpty()) {
            System.out.println("（暂无学生信息）");
            return;
        }
        for (Student s : students) {
            System.out.println(s);
        }
    }

    // ==================== 写入文件 ====================

    /** 把当前全部学生写入默认的 students.csv */
    public void writeToFile() {
        writeToFile(DEFAULT_FILE_PATH);
    }

    /**
     * 把当前全部学生写入指定文件。
     * 每行格式：学号\t姓名\t语文成绩\t数学成绩\t英语成绩（无表头，UTF-8）。
     */
    public void writeToFile(String filePath) {
        if (filePath == null || filePath.isBlank()) {
            throw new IllegalArgumentException("文件路径不能为空");
        }
        Path path = Path.of(filePath);
        try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            for (Student s : students) {
                writer.write(FileStudentRepository.formatLine(s));
                writer.newLine();
            }
        } catch (IOException e) {
            throw new RuntimeException("写入学生文件失败: " + filePath, e);
        }
    }
}
