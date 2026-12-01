/*
W12-II-ii
@scene#54:"代码开发" 新增一个 InMemoryStudentRepository，用来换实现，验证分层是否真的隔离了变化
 */
package edu.szu.score.repository;

import edu.szu.score.model.Student;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 基于内存 Map 的学生仓储，用于“换实现实验”。
 *
 * <p>实现同一个 {@link StudentRepository} 接口，Service 与 Controller 一行都不用改。
 * 加 {@link Primary} 是为了让 Spring 优先注入本实现，从而不改动 FileStudentRepository。
 * 想切回文件实现时，删掉本类或去掉 {@code @Primary} 即可。</p>
 */
@Repository
@Primary
public class InMemoryStudentRepository implements StudentRepository {

    private final Map<Integer, Student> data = new ConcurrentHashMap<>();

    @Override
    public List<Student> readAll() {
        return new ArrayList<>(data.values());
    }

    @Override
    public void saveAll(List<Student> students) {
        if (students == null) {
            throw new IllegalArgumentException("待写入的学生列表不能为 null");
        }
        data.clear();
        for (Student student : students) {
            data.put(student.getId(), student);
        }
    }
}
