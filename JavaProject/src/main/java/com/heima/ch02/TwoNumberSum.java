/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 课号：2-10
 * 课名：键盘录入练习-两数之和
 * ------------------------------------------------------------
 * 知识点：
 *   - 考查内容：Scanner 三步流程的完整使用、int 接收数据、算术运算与拼接输出。
 *   - 思路：先打印提示语 -> nextInt() 接收第一个数 -> nextInt() 接收第二个数 -> 定义 sum 保存 a + b。
 *   - 输出建议带上原始数据：`a + " + " + b + " = " + sum`，方便核对。
 *   - 易错点：两个变量名不能相同；提示语和接收顺序要一一对应。
 * ============================================================
 */

package com.heima.ch02;

import java.util.Scanner;

// ==================== 示例代码 ====================

public class TwoNumberSum {
    public static void main(String[] args) {
//        // 创建Scanner对象
//        Scanner sc = new Scanner(System.in);
//        // 录入第一个整数
//        System.out.println("请输入第一个整数：");
//        int a = sc.nextInt();
//        // 录入第二个整数
//        System.out.println("请输入第二个整数：");
//        int b = sc.nextInt();
//        // 计算两数之和
//        int sum = a + b;
//        // 输出完整算式与结果
//        System.out.println(a + " + " + b + " = " + sum);
//
//        int sum2 = a - b;
//        System.out.println(a + " - " + b + " = " + sum2);
//
//        int sum3 = a * b;
//        System.out.println(a + " * " + b + " = " + sum3);

        Scanner sc = new Scanner(System.in);
//        System.out.println("请输入第一个小数");
//        double a = sc.nextDouble();
//        System.out.println("请输入第二个小数");
//        double b = sc.nextDouble();
//        double sum = a+b;
//        System.out.println(a + "+" + b + "=" + sum);

        System.out.println("请录入商品单价（元）：");
        double unitPrice = sc.nextDouble();
        System.out.println("请录入数量：");
        int count = sc.nextInt();
        double total = unitPrice * count;
        System.out.println("单价" + unitPrice + "元，购买" + count + "件，总价" + total + "元");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 录入两个整数，输出它们的和、差、积三个结果。
 * 2. 录入两个小数，输出它们的和。
 * 3. 挑战：录入商品单价（小数）与购买数量（整数），输出总价，格式如：`单价25.5元，购买3件，总价76.5元`。
 * ============================================================
 */
