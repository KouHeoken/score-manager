/*
W13-I-i
选课与统计访问：条件原子扣名额的 SQL 放在 Service 里；这里负责插选课、查重、成绩更新与按课程统计。
 */
package edu.szu.score.jdbc;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;

/** enrollment / score_change_log 表访问。 */
public class EnrollmentRepository {

    private final JdbcTemplate jdbc;

    public EnrollmentRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record CourseStats(String courseName, long enrolled, BigDecimal avgScore) {
    }

    public Long insert(Long studentId, Long courseId, BigDecimal score) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO enrollment(student_id, course_id, score) VALUES (?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, studentId);
            ps.setLong(2, courseId);
            if (score == null) {
                ps.setNull(3, java.sql.Types.DECIMAL);
            } else {
                ps.setBigDecimal(3, score);
            }
            return ps;
        }, keyHolder);
        return keyHolder.getKey().longValue();
    }

    public Optional<EnrollmentRow> findByStudentAndCourse(Long studentId, Long courseId) {
        String sql = "SELECT id, student_id, course_id, score, created_at FROM enrollment "
                + "WHERE student_id = ? AND course_id = ?";
        return jdbc.query(sql, EnrollmentRowMapper.INSTANCE, studentId, courseId)
                .stream().findFirst();
    }

    /** 加 FOR UPDATE 锁住该行，防止两个修改请求互相覆盖。 */
    public Optional<BigDecimal> findScoreForUpdate(Long enrollmentId) {
        String sql = "SELECT score FROM enrollment WHERE id = ? FOR UPDATE";
        return jdbc.query(sql, (rs, n) -> {
            BigDecimal v = rs.getBigDecimal("score");
            return rs.wasNull() ? null : v;
        }, enrollmentId).stream().findFirst();
    }

    public int updateScore(Long enrollmentId, BigDecimal score) {
        if (score != null && (score.compareTo(BigDecimal.ZERO) < 0
                || score.compareTo(new BigDecimal("100")) > 0)) {
            throw new IllegalArgumentException("成绩必须在 0~100 之间");
        }
        String sql = "UPDATE enrollment SET score = ? WHERE id = ?";
        return jdbc.update(sql, score, enrollmentId);
    }

    public void insertLog(Long enrollmentId, BigDecimal oldScore, BigDecimal newScore, String operator) {
        jdbc.update("INSERT INTO score_change_log(enrollment_id, old_score, new_score, operator) "
                        + "VALUES (?, ?, ?, ?)",
                enrollmentId, oldScore, newScore, operator);
    }

    /** 按课程统计：排除逻辑删除的学生，成绩降序。 */
    public List<EnrollmentRow> listByCourse(Long courseId) {
        String sql = "SELECT e.id, e.student_id, e.course_id, e.score, e.created_at "
                + "FROM enrollment e JOIN student s ON s.id = e.student_id AND s.deleted_at IS NULL "
                + "WHERE e.course_id = ? ORDER BY e.score DESC, e.id";
        return jdbc.query(sql, EnrollmentRowMapper.INSTANCE, courseId);
    }

    /** 需求④：按课程给出选课人数与平均分，单条聚合 SQL，不查 N+1。 */
    public Optional<CourseStats> courseStats(Long courseId) {
        String sql = "SELECT c.course_name, COUNT(e.id) AS enrolled, AVG(e.score) AS avg_score "
                + "FROM course c "
                + "LEFT JOIN enrollment e ON e.course_id = c.id "
                + "LEFT JOIN student s ON s.id = e.student_id AND s.deleted_at IS NULL "
                + "WHERE c.id = ? AND (e.id IS NULL OR s.id IS NOT NULL) "
                + "GROUP BY c.id, c.course_name";
        return jdbc.query(sql, (rs, n) -> {
            long enrolled = rs.getLong("enrolled");
            if (rs.wasNull()) {
                enrolled = 0L;
            }
            BigDecimal avg = rs.getBigDecimal("avg_score");
            if (rs.wasNull()) {
                avg = null;
            }
            return new CourseStats(rs.getString("course_name"), enrolled, avg);
        }, courseId).stream().findFirst();
    }
}
