/*
W13-I-i
按第13周六步推进做实测：启动 MySQL 兼容的嵌入式 MariaDB，执行 DDL、约束、CRUD、事务回滚与并发，
把终端输出保存为 target/w13-evidence.txt，供 AI 日志的截图与结论引用。
 */
package edu.szu.score.jdbc;

import ch.vorburger.mariadb4j.DB;
import ch.vorburger.mariadb4j.DBConfigurationBuilder;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** 生成 W13 实验证据的主程序（仅测试范围使用）。 */
public class W13EvidenceMain {

    private static final ByteArrayOutputStream CAPTURE = new ByteArrayOutputStream();

    public static void main(String[] args) throws Exception {
        PrintStream original = System.out;
        PrintStream tee = new PrintStream(new TeeOutputStream(original, CAPTURE), true, StandardCharsets.UTF_8);
        System.setOut(tee);

        DBConfigurationBuilder builder = DBConfigurationBuilder.newBuilder();
        builder.setPort(0);
        builder.setBaseDir(new File("target/mariadb-w13").getAbsoluteFile());
        builder.setSecurityDisabled(true);
        DB db = DB.newEmbeddedDB(builder.build());
        db.start();
        db.createDB("w13");
        // MariaDB4j 返回 jdbc:mariadb://；生产代码用 MySQL 驱动，这里归一化成 jdbc:mysql://
        String jdbcUrl = builder.getURL("w13").replace("jdbc:mariadb://", "jdbc:mysql://")
                + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai";
        System.setProperty("w13.jdbc.url", jdbcUrl);
        System.out.println("JDBC URL = " + jdbcUrl);

        AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext();
        ctx.getEnvironment().setActiveProfiles("jdbc");
        ctx.register(JdbcConfig.class);
        ctx.refresh();

        JdbcTemplate jdbc = ctx.getBean(JdbcTemplate.class);
        StudentCrudRepository students = ctx.getBean(StudentCrudRepository.class);
        CourseRepository courses = ctx.getBean(CourseRepository.class);
        EnrollmentService service = ctx.getBean(EnrollmentService.class);

        try {
            for (String table : List.of("score_change_log", "enrollment", "course", "student")) {
                jdbc.execute("DROP TABLE IF EXISTS " + table);
            }
            DatabaseSchema.create(jdbc);
            section("1. SHOW CREATE TABLE（建表结果）");
            for (String table : List.of("student", "course", "enrollment", "score_change_log")) {
                List<Map<String, Object>> rows = jdbc.queryForList("SHOW CREATE TABLE " + table);
                System.out.println(rows.get(0).get("Create Table"));
                System.out.println();
            }

            section("2. 约束验证");
            jdbc.update("INSERT INTO student(student_no, name) VALUES ('1001', '张三')");
            try {
                jdbc.update("INSERT INTO student(student_no, name) VALUES ('1001', '张三重复')");
                System.out.println("重复 student_no：未报错（异常！）");
            } catch (DataIntegrityViolationException e) {
                SQLException se = rootSqlException(e);
                System.out.printf("重复 student_no：被唯一约束拦住，SQLState=%s, errorCode=%d%n",
                        se.getSQLState(), se.getErrorCode());
            }
            Long courseId = courses.save("语文", 3);
            try {
                jdbc.update("INSERT INTO enrollment(student_id, course_id) VALUES (9999, ?)", courseId);
                System.out.println("不存在的 student_id：未报错（异常！）");
            } catch (DataIntegrityViolationException e) {
                SQLException se = rootSqlException(e);
                System.out.printf("不存在的 student_id：被外键拦住，SQLState=%s, errorCode=%d%n",
                        se.getSQLState(), se.getErrorCode());
            }

            section("3. 功能验证：新增→回填id→按id查→改名→逻辑删除→直查deleted_at");
            Long sid = students.save(new StudentRow(null, "2001", "李四", null));
            System.out.println("save 返回主键 = " + sid);
            System.out.println("findById = " + students.findById(sid).orElse(null));
            students.update(new StudentRow(sid, "2001", "李四改名", null));
            System.out.println("update 后 findById = " + students.findById(sid).orElse(null));
            System.out.println("deleteById = " + students.deleteById(sid));
            System.out.println("删除后 findById = " + students.findById(sid).orElse(null));
            List<Map<String, Object>> raw = jdbc.queryForList(
                    "SELECT id, student_no, name, deleted_at FROM student WHERE id = ?", sid);
            System.out.println("直接查库（历史仍在）= " + raw);

            section("4. 回滚验证：插选课记录失败后名额是否退回");
            students.save(new StudentRow(null, "3001", "王五", null));
            students.save(new StudentRow(null, "3002", "赵六", null));
            EnrollmentService.EnrollResult first = service.enroll("3001", "语文", null);
            System.out.println("第一次选课 = " + first);
            int before = courses.findById(courseId).orElseThrow().remaining();
            try {
                service.enroll("3002", "语文", new BigDecimal("101"));
                System.out.println("非法成绩：未报错（异常！）");
            } catch (Exception e) {
                System.out.println("非法成绩触发异常 = " + e.getClass().getSimpleName()
                        + ": " + oneLine(e.getMessage()));
            }
            int after = courses.findById(courseId).orElseThrow().remaining();
            System.out.printf("remaining: 失败前=%d, 失败后=%d, 事务回滚=%s%n",
                    before, after, before == after ? "是" : "否");
            System.out.println("赵六的选课记录数 = " + jdbc.queryForObject(
                    "SELECT COUNT(*) FROM enrollment e JOIN student s ON s.id=e.student_id "
                            + "WHERE s.student_no='3002'", Long.class));

            section("5. 并发验证：remaining=1，8 个不同学生同时选课");
            Long concurrentCourse = courses.save("并发课", 1);
            for (int i = 1; i <= 8; i++) {
                students.save(new StudentRow(null, "400" + i, "并发学生" + i, null));
            }
            ConcurrencyResult concurrent = runConcurrently(service, 8, i ->
                    service.enroll("400" + i, "并发课", null));
System.out.printf("成功=%d, 失败/满员=%d, 最终remaining=%d, 是否出现负数=%s%n",
                    concurrent.success, concurrent.other,
                    courses.findById(concurrentCourse).orElseThrow().remaining(),
                    courses.findById(concurrentCourse).orElseThrow().remaining() < 0 ? "是" : "否");

            section("6. 重复请求验证：同一学生连发两次，remaining 只扣一次");
            Long idempotentCourse = courses.save("幂等课", 2);
            students.save(new StudentRow(null, "5001", "连点学生", null));
            ConcurrencyResult idem = runConcurrently(service, 2, i ->
                    service.enroll("5001", "幂等课", null));
            System.out.printf("返回=%s, 最终remaining=%d（应为1，说明重复请求未多扣）%n",
                    idem.statuses, courses.findById(idempotentCourse).orElseThrow().remaining());
            System.out.println("该生选课记录数 = " + jdbc.queryForObject(
                    "SELECT COUNT(*) FROM enrollment e JOIN student s ON s.id=e.student_id "
                            + "WHERE s.student_no='5001' AND e.course_id=?", Long.class, idempotentCourse));

            section("7. 按课程统计（需求④）与分页查学生（需求③）");
            System.out.println("语文报告 = " + ctx.getBean(EnrollmentRepository.class).courseStats(courseId).orElse(null));
            System.out.println("分页第一页 = " + students.findAll("", 0, 3));

        } finally {
            ctx.close();
            db.stop();
            System.setOut(original);
            tee.close();
            Path out = Path.of("target/w13-evidence.txt");
            Files.writeString(out, CAPTURE.toString(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
            original.println("证据已写入 " + out.toAbsolutePath());
        }
    }

    private static void section(String title) {
        System.out.println();
        System.out.println("===== " + title + " =====");
    }

    private static SQLException rootSqlException(Throwable t) {
        Throwable cur = t;
        while (cur.getCause() != null) {
            cur = cur.getCause();
        }
        return cur instanceof SQLException se ? se : new SQLException("未知SQL异常");
    }

    private static String oneLine(String s) {
        return s == null ? "" : s.replaceAll("\\s+", " ");
    }

    private record ConcurrencyResult(int success, int other, List<String> statuses) {
    }

    private static ConcurrencyResult runConcurrently(
            EnrollmentService service, int n, java.util.function.IntFunction<EnrollmentService.EnrollResult> task)
            throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(n);
        List<Callable<EnrollmentService.EnrollResult>> jobs = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int index = i;
            jobs.add(() -> task.apply(index));
        }
        List<String> statuses = new ArrayList<>();
        int success = 0;
        int other = 0;
        for (Future<EnrollmentService.EnrollResult> f : pool.invokeAll(jobs)) {
            EnrollmentService.EnrollResult r = f.get();
            statuses.add(r.status().name());
            if (r.isSuccess()) {
                success++;
            } else {
                other++;
            }
        }
        pool.shutdown();
        return new ConcurrencyResult(success, other, statuses);
    }

    /** 同时写到控制台和内存缓冲区。 */
    private static class TeeOutputStream extends ByteArrayOutputStream {
        private final PrintStream original;
        private final ByteArrayOutputStream capture;

        TeeOutputStream(PrintStream original, ByteArrayOutputStream capture) {
            this.original = original;
            this.capture = capture;
        }

        @Override
        public void write(int b) {
            original.write(b);
            capture.write(b);
        }

        @Override
        public void write(byte[] b, int off, int len) {
            original.write(b, off, len);
            capture.write(b, off, len);
        }
    }
}
