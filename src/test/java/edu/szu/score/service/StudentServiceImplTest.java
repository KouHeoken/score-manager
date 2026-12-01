package edu.szu.score.service;

import edu.szu.score.model.Student;
import edu.szu.score.repository.StudentRepository;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StudentServiceImplTest {

    static class StubRepository implements StudentRepository {
        final List<Student> data = new ArrayList<>();
        int saveCount = 0;

        StubRepository(Student... students) {
            data.addAll(Arrays.asList(students));
        }

        @Override
        public List<Student> readAll() {
            return new ArrayList<>(data);
        }

        @Override
        public void saveAll(List<Student> students) {
            data.clear();
            data.addAll(students);
            saveCount++;
        }
    }

    @Test
    void addRejectsDuplicateWithoutWriting() {
        StubRepository repo = new StubRepository(new Student(1, "张三", 90, 85, 78));
        StudentService service = new StudentServiceImpl(repo);

        assertFalse(service.add(new Student(1, "李四", 70, 70, 70)));
        assertEquals(0, repo.saveCount);

        assertTrue(service.add(new Student(2, "李四", 70, 70, 70)));
        assertEquals(1, repo.saveCount);
        assertEquals(2, repo.data.size());
    }

    @Test
    void findByIdAndKeywordFilter() {
        StudentService service = new StudentServiceImpl(new StubRepository(
                new Student(1, "张三", 90, 85, 78),
                new Student(2, "张三丰", 80, 80, 80),
                new Student(3, "李四", 70, 70, 70)));

        assertEquals(1, service.findById(1).orElseThrow().getId());
        assertTrue(service.findById(999).isEmpty());
        assertEquals(2, service.listAll("张三").size());
        assertEquals(3, service.listAll(null).size());
        assertEquals(3, service.listAll("  ").size());
    }

    @Test
    void updateKeepsUnspecifiedFieldsAndRejectsBlankName() {
        StubRepository repo = new StubRepository(new Student(1, "张三", 90, 85, 78));
        StudentService service = new StudentServiceImpl(repo);

        Student updated = service.update(1, null, 99, null, null).orElseThrow();
        assertEquals("张三", updated.getName());
        assertEquals(99, updated.getChinese());
        assertEquals(85, updated.getMath());
        assertEquals(78, updated.getEnglish());
        assertEquals(1, repo.saveCount);

        assertTrue(service.update(999, null, 1, 1, 1).isEmpty());
        assertThrows(IllegalArgumentException.class,
                () -> service.update(1, " ", 60, 60, 60));
    }

    @Test
    void updateScoreNormalizesCourseAndValidates() {
        StubRepository repo = new StubRepository(new Student(1, "张三", 90, 85, 78));
        StudentService service = new StudentServiceImpl(repo);

        assertEquals(88, service.updateScore(1, "2", 88).orElseThrow().getMath());
        assertEquals(77, service.updateScore(1, "chinese", 77).orElseThrow().getChinese());
        assertTrue(service.updateScore(999, "语文", 90).isEmpty());

        assertThrows(IllegalArgumentException.class, () -> service.updateScore(1, "体育", 90));
        assertThrows(IllegalArgumentException.class, () -> service.updateScore(1, "数学", -1));
        assertEquals(77, service.findById(1).orElseThrow().getChinese());
        assertEquals(88, service.findById(1).orElseThrow().getMath());
    }

    @Test
    void deleteByIdReturnsDeletedStudentOrEmpty() {
        StubRepository repo = new StubRepository(new Student(1, "张三", 90, 85, 78));
        StudentService service = new StudentServiceImpl(repo);

        assertEquals(1, service.deleteById(1).orElseThrow().getId());
        assertTrue(service.deleteById(1).isEmpty());
        assertTrue(service.listAll(null).isEmpty());
        assertEquals(1, repo.saveCount);
    }

    @Test
    void readOnlyLambdaRepositoryStillCompilesAndDefaultSaveAllThrows() {
        StudentRepository readOnly = () -> List.of();
        assertTrue(readOnly.readAll().isEmpty());
        assertThrows(UnsupportedOperationException.class,
                () -> readOnly.saveAll(List.of(new Student(1, "张三", 90, 85, 78))));
    }
}
