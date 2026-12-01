/*
W13-I-i
把 src/main/resources/schema.sql 读出来逐条执行，供建表步骤与测试复用。
 */
package edu.szu.score.jdbc;

import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** 加载并执行审定后的 DDL。 */
public final class DatabaseSchema {

    private DatabaseSchema() {
    }

    public static List<String> statements() {
        try {
            String sql = new ClassPathResource("w13-schema.sql").getContentAsString(StandardCharsets.UTF_8);
            List<String> result = new ArrayList<>();
            for (String raw : sql.split(";")) {
                List<String> lines = new ArrayList<>();
                for (String line : raw.split("\\R")) {
                    String trimmed = line.strip();
                    if (!trimmed.isEmpty() && !trimmed.startsWith("--")) {
                        lines.add(trimmed);
                    }
                }
                if (!lines.isEmpty()) {
                    result.add(String.join(" ", lines));
                }
            }
            return result;
        } catch (IOException e) {
            throw new IllegalStateException("读取 schema.sql 失败", e);
        }
    }

    public static void create(JdbcTemplate jdbc) {
        for (String statement : statements()) {
            jdbc.execute(statement);
        }
    }
}
