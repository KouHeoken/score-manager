/*
W13-I-i
按审定后的 MySQL 表结构，新增 student 表的行映射对象：BIGINT 主键映射到 Long，deleted_at 映射到 LocalDateTime。
 */
package edu.szu.score.jdbc;

import java.time.LocalDateTime;

/** student 表的一行；id 为代理主键 BIGINT，对应 Java 的 Long。 */
public record StudentRow(Long id, String studentNo, String name, LocalDateTime deletedAt) {

    public boolean isActive() {
        return deletedAt == null;
    }
}
