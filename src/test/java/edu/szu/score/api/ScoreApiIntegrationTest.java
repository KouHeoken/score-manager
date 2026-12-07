package edu.szu.score.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 端到端验证 W11-I-i 的 12 个接口，并验证 W14 审定契约（Result 包装 + 状态码语义）。 */
@SpringBootTest(properties = "score.data.file=target/api-smoke-students.csv")
@AutoConfigureMockMvc
class ScoreApiIntegrationTest {

    /** 仅用于制造“未预期异常”，验证兜底 handler 记 error 且响应体不泄漏堆栈 */
    @TestConfiguration
    static class BoomConfig {
        @Bean
        BoomController boomController() {
            return new BoomController();
        }
    }

    @RestController
    static class BoomController {
        @GetMapping("/api/test/boom")
        public String boom() {
            throw new IllegalStateException("内部故障：不应回显给调用方");
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    /** 每次测试运行从空数据文件开始，保证用例幂等 */
    @BeforeAll
    static void cleanDataFile() throws IOException {
        Files.deleteIfExists(Path.of("target/api-smoke-students.csv"));
    }

    private String login() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"account\":\"teacher\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("data").get("token").asText();
    }

    @Test
    @DisplayName("认证 + 录入 + 成绩单 + 修改审计 + 退出 + 删除 1001 的完整链路")
    void endToEndFlow() throws Exception {
        String token = login();
        String auth = "Bearer " + token;

        // 未带令牌访问被拦截
        mockMvc.perform(get("/api/reports/students"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));

        // ① 录入：只写成绩，不计修改
        mockMvc.perform(post("/api/students/2021150101/scores")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentName\":\"张三\",\"courseName\":\"语文\",\"score\":90}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true));
        mockMvc.perform(get("/api/statistics/students/2021150101/score-modifications")
                        .header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(0));

        // ② 成绩单与平均分
        mockMvc.perform(get("/api/reports/students/2021150101").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.studentName").value("张三"))
                .andExpect(jsonPath("$.data.chinese").value(90))
                .andExpect(jsonPath("$.data.average").value(30.0));

        // ⑤ 修改：唯一触发 ⑧⑨ 副作用的接口
        mockMvc.perform(patch("/api/students/2021150101/scores/语文")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"score\":95}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.beforeScore").value(90))
                .andExpect(jsonPath("$.data.afterScore").value(95))
                .andExpect(jsonPath("$.data.modificationCount").value(1));

        mockMvc.perform(get("/api/statistics/score-modifications").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].studentId").value(2021150101))
                .andExpect(jsonPath("$.data[0].count").value(1));
        mockMvc.perform(get("/api/students/2021150101/score-change-logs").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].operator").value("teacher"))
                .andExpect(jsonPath("$.data[0].courseName").value("语文"));

        // ⑦ 在线人数随登录/退出变化
        mockMvc.perform(get("/api/auth/online-teachers/count").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(1));

        // ⑥ 删除 1001：先建后删，204 无响应体
        mockMvc.perform(post("/api/students/1001/scores")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentName\":\"待测学生\",\"courseName\":\"数学\",\"score\":80}"))
                .andExpect(status().isCreated());
        mockMvc.perform(delete("/api/students/1001").header("Authorization", auth))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        mockMvc.perform(get("/api/reports/students/1001").header("Authorization", auth))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
        // 审计数据不因删除而丢失
        mockMvc.perform(get("/api/students/1001/score-change-logs").header("Authorization", auth))
                .andExpect(status().isOk());

        // 退出后令牌失效
        mockMvc.perform(post("/api/auth/logout").header("Authorization", auth))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/auth/online-teachers/count").header("Authorization", auth))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("课程报告、排序、错误码、字段级错误与文本输出")
    void reportsAndValidation() throws Exception {
        String auth = "Bearer " + login();

        // DTO @Valid：成绩越界 -> 400 + errors[score]
        mockMvc.perform(post("/api/students/2021150202/scores")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentName\":\"李四\",\"courseName\":\"数学\",\"score\":101}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errors[0].field").value("score"))
                .andExpect(jsonPath("$.errors[0].message", containsString("100")));

        // 非法课程名属于业务参数错误，仍由全局 handler -> 400
        mockMvc.perform(post("/api/students/2021150202/scores")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentName\":\"李四\",\"courseName\":\"物理\",\"score\":80}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        // ③ 列表按平均分降序
        MvcResult all = mockMvc.perform(get("/api/reports/students").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn();
        String body = all.getResponse().getContentAsString();
        var data = objectMapper.readTree(body).get("data");
        double first = data.get(0).get("average").asDouble();
        double last = data.get(data.size() - 1).get("average").asDouble();
        org.junit.jupiter.api.Assertions.assertTrue(first >= last);

        // ④ JSON 报告含结构化统计字段
        mockMvc.perform(get("/api/reports/courses/语文").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.courseName").value("语文"))
                .andExpect(jsonPath("$.data.gradeDistribution.excellent").isNumber())
                .andExpect(jsonPath("$.data.reportText", containsString("成绩报告")));

        // ④ text/plain 直接返回报告文本（契约特例，仍为 200）
        mockMvc.perform(get("/api/reports/courses/语文").header("Authorization", auth)
                        .accept(MediaType.TEXT_PLAIN))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("【统计信息】")));

        mockMvc.perform(post("/api/auth/logout").header("Authorization", auth))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("P22 框架异常：405/415/JSON 解析/类型不匹配/系统异常都返回 Result")
    void frameworkExceptionsKeepStatusCodeAndUseResult() throws Exception {
        String auth = "Bearer " + login();

        // 405 方法不支持，不能被兜底吞成 500
        mockMvc.perform(get("/api/auth/login"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.success").value(false));

        // 415 媒体类型不支持
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("teacher"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.success").value(false));

        // JSON 解析失败 -> 400 + Result，而不是 500 错误页
        mockMvc.perform(post("/api/students")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errors[0].field").value("request"));

        // 路径参数类型错误 -> 400
        mockMvc.perform(get("/api/students/abc").header("Authorization", auth))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        // 缺少必填字段 -> 400 + field
        mockMvc.perform(post("/api/students")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":9,\"chinese\":60,\"math\":60,\"english\":60}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("name"));

        // 未预期异常 -> 500 + 统一 Result，响应体不泄漏内部信息
        mockMvc.perform(get("/api/test/boom").header("Authorization", auth))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("服务器内部错误"));
    }
}
