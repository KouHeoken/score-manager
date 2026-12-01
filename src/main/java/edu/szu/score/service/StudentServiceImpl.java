package edu.szu.score.service;

import edu.szu.score.model.Student;
import edu.szu.score.repository.StudentRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * 学生管理业务实现。
 *
 * <p>依赖 {@link StudentRepository} 接口，不认识任何具体仓储；负责查重、课程名归一化、
 * “读全表 → 修改 → 整表写回”的编排。技术失败（IO）以 unchecked 异常向上抛，
 * 不塞进 boolean/Optional 的业务语义里。</p>
 */
@Service
public class StudentServiceImpl implements StudentService {

    private final StudentRepository repository;

    public StudentServiceImpl(StudentRepository repository) {
        if (repository == null) {
            throw new IllegalArgumentException("StudentRepository 不能为 null");
        }
        this.repository = repository;
    }

    @Override
    public List<Student> listAll(String nameKeyword) {
        List<Student> students = repository.readAll();
        if (nameKeyword == null || nameKeyword.isBlank()) {
            return students;
        }
        String keyword = nameKeyword.trim();
        return students.stream()
                .filter(student -> student.getName().contains(keyword))
                .toList();
    }

    @Override
    public Optional<Student> findById(int id) {
        return repository.readAll().stream()
                .filter(student -> student.getId() == id)
                .findFirst();
    }

    @Override
    public synchronized boolean add(Student student) {
        if (student == null) {
            throw new IllegalArgumentException("待添加的学生不能为 null");
        }
        List<Student> students = repository.readAll();
        for (Student existing : students) {
            if (existing.getId() == student.getId()) {
                return false;
            }
        }
        students.add(student);
        repository.saveAll(students);
        return true;
    }

    @Override
    public synchronized Optional<Student> update(
            int id, String name, Integer chinese, Integer math, Integer english) {
        List<Student> students = repository.readAll();
        int index = indexOf(students, id);
        if (index < 0) {
            return Optional.empty();
        }
        if (name != null && name.isBlank()) {
            throw new IllegalArgumentException("姓名不能为空");
        }
        Student old = students.get(index);
        // 一次性构造，Student 构造器会校验全部成绩，避免半更新
        Student updated = new Student(
                id,
                name == null ? old.getName() : name.trim(),
                chinese == null ? old.getChinese() : chinese,
                math == null ? old.getMath() : math,
                english == null ? old.getEnglish() : english);
        students.set(index, updated);
        repository.saveAll(students);
        return Optional.of(updated);
    }

    @Override
    public synchronized Optional<Student> updateScore(int id, String course, int score) {
        String courseName = normalizeCourse(course); // 非法课程名直接抛 400
        List<Student> students = repository.readAll();
        Student student = findIn(students, id);
        if (student == null) {
            return Optional.empty();
        }
        switch (courseName) {
            case "语文" -> student.setChinese(score); // setter 越界抛 IllegalArgumentException
            case "数学" -> student.setMath(score);
            case "英语" -> student.setEnglish(score);
            default -> throw new IllegalArgumentException("课程名只能是 语文/数学/英语");
        }
        repository.saveAll(students);
        return Optional.of(student);
    }

    @Override
    public synchronized Optional<Student> deleteById(int id) {
        List<Student> students = repository.readAll();
        Student student = findIn(students, id);
        if (student == null) {
            return Optional.empty();
        }
        students.remove(student);
        repository.saveAll(students);
        return Optional.of(student);
    }

    // ==================== 工具 ====================

    private static String normalizeCourse(String course) {
        if (course == null) {
            throw new IllegalArgumentException("课程名不能为空");
        }
        return switch (course.trim().toLowerCase()) {
            case "语文", "1", "chinese" -> "语文";
            case "数学", "2", "math" -> "数学";
            case "英语", "3", "english" -> "英语";
            default -> throw new IllegalArgumentException(
                    "课程名只能是 语文/数学/英语（也支持 1/2/3、chinese/math/english）");
        };
    }

    private static int indexOf(List<Student> students, int id) {
        for (int i = 0; i < students.size(); i++) {
            if (students.get(i).getId() == id) {
                return i;
            }
        }
        return -1;
    }

    private static Student findIn(List<Student> students, int id) {
        int index = indexOf(students, id);
        return index < 0 ? null : students.get(index);
    }
}
