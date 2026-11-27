/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 课号：2-23
 * 课名：三元运算符
 * ------------------------------------------------------------
 * 知识点：
 *   - 三元运算符格式：`关系表达式 ? 值1 : 值2`。
 *   - 表达式为 true 时取值1，为 false 时取值2，整体有运算结果。
 *   - 结果必须有"去处"：赋值给变量或直接打印，单独写会编译报错。
 *   - 冒号两边的数据类型要与接收变量兼容。
 *   - 可以嵌套求三个数的最大值，但多层嵌套可读性差，不建议。
 *   - 典型场景：两数比大小、奇偶判断、真假二选一。
 * ============================================================
 */

package com.heima.ch02;

// ==================== 示例代码 ====================

import java.util.Scanner;

public class TernaryOperator {
    public static void main(String[] args) {
        // 三元运算符：关系表达式 ? 值1 : 值2
        int a = 25;
        int b = 31;
        // a > b 成立取a，不成立取b
        int max = a > b ? a : b;
        System.out.println("较大值：" + max);   // 31
        // 结果也可以直接打印
        System.out.println(a > 0 ? "正数" : "非正数");
        // 判断奇偶：余数为0是偶数
        System.out.println(a % 2 == 0 ? "偶数" : "奇数");
        Scanner sc = new Scanner(System.in);
        System.out.println("请输入第一个整数：");
        int first = sc.nextInt();
        System.out.println("请输入第二个整数：");
        int second = sc.nextInt();
        System.out.println("较大值：" + (first > second ? first : second));

        // 练习3：嵌套三元求三个数的最大值
        System.out.println("请输入第三个整数：");
        int third = sc.nextInt();
        int maxOfThree = (first > second ? first : second) > third
                ? (first > second ? first : second) : third;
        System.out.println("三个数中的最大值：" + maxOfThree);
        System.out.println(first % 2 == 0 ? "第一个数是偶数" : "第一个数是奇数");

    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 用三元运算符求 25 和 31 两个整数中的较大值并输出。
 * 2. 录入两个整数，用三元运算符输出其中的较大值。
 * 3. 挑战：录入一个整数，用三元运算符输出"偶数"或"奇数"；再用嵌套的三元运算符求录入的三个整数中的最大值并输出。
 * ============================================================
 */
