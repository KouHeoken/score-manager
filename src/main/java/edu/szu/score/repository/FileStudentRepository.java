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
import java.util.*;

public class FileStudentRepository implements StudentRepository {

    private final String filePath;

    public FileStudentRepository(String filePath) {
        this.filePath = filePath;
    }

    @Override
    public List<Student> readAll() {
        List<Student> students = new ArrayList<>();
        Path path = Path.of(filePath);

        if (!Files.exists(path)) {
            System.out.println("警告：文件不存在 -> " + filePath);
            return students;
        }

        // 临时存储：学号 -> 成绩数组 [c1, c2, c3]
        Map<Integer, int[]> scoreMap = new HashMap<>();
        Map<Integer, String> nameMap = new HashMap<>();

        // 使用 try-with-resources 自动关闭流，指定 UTF-8 编码
        try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            String line;
            boolean isFirstLine = true;
            while ((line = reader.readLine()) != null) {
                if (isFirstLine && line.contains("学号")) { // 跳过表头
                    isFirstLine = false;
                    continue;
                }
                isFirstLine = false;

                String[] parts = line.split(",");
                if (parts.length < 4)
                    continue; // 格式不对跳过

                int id = Integer.parseInt(parts[0].trim());
                String name = parts[1].trim();
                String course = parts[2].trim();
                int score = Integer.parseInt(parts[3].trim());

                nameMap.put(id, name);
                int[] scores = scoreMap.computeIfAbsent(id, k -> new int[3]);

                // 根据课程名分配到对应的成绩位（假设课程名为 "Course1", "Course2", "Course3"）
                switch (course.toLowerCase()) {
                    case "course1" -> scores[0] = score;
                    case "course2" -> scores[1] = score;
                    case "course3" -> scores[2] = score;
                    default -> {
                        /* 未知课程忽略 */ }
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("读取学生文件失败: " + filePath, e);
        }

        // 组装 Student 对象
        for (Map.Entry<Integer, int[]> entry : scoreMap.entrySet()) {
            int id = entry.getKey();
            int[] s = entry.getValue();
            students.add(new Student(id, nameMap.get(id), s[0], s[1], s[2]));
        }

        return students;
    }
}