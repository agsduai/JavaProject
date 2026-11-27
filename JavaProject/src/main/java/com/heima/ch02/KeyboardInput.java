/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 课号：2-09
 * 课名：键盘录入
 * ------------------------------------------------------------
 * 知识点：
 *   - Scanner 是 Java 提供的用于接收键盘录入的工具类。
 *   - 使用三步：① 导包 `import java.util.Scanner;`（写在 class 上面）；② 创建对象 `Scanner sc = new Scanner(System.in);`；③ 接收数据 `int num = sc.nextInt();`。
 *   - 常用方法：nextInt() 收整数、nextDouble() 收小数、next() 收字符串。
 *   - 录入前先打印一句提示语，告诉用户该输入什么。
 *   - 易错点：忘记导包、漏写 System.in 都会编译报错。
 * ============================================================
 */

package com.heima.ch02;

import java.util.Scanner;

// ==================== 示例代码 ====================

// 1. 导包：告诉程序Scanner在util包下

public class KeyboardInput {
    public static void main(String[] args) {
//        // 2. 创建Scanner对象
//        Scanner sc = new Scanner(System.in);
//        // 3. 接收整数
//        System.out.println("请输入一个整数：");
//        int num = sc.nextInt();
//        // 接收小数
//        System.out.println("请输入一个小数：");
//        double num2 = sc.nextDouble();
//        // 把录入的数据输出
//        System.out.println("您录入的整数是：" + num);
//        System.out.println("您录入的小数是：" + num2);
        Scanner sc = new Scanner(System.in);
//        String input = sc.nextLine();
//        System.out.println("我今年: " + input + "岁");
//
//        int a = sc.nextInt();
//        int b = sc.nextInt();
//        double c = sc.nextDouble();
//        System.out.println(a);
//        System.out.println(b);
//        System.out.println(c);

        System.out.println("请输入姓名");
        String name = sc.nextLine();
        System.out.println("请输入年龄");
        int age = sc.nextInt();
        System.out.println("请输入身高（米）");
        double height = sc.nextDouble();
        System.out.println("姓名：" + name + " | 年龄：" + age + " | 身高：" + height + "m");

    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 录入你的年龄，输出"我今年XX岁"。
 * 2. 依次录入两个整数和一个小数，分三行输出它们的值。
 * 3. 挑战：依次录入姓名（字符串）、年龄（整数）、身高（小数），输出一张个人名片，格式：`姓名：张三 | 年龄：18 | 身高：1.75m`。
 * ============================================================
 */
