/*
W13-I-i
实现 findAll/findById/save/update/deleteById：每条 SELECT 都带 deleted_at IS NULL；
save 用 GeneratedKeyHolder 回填 BIGINT 主键；update/delete 同样过滤逻辑删除。
 */
package edu.szu.score.jdbc;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;

/** 基于 JdbcTemplate 的 student 表访问实现。 */
public class JdbcStudentRepository implements StudentCrudRepository {

    private final JdbcTemplate jdbc;

    public JdbcStudentRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** 分页查学生：按学号排序，支持姓名模糊匹配，永远排除已逻辑删除的行。 */
    @Override
    public List<StudentRow> findAll(String keyword, long offset, int limit) {
        String normalized = (keyword == null || keyword.isBlank()) ? "%" : "%" + keyword.trim() + "%";
        String sql = "SELECT id, student_no, name, deleted_at FROM student "
                + "WHERE deleted_at IS NULL AND name LIKE ? "
                + "ORDER BY student_no LIMIT ? OFFSET ?";
        return jdbc.query(sql, StudentRowMapper.INSTANCE, normalized, limit, offset);
    }

    @Override
    public Optional<StudentRow> findById(Long id) {
        String sql = "SELECT id, student_no, name, deleted_at FROM student "
                + "WHERE id = ? AND deleted_at IS NULL";
        return jdbc.query(sql, StudentRowMapper.INSTANCE, id).stream().findFirst();
    }

    @Override
    public Optional<StudentRow> findByStudentNo(String studentNo) {
        String sql = "SELECT id, student_no, name, deleted_at FROM student "
                + "WHERE student_no = ? AND deleted_at IS NULL";
        return jdbc.query(sql, StudentRowMapper.INSTANCE, studentNo).stream().findFirst();
    }

    @Override
    public Optional<Long> findActiveIdByStudentNo(String studentNo) {
        String sql = "SELECT id FROM student WHERE student_no = ? AND deleted_at IS NULL";
        return jdbc.query(sql, (rs, n) -> rs.getLong("id"), studentNo).stream().findFirst();
    }

    @Override
    public Long save(StudentRow row) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO student(student_no, name) VALUES (?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, row.studentNo());
            ps.setString(2, row.name());
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("插入学生后主键未回填");
        }
        return key.longValue();
    }

    @Override
    public boolean update(StudentRow row) {
        String sql = "UPDATE student SET name = ? WHERE id = ? AND deleted_at IS NULL";
        return jdbc.update(sql, row.name(), row.id()) == 1;
    }

    @Override
    public boolean deleteById(Long id) {
        String sql = "UPDATE student SET deleted_at = CURRENT_TIMESTAMP "
                + "WHERE id = ? AND deleted_at IS NULL";
        return jdbc.update(sql, id) == 1;
    }

    @Override
    public boolean existsById(Long id) {
        String sql = "SELECT COUNT(*) FROM student WHERE id = ? AND deleted_at IS NULL";
        Long n = jdbc.queryForObject(sql, Long.class, id);
        return n != null && n > 0;
    }

    @Override
    public long countActive() {
        Long n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM student WHERE deleted_at IS NULL", Long.class);
        return n == null ? 0L : n;
    }
}
