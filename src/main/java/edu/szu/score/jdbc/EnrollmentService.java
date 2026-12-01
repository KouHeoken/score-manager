/*
W13-I-i
选课事务：@Transactional 加在 Service 方法上；先条件原子扣名额，再插选课记录，两步同事务。
唯一键冲突不能 catch 后直接 return（名额会白扣），必须 setRollbackOnly 让事务回滚。
 */
package edu.szu.score.jdbc;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import java.math.BigDecimal;
import java.util.NoSuchElementException;

/** 选课事务与成绩修改编排。 */
public class EnrollmentService {

    public enum Status { SUCCESS, DUPLICATE, FULL }

    public record EnrollResult(Status status, String studentNo, String courseName, Long enrollmentId) {
        public boolean isSuccess() {
            return status == Status.SUCCESS;
        }
    }

    private final JdbcTemplate jdbc;
    private final StudentCrudRepository students;
    private final CourseRepository courses;
    private final EnrollmentRepository enrollments;

    public EnrollmentService(JdbcTemplate jdbc,
                             StudentCrudRepository students,
                             CourseRepository courses,
                             EnrollmentRepository enrollments) {
        this.jdbc = jdbc;
        this.students = students;
        this.courses = courses;
        this.enrollments = enrollments;
    }

    /**
     * 选课：扣名额 + 插记录在一个事务里。
     * initialScore 允许测试传入非法值触发 CHECK 约束，用来验证回滚。
     */
    @Transactional
    public EnrollResult enroll(String studentNo, String courseName, BigDecimal initialScore) {
        Long courseId = courses.findIdByName(courseName)
                .orElseThrow(() -> new NoSuchElementException("课程不存在: " + courseName));

        // 条件原子更新：把“还有名额”写进 WHERE，两个请求同时来也不会都成功
        int deducted = jdbc.update(
                "UPDATE course SET remaining = remaining - 1 WHERE id = ? AND remaining > 0",
                courseId);
        if (deducted != 1) {
            return new EnrollResult(Status.FULL, studentNo, courseName, null);
        }

        try {
            Long studentId = students.findActiveIdByStudentNo(studentNo)
                    .orElseThrow(() -> new NoSuchElementException("学生不存在或已删除: " + studentNo));
            Long enrollmentId = enrollments.insert(studentId, courseId, initialScore);
            return new EnrollResult(Status.SUCCESS, studentNo, courseName, enrollmentId);
        } catch (DuplicateKeyException e) {
            // 重复选课：名额已在上面扣掉，若直接 return 会提交扣减。
            // 标记为 rollback-only，事务结束时回滚，对外仍按幂等成功返回。
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            return new EnrollResult(Status.DUPLICATE, studentNo, courseName, null);
        }
    }

    /** 修改成绩：FOR UPDATE 锁行，旧值/新值写日志。 */
    @Transactional
    public void updateScore(Long enrollmentId, BigDecimal newScore, String operator) {
        BigDecimal oldScore = enrollments.findScoreForUpdate(enrollmentId)
                .orElseThrow(() -> new NoSuchElementException("选课记录不存在: " + enrollmentId));
        enrollments.updateScore(enrollmentId, newScore);
        enrollments.insertLog(enrollmentId, oldScore, newScore, operator);
    }
}
