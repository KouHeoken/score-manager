/*
W13-I-i
course 表行映射对象：容量与剩余名额用 Integer，取 JDBC int 时配合 wasNull 判空。
 */
package edu.szu.score.jdbc;

/** course 表的一行。 */
public record CourseRow(Long id, String courseName, Integer capacity, Integer remaining) {
}
