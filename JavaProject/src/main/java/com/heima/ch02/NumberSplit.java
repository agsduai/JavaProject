/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 课号：2-13
 * 课名：运算符练习-数值拆分
 * ------------------------------------------------------------
 * 知识点：
 *   - 考查内容：/ 整除与 % 取余的配合使用。
 *   - 拆分套路：个位 = `num % 10`；十位 = `num / 10 % 10`；百位 = `num / 100`。
 *   - 思路："除 10"砍掉个位、"对 10 取余"取出个位，两个动作组合就能拆任意位数。
 *   - 该套路可以推广到四位、五位数的拆分。
 *   - 易错点：`num / 10 % 10` 是先除后余，不要写成 `num % 10 / 10`（结果恒为 0）。
 * ============================================================
 */

package com.heima.ch02;

// ==================== 示例代码 ====================

import java.util.Scanner;

public class NumberSplit {
    public static void main(String[] args) {
//        // 待拆分的三位数
//        int num = 587;
//        // 个位：对10取余
//        int ge = num % 10;
//        // 十位：先除以10去掉个位，再对10取余
//        int shi = num / 10 % 10;
//        // 百位：直接除以100
//        int bai = num / 100;
//        // 输出拆分结果
//        System.out.println(num + "的个位：" + ge);
//        System.out.println(num + "的十位：" + shi);
//        System.out.println(num + "的百位：" + bai);
//        int num = 1234;
//        int ge = num % 10;
//        int shi = (num / 10) %10;
//        int bai = (num / 100) %10;
//        int qian = num / 1000;
//        System.out.println("千：" + qian + "百" + bai + "十" + shi + "个" +ge);
        Scanner sc = new Scanner(System.in);
//        System.out.println("请输入你要倒叙的三个数字");
//        int num = sc.nextInt();
//        int ge = num % 10;
//        int shi = num / 10 % 10;
//        int bai = num / 100;
//        System.out.println(ge+" "+shi+" "+bai);
        System.out.println("请输入一个五位数：");
        int num = sc.nextInt();
        int ge = num % 10;              // 个位
        int firstDigit = num / 10000;   // 万位（首位）
        System.out.println(firstDigit + " + " + ge + " = " + (firstDigit + ge));

    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把整数 4567 拆分并输出它的千位、百位、十位、个位。
 * 2. 录入一个三位数，把它的三个数字倒序输出，如输入 325，输出"5 2 3"。
 * 3. 挑战：录入一个五位数，输出其首位数字与末位数字之和，如输入 72345，输出"7 + 5 = 12"。
 * ============================================================
 */
