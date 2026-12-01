/*
W13-I-i
写 EnrollmentRowMapper：DECIMAL→BigDecimal，取 int/数值时用 wasNull 区分“0 分”和“没有成绩”。
 */
package edu.szu.score.jdbc;

import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;

/** enrollment 表行映射器。 */
public class EnrollmentRowMapper implements RowMapper<EnrollmentRow> {

    public static final EnrollmentRowMapper INSTANCE = new EnrollmentRowMapper();

    @Override
    public EnrollmentRow mapRow(ResultSet rs, int rowNum) throws SQLException {
        Long id = rs.getLong("id");
        if (rs.wasNull()) {
            id = null;
        }
        Long studentId = rs.getLong("student_id");
        if (rs.wasNull()) {
            studentId = null;
        }
        Long courseId = rs.getLong("course_id");
        if (rs.wasNull()) {
            courseId = null;
        }
        BigDecimal score = rs.getBigDecimal("score");
        if (rs.wasNull()) {
            score = null; // NULL 与 0.00 是两回事，必须显式处理
        }
        Timestamp created = rs.getTimestamp("created_at");
        LocalDateTime createdAt = (created == null || rs.wasNull()) ? null : created.toLocalDateTime();
        return new EnrollmentRow(id, studentId, courseId, score, createdAt);
    }
}
