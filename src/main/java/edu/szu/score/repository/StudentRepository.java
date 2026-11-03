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
}