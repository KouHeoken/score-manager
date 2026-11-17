/*
W9-I
*/
package edu.szu.score.repository;

import edu.szu.score.model.Student;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 基于文件的学生数据仓储。
 *
 * <p>约定每行 5 个字段，用制表符分隔，无表头：
 * 学号\t姓名\t语文成绩\t数学成绩\t英语成绩</p>
 */
public class FileStudentRepository implements StudentRepository {

    private final Path path;

    public FileStudentRepository(String filePath) {
        if (filePath == null || filePath.isBlank()) {
            throw new IllegalArgumentException("文件路径不能为空");
        }
        this.path = Path.of(filePath);
    }

    @Override
    public List<Student> readAll() {
        List<Student> students = new ArrayList<>();

        if (!Files.exists(path)) {
            System.out.println("警告：文件不存在 -> " + path);
            return students;
        }

        // try-with-resources 自动关闭流，指定 UTF-8 编码
        try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            String line;
            int lineNo = 0;
            while ((line = reader.readLine()) != null) {
                lineNo++;
                if (line.isBlank()) {
                    continue;
                }
                Student student = parseLine(line);
                if (student == null) {
                    System.out.println("警告：跳过格式错误行（第 " + lineNo + " 行） -> " + line);
                } else {
                    students.add(student);
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("读取学生文件失败: " + path, e);
        }

        return students;
    }

    /** 把学生格式化为一行：学号\t姓名\t语文成绩\t数学成绩\t英语成绩 */
    public static String formatLine(Student student) {
        if (student == null) {
            throw new IllegalArgumentException("学生不能为 null");
        }
        return String.format("%d\t%s\t%d\t%d\t%d",
                student.getId(), student.getName(),
                student.getChinese(), student.getMath(), student.getEnglish());
    }

    /**
     * 解析一行学生数据；格式不符、字段非数字或成绩越界时返回 null（由调用方决定如何提示）。
     */
    public static Student parseLine(String line) {
        if (line == null || line.isBlank()) {
            return null;
        }
        String[] parts = line.split("\t", -1);
        if (parts.length != 5) {
            return null;
        }
        try {
            int id = Integer.parseInt(parts[0].trim());
            String name = parts[1].trim();
            if (name.isEmpty()) {
                return null;
            }
            int chinese = Integer.parseInt(parts[2].trim());
            int math = Integer.parseInt(parts[3].trim());
            int english = Integer.parseInt(parts[4].trim());
            return new Student(id, name, chinese, math, english);
        } catch (IllegalArgumentException e) {
            // 数字格式错误或成绩越界都视为格式错误行
            return null;
        }
    }
}
