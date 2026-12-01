/*
W6-V
编写Main.java，调用前面的方法，把它们接成一个能跑的程序

W9-Ex
将 StudentManager 中的 runMenu() 和相关命令行操作的方法独立成一个类，隔离 StudentManager 和 ScoreStatistics ，让它们分别被 Menu 单独调用。

 */
/*
W11-0-i
@scene#54:"代码开发" 项目简介：这是一个AI编程的Maven Java项目。这是一个命令行学生成绩管理系统 score-manager，已经实现了学生类（Student）的定义、学生的存储和增删改查（StudentManager）、成绩统计（ScoreStatistics）、命令行菜单（Menu）、文件读写（StudentRepository等）。
前情提要：这个项目的代码全部由AI编写——网页对话AI生成，我搬运整理代码。每轮对话的提示词和序号都保留在源码注释里，顺序为 W6-W8-Exp2-W9
你的任务：现在需要你大篇幅修改代码。
- **Student类**：的字段course1~3改名为 chinese、math、english，其他所有涉及到的代码做相应修改
- **ScoreStatistics、FileStudentRepository**：修改文件读写格式，约定`students.csv`、`passing.csv`每行格式："学号\t姓名\t语文成绩\t数学成绩\t英语成绩\n"
- **StudentManager类**：1. 成绩统计功能搬移到ScoreStatistics类，并且使功能基于`ScoreStatistics.repository`；2. 默认构造方法通过StudentRepository读取数据；3. 新增写入文件方法，把学生信息输出到`students.csv`，格式如上文所述
- **Menu、Main**：根据上述改动按需修改
- **test相关**：`StudentManager.java`重命名为`StudentManagerTest.java`；为 StudentManager、ScoreStatistics 重新编写测试代码
其他要求：
- `pom.xml` 不要修改
- 所有`.java`文件开头的注释（即以前的提示词）保留
- 本轮的提示词以注释的形式写到`Main.java`
- 任务结束时，详细叙述你所做的事
 */
/*
W11-0-ii
修改：
- `StudentManager.repository` is not used. 证明它的作用，否则删除它
- 所有类的所有方法：如果使用了`int courseNo`参数，改为`String courseName`
- `.gitignore`添加`.workbuddy`，并判断是否有其他需要添加的文件
其他要求：
对于本轮和以后的每轮对话，把提示词追加注释到源代码顶部。如果没有指明，则写到`Main.java`
 */
/*
W12-II-i
@scene#54:"代码开发" 根据上一轮审定的“类+层+注解+依赖（写接口还是具体类）+公开方法+返回类型与失败语义”设计方案，分别实现 StudentController、StudentService、StudentServiceImpl、StudentRepository、FileStudentRepository 这5个类，把原来“承担了全部学生管理功能”的 StudentController 拆成 Controller、Service、Repository 三层，层与层之间依赖接口（构造器注入），保持原有 HTTP 端点与状态码语义不变。保留所有 .java 文件顶部原有提示词注释，本轮提示词追加到 Main.java。
 */
/*
W12-II-ii
@scene#54:"代码开发" 新增一个 InMemoryStudentRepository，用来换实现，验证分层是否真的隔离了变化
 */
package edu.szu.score;

import edu.szu.score.service.StudentManager;
import edu.szu.score.ui.Menu;

public class Main {
    public static void main(String[] args) {
        // 默认构造方法通过 StudentRepository 从 students.csv 读取数据
        StudentManager manager = new StudentManager();

        // 如果带 --demo 可以预置数据
        if (args.length > 0 && "--demo".equalsIgnoreCase(args[0])) {
            manager.add(new edu.szu.score.model.Student(2021150001, "张三", 90, 85, 78));
            manager.add(new edu.szu.score.model.Student(2021150002, "李四", 60, 70, 80));
            manager.add(new edu.szu.score.model.Student(2021150003, "王五", 100, 100, 100));
            System.out.println("已预置 3 条演示数据。");
        }

        // 将 manager 注入 Menu，并启动菜单
        Menu menu = new Menu(manager);
        menu.runMenu();
    }
}
