/*
W13-I-i
JDBC 配置：只在 jdbc profile 下生效，避免改动默认 V3.0 API 的启动行为。
DataSource 用系统属性 w13.jdbc.url / user / password 配置；事务管理器作用于同一个 DataSource。
 */
package edu.szu.score.jdbc;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import javax.sql.DataSource;

/** 从 CSV 迁移到 MySQL 后的 JDBC 装配。 */
@Configuration
@Profile("jdbc")
@EnableTransactionManagement
public class JdbcConfig {

    @Bean
    public DataSource dataSource() {
        DriverManagerDataSource ds = new DriverManagerDataSource();
        ds.setDriverClassName("com.mysql.cj.jdbc.Driver");
        ds.setUrl(System.getProperty("w13.jdbc.url", "jdbc:mysql://localhost:3306/w13"));
        ds.setUsername(System.getProperty("w13.jdbc.user", "root"));
        ds.setPassword(System.getProperty("w13.jdbc.password", ""));
        return ds;
    }

    @Bean
    public JdbcTemplate jdbcTemplate(DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    @Bean
    public PlatformTransactionManager transactionManager(DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }

    @Bean
    public StudentCrudRepository studentCrudRepository(JdbcTemplate jdbc) {
        return new JdbcStudentRepository(jdbc);
    }

    @Bean
    public CourseRepository courseRepository(JdbcTemplate jdbc) {
        return new CourseRepository(jdbc);
    }

    @Bean
    public EnrollmentRepository enrollmentRepository(JdbcTemplate jdbc) {
        return new EnrollmentRepository(jdbc);
    }

    @Bean
    public EnrollmentService enrollmentService(JdbcTemplate jdbc,
                                                StudentCrudRepository students,
                                                CourseRepository courses,
                                                EnrollmentRepository enrollments) {
        return new EnrollmentService(jdbc, students, courses, enrollments);
    }
}
