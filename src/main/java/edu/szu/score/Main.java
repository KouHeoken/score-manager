/*
W6-V
编写Main.java，调用前面的方法，把它们接成一个能跑的程序

W9-Ex
将 StudentManager 中的 runMenu() 和相关命令行操作的方法独立成一个类，隔离 StudentManager 和 ScoreStatistics ，让它们分别被 Menu 单独调用。

 */
package edu.szu.score;

import edu.szu.score.service.StudentManager;
import edu.szu.score.ui.Menu;

public class Main {
    public static void main(String[] args) {
        // 创建数据管理器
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