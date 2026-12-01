package edu.szu.score.service;

import edu.szu.score.model.Student;

import java.util.List;
import java.util.Optional;

/**
 * 学生管理业务契约。
 *
 * <p>只声明“能做什么”和失败语义，不暴露 HTTP、文件、数据库等实现细节。
 * 查不到一律用 {@link Optional#empty()} 表达；学号重复用 {@code false}；
 * 参数非法抛 {@link IllegalArgumentException}；数据源故障抛 {@link IllegalStateException}。</p>
 */
public interface StudentService {

    /** 查询全部学生；nameKeyword 为 null/空白时不过滤 */
    List<Student> listAll(String nameKeyword);

    /** 按学号查询；查不到返回 empty */
    Optional<Student> findById(int id);

    /** 新增学生；学号已存在返回 false，不覆盖原记录 */
    boolean add(Student student);

    /** 部分更新：name/成绩为 null 表示保持原值；查不到返回 empty */
    Optional<Student> update(int id, String name, Integer chinese, Integer math, Integer english);

    /** 更新单科成绩，课程名支持中文/数字/英文别名；查不到返回 empty */
    Optional<Student> updateScore(int id, String course, int score);

    /** 删除学生；返回被删学生，查不到返回 empty */
    Optional<Student> deleteById(int id);
}
