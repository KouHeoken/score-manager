package edu.szu.score.service;

import edu.szu.score.api.dto.ApiModels.ChangeLog;
import edu.szu.score.api.dto.ApiModels.ModificationCount;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * ⑧⑨ 成绩修改的审计数据：累计修改次数 + 每次修改的操作日志。
 *
 * <p>数据只在 {@link #record(int, String, String, int, int)} 中写入，
 * 该方法由 StudentCommandService 的“修改成绩”流程唯一调用；
 * 录入成绩、查询、删除学生都不会产生记录。学生主记录被删除后，
 * 这里的历史数据仍保留，满足审计要求。</p>
 */
@Service
public class ScoreModificationService {

    private final ConcurrentHashMap<Integer, AtomicInteger> counts = new ConcurrentHashMap<>();
    private final List<LogEntry> logs = Collections.synchronizedList(new ArrayList<>());

    /**
     * 记录一次成绩修改，返回该学生修改后的累计次数。
     *
     * @param studentId   学号
     * @param operator    操作人账号（由认证拦截器解析出的当前登录教师）
     * @param courseName  规范课程名
     * @param beforeScore 修改前成绩
     * @param afterScore  修改后成绩
     */
    public int record(int studentId, String operator, String courseName,
                      int beforeScore, int afterScore) {
        int count = counts.computeIfAbsent(studentId, k -> new AtomicInteger()).incrementAndGet();
        logs.add(new LogEntry(studentId, operator, Instant.now(), courseName, beforeScore, afterScore));
        return count;
    }

    /** 指定学生的累计修改次数；从未修改返回 0 */
    public int countOf(int studentId) {
        AtomicInteger counter = counts.get(studentId);
        return counter == null ? 0 : counter.get();
    }

    /** 全部学生的累计修改次数，按学号升序 */
    public List<ModificationCount> allCounts() {
        return counts.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> new ModificationCount(entry.getKey(), entry.getValue().get()))
                .toList();
    }

    /** 指定学号的操作日志，按时间倒序（ISO-8601 时间字符串可直接排序） */
    public List<ChangeLog> logsOf(int studentId) {
        synchronized (logs) {
            return logs.stream()
                    .filter(entry -> entry.studentId == studentId)
                    .sorted(Comparator.comparing(LogEntry::time).reversed())
                    .map(entry -> new ChangeLog(entry.studentId, entry.operator, entry.time.toString(),
                            entry.courseName, entry.beforeScore, entry.afterScore))
                    .toList();
        }
    }

    private record LogEntry(int studentId, String operator, Instant time,
                            String courseName, int beforeScore, int afterScore) {
    }
}
