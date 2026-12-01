/*
W13-I-i
CourseRowMapper：演示 getInt 后必须用 wasNull 区分 NULL 与 0，否则剩余名额会被误读成 0。
 */
package edu.szu.score.jdbc;

import org.springframework.jdbc.core.RowMapper;

import java.sql.ResultSet;
import java.sql.SQLException;

/** course 表行映射器。 */
public class CourseRowMapper implements RowMapper<CourseRow> {

    public static final CourseRowMapper INSTANCE = new CourseRowMapper();

    @Override
    public CourseRow mapRow(ResultSet rs, int rowNum) throws SQLException {
        Long id = rs.getLong("id");
        if (rs.wasNull()) {
            id = null;
        }
        int capacity = rs.getInt("capacity");
        if (rs.wasNull()) {
            capacity = -1; // 不该发生；显式处理，避免把 NULL 当成 0
        }
        int remaining = rs.getInt("remaining");
        if (rs.wasNull()) {
            remaining = -1;
        }
        return new CourseRow(id, rs.getString("course_name"), capacity, remaining);
    }
}
