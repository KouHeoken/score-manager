-- W13-I-i
-- 按第13周AI日志审定方案：从 CSV 迁移到 MySQL 的建表语句（MySQL 8 / MariaDB 10.2+ 兼容）
-- 约定：成绩记在 enrollment 上；学生用 deleted_at 做逻辑删除；名额扣减靠条件 UPDATE + 唯一约束兜底。

CREATE TABLE IF NOT EXISTS student (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '代理主键，仅用于内部关联',
    student_no  VARCHAR(32)  NOT NULL COMMENT '学号，业务唯一键',
    name        VARCHAR(64)  NOT NULL COMMENT '姓名',
    deleted_at  DATETIME     NULL     COMMENT '逻辑删除时间，NULL 表示在册',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_student_no (student_no),
    CHECK (name <> '')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS course (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    course_name VARCHAR(64) NOT NULL COMMENT '课程名，唯一',
    capacity    INT         NOT NULL COMMENT '总容量',
    remaining   INT         NOT NULL COMMENT '剩余名额，由条件 UPDATE 维护',
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_course_name (course_name),
    CHECK (capacity > 0),
    CHECK (remaining >= 0 AND remaining <= capacity)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS enrollment (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    student_id  BIGINT       NOT NULL,
    course_id   BIGINT       NOT NULL,
    score       DECIMAL(5,2) NULL     COMMENT '该生该课成绩，未出成绩为 NULL',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_student_course (student_id, course_id),
    KEY idx_enrollment_course (course_id),
    CONSTRAINT fk_enrollment_student FOREIGN KEY (student_id) REFERENCES student (id),
    CONSTRAINT fk_enrollment_course  FOREIGN KEY (course_id)  REFERENCES course (id),
    CHECK (score IS NULL OR (score >= 0 AND score <= 100))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS score_change_log (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    enrollment_id BIGINT       NOT NULL,
    old_score     DECIMAL(5,2) NULL,
    new_score     DECIMAL(5,2) NULL,
    operator      VARCHAR(64)  NOT NULL,
    changed_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_change_enrollment (enrollment_id),
    CONSTRAINT fk_change_enrollment FOREIGN KEY (enrollment_id) REFERENCES enrollment (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
