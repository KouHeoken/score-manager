/*
W9-Ex
将 StudentManager 中的 runMenu() 和相关命令行操作的方法独立成一个类，隔离 StudentManager 和 ScoreStatistics ，让它们分别被 Menu 单独调用。
*/

package edu.szu.score.ui;

import edu.szu.score.model.Student;
import edu.szu.score.repository.StudentRepository;
import edu.szu.score.service.ScoreStatistics;
import edu.szu.score.service.StudentManager;

import java.util.Scanner;

/**
 * 控制台交互菜单类
 * 负责解析用户输入，协调 StudentManager 和 ScoreStatistics
 */
public class Menu {

    private final StudentManager manager;
    private final Scanner scanner;

    public Menu(StudentManager manager) {
        this.manager = manager;
        this.scanner = new Scanner(System.in);
    }

    /** 命令行菜单主循环 */
    public void runMenu() {
        System.out.println("===== 学生成绩管理系统 =====");
        printUsage();

        boolean running = true;
        do {
            System.out.print("> ");
            String line = scanner.hasNextLine() ? scanner.nextLine() : "exit";
            String cmd = line.trim().toLowerCase();

            if (cmd.equals("exit") || cmd.equals("quit")) {
                running = false;
            } else if (cmd.equals("help")) {
                printUsage();
            } else {
                handleCommand(line, scanner);
            }
        } while (running);

        System.out.println("已退出学生成绩管理系统。");
    }

    /** 解析一行命令文本并分发执行 */
    public void handleCommand(String line, Scanner scanner) {
        if (line == null || line.isBlank()) {
            System.out.println("输入为空，请重新输入。");
            printUsage();
            return;
        }

        String[] parts = line.trim().split("\\s+");
        String cmd = parts[0].toLowerCase();

        switch (cmd) {
            case "add" -> handleAdd(parts, scanner);
            case "remove" -> handleRemove(parts);
            case "update" -> handleUpdate(parts);
            case "find" -> handleFind(parts);
            case "list" -> handleList(parts);
            case "report" -> handleReport(parts);
            case "course" -> handleCourseReport(parts);
            case "export" -> handleExport(parts);
            default -> {
                System.out.println("未知命令：" + parts[0] + "，请重新输入。");
                printUsage();
            }
        }
    }

    // ==================== 命令具体处理 ====================

    private void handleAdd(String[] parts, Scanner scanner) {
        if (parts.length != 6) {
            System.out.println("用法：add <学号> <姓名> <Course1> <Course2> <Course3>");
            return;
        }
        Integer id = parseInt(parts[1]);
        Integer c1 = parseInt(parts[3]);
        Integer c2 = parseInt(parts[4]);
        Integer c3 = parseInt(parts[5]);

        if (id == null || c1 == null || c2 == null || c3 == null) {
            System.out.println("学号和成绩必须是整数，请重新输入。");
            return;
        }

        try {
            Student newStudent = new Student(id, parts[2], c1, c2, c3);
            if (manager.add(newStudent)) {
                System.out.println("已添加学生：" + parts[2] + "（学号 " + id + "）");
            } else {
                Student existing = manager.findById(id);
                System.out.println("\n⚠️ 学号 " + id + " 的学生已存在！");
                System.out.println("原记录: " + existing);
                System.out.println("新提交: " + newStudent);
                System.out.print("是否用新成绩覆盖原记录？(y/n): ");

                String confirm = scanner.hasNextLine() ? scanner.nextLine().trim().toLowerCase() : "n";
                if (confirm.equals("y") || confirm.equals("yes")) {
                    existing.setCourse1(newStudent.getCourse1());
                    existing.setCourse2(newStudent.getCourse2());
                    existing.setCourse3(newStudent.getCourse3());
                    System.out.println("✅ 已更新学号 " + id + " 的成绩。");
                } else {
                    System.out.println("已取消操作，原记录未改变。");
                }
            }
        } catch (IllegalArgumentException e) {
            System.out.println("添加失败：" + e.getMessage());
        }
    }

    private void handleRemove(String[] parts) {
        if (parts.length != 2) {
            System.out.println("用法：remove <学号>");
            return;
        }
        Integer id = parseInt(parts[1]);
        if (id == null) {
            System.out.println("学号必须是整数，请重新输入。");
            return;
        }

        if (manager.removeById(id)) {
            System.out.println("已删除学号 " + id + " 的第一个匹配项。");
        } else {
            System.out.println("未找到学号 " + id + " 的学生。");
        }
    }

    private void handleUpdate(String[] parts) {
        if (parts.length != 4) {
            System.out.println("用法：update <学号> <课程号1-3> <新成绩>");
            return;
        }
        Integer id = parseInt(parts[1]);
        Integer courseNo = parseInt(parts[2]);
        Integer score = parseInt(parts[3]);
        if (id == null || courseNo == null || score == null) {
            System.out.println("学号、课程号、成绩都必须是整数，请重新输入。");
            return;
        }
        try {
            if (manager.updateScore(id, courseNo, score)) {
                System.out.println("已更新学号 " + id + " 的 Course" + courseNo + " 为 " + score + "。");
            } else {
                System.out.println("未找到学号 " + id + " 的学生。");
            }
        } catch (IllegalArgumentException e) {
            System.out.println("更新失败：" + e.getMessage());
        }
    }

    private void handleFind(String[] parts) {
        if (parts.length != 2) {
            System.out.println("用法：find <学号>");
            return;
        }
        Integer id = parseInt(parts[1]);
        if (id == null) {
            System.out.println("学号必须是整数，请重新输入。");
            return;
        }

        Student s = manager.findById(id);
        if (s == null)
            System.out.println("未找到学号 " + id + " 的学生。");
        else
            System.out.println(s);
    }

    private void handleList(String[] parts) {
        if (parts.length != 1) {
            System.out.println("用法：list（不带参数）");
            return;
        }
        manager.listAll();
    }

    private void handleReport(String[] parts) {
        if (parts.length != 1) {
            System.out.println("用法：report（不带参数）");
            return;
        }
        manager.printRankedStudents();
    }

    // ==================== ScoreStatistics 相关命令 ====================

    private void handleCourseReport(String[] parts) {
        if (parts.length != 2) {
            System.out.println("用法：course <课程号1-3>");
            return;
        }
        Integer courseNo = parseInt(parts[1]);
        if (courseNo == null || courseNo < 1 || courseNo > 3) {
            System.out.println("课程号必须是 1, 2 或 3。");
            return;
        }
        // 使用 Lambda 表达式动态适配 StudentRepository 接口
        StudentRepository repo = () -> manager.getAll();
        ScoreStatistics stats = new ScoreStatistics(repo);
        stats.printCourseReport(courseNo);
    }

    private void handleExport(String[] parts) {
        if (parts.length != 2) {
            System.out.println("用法：export <文件路径>");
            return;
        }

        StudentRepository repo = () -> manager.getAll();
        ScoreStatistics stats = new ScoreStatistics(repo);
        try {
            stats.exportPassingStudents(parts[1]);
        } catch (RuntimeException e) {
            System.out.println("导出失败：" + e.getMessage());
        }
    }

    // ==================== 工具方法 ====================

    private static Integer parseInt(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static void printUsage() {
        System.out.println("""
                可用命令：
                  add    <学号> <姓名> <Course1> <Course2> <Course3>   添加学生
                  remove <学号>                                        按学号删除
                  update <学号> <课程号1-3> <新成绩>                   修改某科成绩
                  find   <学号>                                        按学号查询
                  list                                                 列出全部学生
                  report                                               输出成绩单（按总分降序）
                  course <课程号1-3>                                   输出单科成绩报告
                  export <文件路径>                                    导出及格学生到 CSV
                  help                                                 显示本帮助
                  exit / quit                                          退出
                提示：成绩范围 0~100。""");
    }
}