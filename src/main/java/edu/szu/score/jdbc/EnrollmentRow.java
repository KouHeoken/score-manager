/*
W13-I-i
enrollment 行映射对象：成绩用 BigDecimal 承接 DECIMAL(5,2)，避免 double 精度误差。
 */
package edu.szu.score.jdbc;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** enrollment 表的一行；score 为 NULL 表示尚未出成绩。 */
public record EnrollmentRow(
        Long id,
        Long studentId,
        Long courseId,
        BigDecimal score,
        LocalDateTime createdAt) {
}
