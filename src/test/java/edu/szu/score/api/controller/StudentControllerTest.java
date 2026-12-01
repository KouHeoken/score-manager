package edu.szu.score.api.controller;

import edu.szu.score.repository.FileStudentRepository;
import edu.szu.score.service.StudentServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StudentControllerTest {

    @TempDir
    Path tempDir;

    private StudentController controller() {
        return new StudentController(new StudentServiceImpl(
                new FileStudentRepository(tempDir.resolve("students.csv").toString())));
    }

    private static Map<String, Object> student(int id, String name, int chinese, int math, int english) {
        return Map.of("id", id, "name", name,
                "chinese", chinese, "math", math, "english", english);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> students(ResponseEntity<Map<String, Object>> response) {
        assertNotNull(response.getBody());
        return (List<Map<String, Object>>) response.getBody().get("students");
    }

    private static Map<?, ?> student(ResponseEntity<Map<String, Object>> response) {
        assertNotNull(response.getBody());
        return (Map<?, ?>) response.getBody().get("student");
    }

    @Test
    void addThenListAndFind() throws Exception {
        StudentController controller = controller();

        ResponseEntity<Map<String, Object>> added =
                controller.add(student(2021150001, "张三", 90, 85, 78));

        assertEquals(HttpStatus.CREATED, added.getStatusCode());
        assertNotNull(added.getBody());
        assertEquals(true, added.getBody().get("success"));
        assertEquals(1, students(controller.list(null)).size());
        assertEquals(2021150001, students(controller.list(null)).get(0).get("id"));
        assertEquals(253, students(controller.list(null)).get(0).get("total"));

        ResponseEntity<Map<String, Object>> found = controller.findById(2021150001);
        assertEquals(HttpStatus.OK, found.getStatusCode());
        assertNotNull(found.getBody());
        Map<?, ?> item = (Map<?, ?>) found.getBody().get("student");
        assertEquals("张三", item.get("name"));

        String line = Files.readString(tempDir.resolve("students.csv")).trim();
        assertEquals("2021150001\t张三\t90\t85\t78", line);
    }

    @Test
    void duplicateAddReturnsConflictWithoutChangingFile() throws Exception {
        StudentController controller = controller();
        controller.add(student(2021150001, "张三", 90, 85, 78));

        ResponseEntity<Map<String, Object>> duplicate =
                controller.add(student(2021150001, "李四", 70, 70, 70));

        assertEquals(HttpStatus.CONFLICT, duplicate.getStatusCode());
        assertNotNull(duplicate.getBody());
        assertEquals(false, duplicate.getBody().get("success"));
        assertEquals(1, students(controller.list(null)).size());
        assertEquals("张三", students(controller.list(null)).get(0).get("name"));
        assertEquals(1, Files.readAllLines(tempDir.resolve("students.csv")).size());
    }

    @Test
    void invalidScoreAndMissingFieldsReturnBadRequest() {
        StudentController controller = controller();

        ResponseEntity<Map<String, Object>> outOfRange =
                controller.add(student(1, "越界", 101, 60, 60));
        assertEquals(HttpStatus.BAD_REQUEST, outOfRange.getStatusCode());

        ResponseEntity<Map<String, Object>> missing =
                controller.add(Map.of("id", 1, "name", "缺分"));
        assertEquals(HttpStatus.BAD_REQUEST, missing.getStatusCode());
        assertTrue(students(controller.list(null)).isEmpty());
    }

    @Test
    void partialUpdateAndSingleCourseUpdate() {
        StudentController controller = controller();
        controller.add(student(2021150002, "李四", 60, 70, 80));

        ResponseEntity<Map<String, Object>> updated =
                controller.update(2021150002, Map.of("math", 99, "name", "李肆"));
        assertEquals(HttpStatus.OK, updated.getStatusCode());
        Map<?, ?> afterUpdate = student(controller.findById(2021150002));
        assertEquals("李肆", afterUpdate.get("name"));
        assertEquals(99, afterUpdate.get("math"));
        assertEquals(60, afterUpdate.get("chinese"));

        ResponseEntity<Map<String, Object>> scoreUpdated =
                controller.updateScore(2021150002, "english", Map.of("score", 100));
        assertEquals(HttpStatus.OK, scoreUpdated.getStatusCode());
        assertEquals(100, student(controller.findById(2021150002)).get("english"));

        ResponseEntity<Map<String, Object>> badCourse =
                controller.updateScore(2021150002, "体育", Map.of("score", 100));
        assertEquals(HttpStatus.BAD_REQUEST, badCourse.getStatusCode());

        ResponseEntity<Map<String, Object>> badScore =
                controller.updateScore(2021150002, "1", Map.of("score", -1));
        assertEquals(HttpStatus.BAD_REQUEST, badScore.getStatusCode());
        assertEquals(100, student(controller.findById(2021150002)).get("english"));
    }

    @Test
    void deleteTwiceReturnsNotFoundAndPersistenceSurvivesNewController() {
        StudentController controller = controller();
        controller.add(student(2021150003, "王五", 100, 100, 100));

        // 另一个实例读取同一文件，证明状态在文件里而不是 controller 内存里
        assertEquals(1, students(controller().list(null)).size());

        assertEquals(HttpStatus.OK, controller.delete(2021150003).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, controller.delete(2021150003).getStatusCode());
        assertTrue(students(controller().list(null)).isEmpty());
    }

    @Test
    void findMissingAndNameFilter() {
        StudentController controller = controller();
        controller.add(student(1, "张三", 90, 85, 78));
        controller.add(student(2, "张三丰", 80, 80, 80));
        controller.add(student(3, "李四", 70, 70, 70));

        assertEquals(HttpStatus.NOT_FOUND, controller.findById(999).getStatusCode());
        assertEquals(2, students(controller.list("张三")).size());
        assertEquals(1, students(controller.list("李四")).size());
        assertTrue(students(controller.list("王")).isEmpty());
    }
}
