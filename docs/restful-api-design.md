# score-manager RESTful API 接口设计

> 设计稿：W11-1（仅接口设计，不含实现代码）
> 本轮提示词按要求未写入源码注释。

## 1. 已实现功能核对

先对照当前控制台版代码，确认每个需求的落点：

| 需求 | 当前代码对应能力 | 结论 |
| --- | --- | --- |
| ① 录入单条成绩记录 | `Student` 构造器与 setter 已做 0~100 校验；`StudentManager.add(Student)` 一次录入三科，`updateScore` 可按单科更新 | 部分实现：底层校验和写入具备，但缺少“单条成绩记录”的 Web 入口，需新增 POST 并在服务层适配 |
| ② 按学号查成绩单 | `StudentManager.findById` + `Student.getChinese/getMath/getEnglish/getAverage` | 可组合实现，但当前无独立“成绩单”返回方法，需新增只读报告端点 |
| ③ 全部学生成绩单排序 | `ScoreStatistics.getRankedStudents()` 按总分降序、同分按学号升序 | 已实现排序逻辑；三科固定时平均分 = 总分 / 3，故降序等价，Web 层只需改返回“平均分”字段 |
| ④ 课程成绩报告 | `getSingleCourseScores`、`calculateStats`、`calculateGradeDistribution`、`printCourseReport` | 统计逻辑已实现；当前只向控制台打印，Web 化需改为结构化返回并附可读报告文本 |
| ⑤ 修改单科成绩 | `StudentManager.updateScore(int id, String courseName, int score)`，非法分数由 setter 抛异常 | 已实现；修改次数与操作日志属于新增副作用，由 API 层编排 |
| ⑥ 删除学号 1001 | `StudentManager.removeById(1001)` | 已实现；Web 化映射为 DELETE 并返回 204 |
| ⑦ 教师登录 / 在线人数 | 当前无教师、会话、计数器概念 | 新增；账号由管理员预置，系统不提供自助注册 |
| ⑧ 成绩修改累计次数 | 当前无计数 | 新增；仅随 ⑤ 累加 |
| ⑨ 成绩修改操作日志 | 当前无日志 | 新增；仅随 ⑤ 追加，按学号查询 |

## 2. 通用约定

- 统一前缀：`/api`；默认 `application/json`，时间使用 ISO-8601。
- 课程名 `courseName` 取值为 `语文` / `数学` / `英语`；沿用 `ScoreStatistics.courseName(String)` 的规范化能力，兼容 `1/2/3`、`chinese/math/english` 写法。
- 成绩必须在 0~100；非法值返回 400，不属于成功响应。
- 除登录接口外，所有接口均需携带 `Authorization: Bearer <token>`。
- **未提供的接口**：不提供 `POST /api/auth/register` 或任何教师自助注册入口。
- **副作用归属**：查询类接口一律只读；只有 ⑤ 会增加修改次数并写操作日志；只有登录 / 登出（及令牌过期）会改变在线教师人数；① 录入不计入“修改”。

## 3. 接口清单

| 需求 | 现状 | 方法 | 路径 | 成功状态码 | 职责边界 |
| --- | --- | --- | --- | --- | --- |
| ① 录入一条成绩记录 | 部分实现 | `POST` | `/api/students/{studentId}/scores` | `201 Created` | 请求体含 `studentName`、`courseName`、`score`。仅录入/新增该生该科成绩：学号不存在时以给定姓名建生，其余两科初始化为 0；该生该科已有记录时返回 409 并引导改用 PATCH。只负责写入成绩，不增加修改次数、不写操作日志。底层对应 `StudentManager.add` / `updateScore` 与 `Student` 的 0~100 校验。 |
| ② 按学号查成绩单 | 可组合实现 | `GET` | `/api/reports/students/{studentId}` | `200 OK` | 只读返回该生学号、姓名、三科成绩与平均分。不做跨学生查询、不排序、不生成课程报告；找不到学号返回 404。对应 `findById` + 各成绩 getter + `getAverage`。 |
| ③ 全部学生成绩单列表 | 已实现排序逻辑 | `GET` | `/api/reports/students` | `200 OK` | 只读返回全部学生的成绩单列表，按平均分降序、平均分相同按学号升序；空列表返回空数组。不输出课程报告文本、不修改数据。对应 `ScoreStatistics.getRankedStudents()`（总分降序等价于平均分降序）。 |
| ④ 查询课程成绩报告 | 统计已实现，输出需 Web 化 | `GET` | `/api/reports/courses/{courseName}` | `200 OK` | 返回该科成绩列表（按成绩降序）、平均分 / 最高分 / 最低分 / 及格率、五档等级分布，并附可读的 `reportText` 字段；默认 JSON，`Accept: text/plain` 时可直接返回报告文本。只读，不修改成绩、不触发统计副作用。对应 `getSingleCourseScores` + `calculateStats` + `calculateGradeDistribution`。 |
| ⑤ 修改某生某科成绩 | 已实现 | `PATCH` | `/api/students/{studentId}/scores/{courseName}` | `200 OK` | 请求体仅含 `score`，校验 0~100；更新后返回明确处理结果（学号、课程名、修改前/后成绩、累计修改次数）。**这是唯一会增加修改次数并写入操作日志的接口**；不创建或删除学生。对应 `StudentManager.updateScore`。 |
| ⑥ 删除学号 1001 | 已实现 | `DELETE` | `/api/students/1001` | `204 No Content` | 仅删除学号 1001 的学生主记录，无响应体。为保留审计证据，该生的修改次数与操作日志不级联删除（可归档保留）；重复删除按 404 处理。对应 `StudentManager.removeById(1001)`。 |
| ⑦ 教师登录 | 新增 | `POST` | `/api/auth/login` | `200 OK` | 请求体含 `account`、`password`；校验管理员预置账号，成功后签发令牌并使在线教师人数 +1。失败返回 401；不创建账号、不读取或修改成绩数据。 |
| ⑦ 教师退出 | 新增 | `POST` | `/api/auth/logout` | `204 No Content` | 需有效令牌；使令牌失效并使在线教师人数 -1，重复退出不再递减；无响应体。不改变成绩数据。 |
| ⑦ 在线教师人数 | 新增 | `GET` | `/api/auth/online-teachers/count` | `200 OK` | 只读返回当前在线教师人数；本身无副作用。人数仅由登录、登出或令牌过期改变；需有效令牌访问。 |
| ⑧ 修改次数（全部学生） | 新增 | `GET` | `/api/statistics/score-modifications` | `200 OK` | 只读返回所有学生各自的成绩修改累计次数；数据仅由 ⑤ 累加；不返回操作明细、不影响成绩数据。 |
| ⑧ 修改次数（指定学生） | 新增 | `GET` | `/api/statistics/students/{studentId}/score-modifications` | `200 OK` | 只读返回指定学号的累计修改次数，从未修改则返回 0；与上面的汇总接口同源，不产生副作用。 |
| ⑨ 按学号查询修改历史 | 新增 | `GET` | `/api/students/{studentId}/score-change-logs` | `200 OK` | 只读返回该学号的成绩修改历史，每条含操作人账号、操作时间、课程名、修改前成绩、修改后成绩，按时间倒序。记录仅由 ⑤ 追加；学生主记录被删除后日志仍保留，可经归档查询。 |

## 4. 副作用边界小结

- **无副作用**：②、③、④、⑦在线人数、⑧、⑨ 均为只读查询。
- **写成绩但不记修改**：① 只录入成绩，不计入 ⑧、不写入 ⑨。
- **写成绩且记修改**：⑤ 是唯一同时触发 ⑧ 累加与 ⑨ 日志追加的接口。
- **只改在线人数**：⑦登录 / 退出（及令牌过期）只影响在线教师计数，不碰成绩数据。
- **删除范围**：⑥ 只删学生主记录；统计计数与审计日志按审计要求保留，避免证据丢失。
