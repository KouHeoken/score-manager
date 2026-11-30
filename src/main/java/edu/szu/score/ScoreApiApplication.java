package edu.szu.score;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * RESTful API 启动类。
 *
 * <p>命令行入口仍然是 {@link Main}；本类只负责启动内嵌 Tomcat 并加载 Web 层。</p>
 */
@SpringBootApplication
public class ScoreApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(ScoreApiApplication.class, args);
    }
}
