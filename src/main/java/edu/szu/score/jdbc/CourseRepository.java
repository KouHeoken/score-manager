/*
W13-I-i
course 访问：按课程名查 id、读剩余名额；名额扣减由 EnrollmentService 里的条件 UPDATE 完成。
 */
package edu.szu.score.jdbc;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;

/** course 表访问。 */
public class CourseRepository {

    private final JdbcTemplate jdbc;

    public CourseRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<CourseRow> findById(Long id) {
        String sql = "SELECT id, course_name, capacity, remaining FROM course WHERE id = ?";
        return jdbc.query(sql, CourseRowMapper.INSTANCE, id).stream().findFirst();
    }

    public Optional<Long> findIdByName(String courseName) {
        String sql = "SELECT id FROM course WHERE course_name = ?";
        return jdbc.query(sql, (rs, n) -> rs.getLong("id"), courseName).stream().findFirst();
    }

    public List<CourseRow> findAll() {
        return jdbc.query("SELECT id, course_name, capacity, remaining FROM course ORDER BY id",
                CourseRowMapper.INSTANCE);
    }

    public Long save(String courseName, int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("容量必须大于 0");
        }
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO course(course_name, capacity, remaining) VALUES (?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, courseName);
            ps.setInt(2, capacity);
            ps.setInt(3, capacity);
            return ps;
        }, keyHolder);
        return keyHolder.getKey().longValue();
    }

    /** 测试用：把某课剩余名额直接置成指定值。 */
    public int setRemaining(Long courseId, int remaining) {
        return jdbc.update("UPDATE course SET remaining = ? WHERE id = ?", remaining, courseId);
    }
}
