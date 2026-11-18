package edu.szu.score.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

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

/** 端到端验证 W11-I-i 设计文档中的 12 个接口及其副作用边界。 */
@SpringBootTest(properties = "score.data.file=target/api-smoke-students.csv")
@AutoConfigureMockMvc
class ScoreApiIntegrationTest {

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
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    @DisplayName("认证 + 录入 + 成绩单 + 修改审计 + 退出 + 删除 1001 的完整链路")
    void endToEndFlow() throws Exception {
        String token = login();
        String auth = "Bearer " + token;

        // 未带令牌访问被拦截
        mockMvc.perform(get("/api/reports/students"))
                .andExpect(status().isUnauthorized());

        // ① 录入：只写成绩，不计修改
        mockMvc.perform(post("/api/students/2021150101/scores")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentName\":\"张三\",\"courseName\":\"语文\",\"score\":90}"))
                .andExpect(status().isCreated());
        mockMvc.perform(get("/api/statistics/students/2021150101/score-modifications")
                        .header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0));

        // ② 成绩单与平均分
        mockMvc.perform(get("/api/reports/students/2021150101").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentName").value("张三"))
                .andExpect(jsonPath("$.chinese").value(90))
                .andExpect(jsonPath("$.average").value(30.0));

        // ⑤ 修改：唯一触发计数与日志的接口
        mockMvc.perform(patch("/api/students/2021150101/scores/语文")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"score\":95}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.beforeScore").value(90))
                .andExpect(jsonPath("$.afterScore").value(95))
                .andExpect(jsonPath("$.modificationCount").value(1));

        mockMvc.perform(get("/api/statistics/score-modifications").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].studentId").value(2021150101))
                .andExpect(jsonPath("$[0].count").value(1));
        mockMvc.perform(get("/api/students/2021150101/score-change-logs").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].operator").value("teacher"))
                .andExpect(jsonPath("$[0].courseName").value("语文"));

        // ⑦ 在线人数随登录/退出变化
        mockMvc.perform(get("/api/auth/online-teachers/count").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(1));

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
                .andExpect(status().isNotFound());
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
    @DisplayName("课程报告、排序、错误码与文本输出")
    void reportsAndValidation() throws Exception {
        String auth = "Bearer " + login();

        // 成绩越界 -> 400
        mockMvc.perform(post("/api/students/2021150202/scores")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentName\":\"李四\",\"courseName\":\"数学\",\"score\":101}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        // 非法课程名 -> 400
        mockMvc.perform(post("/api/students/2021150202/scores")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentName\":\"李四\",\"courseName\":\"物理\",\"score\":80}"))
                .andExpect(status().isBadRequest());

        // ③ 列表按平均分降序
        MvcResult all = mockMvc.perform(get("/api/reports/students").header("Authorization", auth))
                .andExpect(status().isOk())
                .andReturn();
        String body = all.getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertTrue(body.trim().startsWith("["));
        double first = objectMapper.readTree(body).get(0).get("average").asDouble();
        double last = objectMapper.readTree(body).get(objectMapper.readTree(body).size() - 1).get("average").asDouble();
        org.junit.jupiter.api.Assertions.assertTrue(first >= last);

        // ④ JSON 报告含结构化统计字段
        mockMvc.perform(get("/api/reports/courses/语文").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courseName").value("语文"))
                .andExpect(jsonPath("$.gradeDistribution.excellent").isNumber())
                .andExpect(jsonPath("$.reportText", containsString("成绩报告")));

        // ④ text/plain 直接返回报告文本
        mockMvc.perform(get("/api/reports/courses/语文").header("Authorization", auth)
                        .accept(MediaType.TEXT_PLAIN))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("【统计信息】")));

        mockMvc.perform(post("/api/auth/logout").header("Authorization", auth))
                .andExpect(status().isNoContent());
    }
}
