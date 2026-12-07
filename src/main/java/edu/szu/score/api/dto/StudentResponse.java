/*
W14-I-i
响应 DTO：只暴露 API 契约字段，不把领域实体 Student 直接序列化给调用方。
*/
package edu.szu.score.api.dto;

import edu.szu.score.model.Student;

/** 学生管理接口的统一响应数据。 */
public record StudentResponse(int id, String name, int chinese, int math, int english,
                              int total, double average) {

    public static StudentResponse from(Student student) {
        return new StudentResponse(student.getId(), student.getName(),
                student.getChinese(), student.getMath(), student.getEnglish(),
                student.getTotal(), student.getAverage());
    }
}
