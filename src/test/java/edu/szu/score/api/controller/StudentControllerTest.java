package edu.szu.score.api.controller;

import edu.szu.score.api.ApiException;
import edu.szu.score.api.dto.ApiModels.ScoreUpdateRequest;
import edu.szu.score.api.dto.Result;
import edu.szu.score.api.dto.StudentRequest;
import edu.szu.score.api.dto.StudentResponse;
import edu.szu.score.api.dto.StudentUpdateRequest;
import edu.szu.score.repository.FileStudentRepository;
import edu.szu.score.service.StudentServiceImpl;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** W14：Controller 只负责收请求/拼 Result，校验和失败语义分别在 DTO 与全局处理器。 */
class StudentControllerTest {

    @TempDir
    Path tempDir;

    private StudentController controller() {
        return new StudentController(new StudentServiceImpl(
                new FileStudentRepository(tempDir.resolve("students.csv").toString())));
    }

    private static StudentRequest student(int id, String name, int chinese, int math, int english) {
        return new StudentRequest(id, name, chinese, math, english);
    }

    private static List<StudentResponse> students(ResponseEntity<Result<List<StudentResponse>>> response) {
        assertNotNull(response.getBody());
        return response.getBody().data();
    }

    @Test
    void addThenListAndFind() throws Exception {
        StudentController controller = controller();

        ResponseEntity<Result<StudentResponse>> added = controller.add(student(2021150001, "张三", 90, 85, 78));

        assertEquals(HttpStatus.CREATED, added.getStatusCode());
        assertNotNull(added.getBody());
        assertTrue(added.getBody().success());
        assertEquals(2021150001, students(controller.list(null)).get(0).id());
        assertEquals(253, students(controller.list(null)).get(0).total());

        ResponseEntity<Result<StudentResponse>> found = controller.findById(2021150001);
        assertEquals(HttpStatus.OK, found.getStatusCode());
        assertNotNull(found.getBody());
        assertEquals("张三", found.getBody().data().name());

        String line = Files.readString(tempDir.resolve("students.csv")).trim();
        assertEquals("2021150001\t张三\t90\t85\t78", line);
    }

    @Test
    void duplicateAddThrowsConflictWithoutChangingFile() throws Exception {
        StudentController controller = controller();
        controller.add(student(2021150001, "张三", 90, 85, 78));

        ApiException error = assertThrows(ApiException.class,
                () -> controller.add(student(2021150001, "李四", 70, 70, 70)));
        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        assertEquals(1, students(controller.list(null)).size());
        assertEquals("张三", students(controller.list(null)).get(0).name());
        assertEquals(1, Files.readAllLines(tempDir.resolve("students.csv")).size());
    }

    @Test
    void invalidScoreAndBlankNameAreRejected() throws Exception {
        StudentController controller = controller();

        // 成绩越界仍由领域对象兜底，抛给全局 handler -> 400
        assertThrows(IllegalArgumentException.class,
                () -> controller.add(student(1, "越界", 101, 60, 60)));

        // DTO 注解在 MVC 层由 @Valid 触发；这里直接调 Validator 验证约束确实存在
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        StudentRequest blankName = new StudentRequest(1, "  ", 60, 60, 60);
        assertTrue(validator.validate(blankName).stream()
                .anyMatch(v -> "name".equals(v.getPropertyPath().toString())));

        assertTrue(students(controller.list(null)).isEmpty());
    }

    @Test
    void partialUpdateAndSingleCourseUpdate() {
        StudentController controller = controller();
        controller.add(student(2021150002, "李四", 60, 70, 80));

        ResponseEntity<Result<StudentResponse>> updated =
                controller.update(2021150002, new StudentUpdateRequest("李肆", null, 99, null));
        assertEquals(HttpStatus.OK, updated.getStatusCode());
        assertEquals("李肆", controller.findById(2021150002).getBody().data().name());
        assertEquals(99, controller.findById(2021150002).getBody().data().math());
        assertEquals(60, controller.findById(2021150002).getBody().data().chinese());

        ResponseEntity<Result<StudentResponse>> scoreUpdated =
                controller.updateScore(2021150002, "english", new ScoreUpdateRequest(100));
        assertEquals(HttpStatus.OK, scoreUpdated.getStatusCode());
        assertEquals(100, controller.findById(2021150002).getBody().data().english());

        assertThrows(IllegalArgumentException.class,
                () -> controller.updateScore(2021150002, "体育", new ScoreUpdateRequest(100)));
        assertThrows(IllegalArgumentException.class,
                () -> controller.updateScore(2021150002, "1", new ScoreUpdateRequest(-1)));
        assertEquals(100, controller.findById(2021150002).getBody().data().english());
    }

    @Test
    void deleteTwiceReturnsNotFoundAndPersistenceSurvivesNewController() {
        StudentController controller = controller();
        controller.add(student(2021150003, "王五", 100, 100, 100));

        assertEquals(1, students(controller().list(null)).size());

        assertEquals(HttpStatus.OK, controller.delete(2021150003).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApiException.class,
                () -> controller.delete(2021150003)).getStatus());
        assertTrue(students(controller().list(null)).isEmpty());
    }

    @Test
    void findMissingAndNameFilter() {
        StudentController controller = controller();
        controller.add(student(1, "张三", 90, 85, 78));
        controller.add(student(2, "张三丰", 80, 80, 80));
        controller.add(student(3, "李四", 70, 70, 70));

        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ApiException.class, () -> controller.findById(999)).getStatus());
        assertEquals(2, students(controller.list("张三")).size());
        assertEquals(1, students(controller.list("李四")).size());
        assertTrue(students(controller.list("王")).isEmpty());
    }
}
