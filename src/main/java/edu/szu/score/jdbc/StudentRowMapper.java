/*
W13-I-i
写 StudentRowMapper：逐列映射，BIGINT→Long；可为 NULL 的时间列用 rs.wasNull() 判断后再转换。
 */
package edu.szu.score.jdbc;

import org.springframework.jdbc.core.RowMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;

/** student 表行映射器。 */
public class StudentRowMapper implements RowMapper<StudentRow> {

    public static final StudentRowMapper INSTANCE = new StudentRowMapper();

    @Override
    public StudentRow mapRow(ResultSet rs, int rowNum) throws SQLException {
        Long id = rs.getLong("id");
        if (rs.wasNull()) {
            id = null;
        }
        String studentNo = rs.getString("student_no");
        String name = rs.getString("name");
        Timestamp deleted = rs.getTimestamp("deleted_at");
        // 必须先取再判 wasNull：直接 toLocalDateTime() 在 NULL 上会得到 null，但语义不显式
        LocalDateTime deletedAt = null;
        if (deleted != null && !rs.wasNull()) {
            deletedAt = deleted.toLocalDateTime();
        }
        return new StudentRow(id, studentNo, name, deletedAt);
    }
}
