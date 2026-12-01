/*
W9-I
*/
package edu.szu.score.repository;

import edu.szu.score.model.Student;
import java.util.List;

/**
 * 学生数据仓储接口
 * 用于隔离底层数据来源（文件、数据库、内存等）
 */
public interface StudentRepository {
    /**
     * 读取全部学生数据
     */
    List<Student> readAll();

    /**
     * 把整表学生数据写回数据源（覆盖式写入）。
     *
     * <p>用 default 方法而非抽象方法，是为了兼容把本接口当函数式接口使用的旧代码
     * （Menu 的 lambda 与测试 Stub）；只读实现无需改动即可继续编译。</p>
     *
     * @throws UnsupportedOperationException 当前实现不支持写入时抛出
     */
    default void saveAll(List<Student> students) {
        throw new UnsupportedOperationException("当前 StudentRepository 实现不支持写入");
    }
}