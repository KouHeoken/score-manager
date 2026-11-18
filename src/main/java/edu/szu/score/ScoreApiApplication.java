package edu.szu.score;

import edu.szu.score.api.AuthInterceptor;
import edu.szu.score.repository.StudentRepository;
import edu.szu.score.service.AuthService;
import edu.szu.score.service.ScoreStatistics;
import edu.szu.score.service.StudentManager;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * RESTful API 启动类（W11-I-ii）。原有的命令行入口 {@link Main} 保留不变，
 * 两者使用同一套 service / repository。
 */
@SpringBootApplication
public class ScoreApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(ScoreApiApplication.class, args);
    }

    /** 数据文件路径可用 --score.data.file=xxx 覆盖 */
    @Bean
    public StudentManager studentManager(@Value("${score.data.file:students.csv}") String filePath) {
        return new StudentManager(filePath);
    }

    /**
     * 以 StudentManager 的实时只读视图作为仓储，
     * 保证统计接口能读到 Controller 刚写入的最新成绩。
     */
    @Bean
    public StudentRepository studentRepository(StudentManager manager) {
        return manager::getAll;
    }

    @Bean
    public ScoreStatistics scoreStatistics(StudentRepository repository) {
        return new ScoreStatistics(repository);
    }

    /** 除登录外的 /api/** 均需要 Bearer 令牌 */
    @Bean
    public WebMvcConfigurer apiWebConfig(AuthService auth) {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                registry.addInterceptor(new AuthInterceptor(auth))
                        .addPathPatterns("/api/**")
                        .excludePathPatterns("/api/auth/login");
            }
        };
    }
}
