/*
W13-I-i
按任务一§5 契约定义 StudentCrudRepository：findAll/findById/save/update/deleteById，
并把 W12 的 readAll/saveAll 语义映射到分页查询与整表覆盖写。
 */
package edu.szu.score.jdbc;

import java.util.List;
import java.util.Optional;

/** student 表的 CRUD 契约（模板§5 要求的五个方法）。 */
public interface StudentCrudRepository {

    List<StudentRow> findAll(String nameKeyword, long offset, int limit);

    Optional<StudentRow> findById(Long id);

    Optional<StudentRow> findByStudentNo(String studentNo);

    /** 只查在册学生的代理主键，用于选课时把 student_no 解析成 student.id */
    Optional<Long> findActiveIdByStudentNo(String studentNo);

    Long save(StudentRow row);

    boolean update(StudentRow row);

    /** 逻辑删除：写 deleted_at，物理行保留，历史可追溯 */
    boolean deleteById(Long id);

    boolean existsById(Long id);

    long countActive();
}
