/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 课号：2-11
 * 课名：键盘录入练习-BMI
 * ------------------------------------------------------------
 * 知识点：
 *   - 考查内容：nextDouble() 接收小数、BMI 公式实现、结果输出。
 *   - 思路：录入身高（米）与体重（公斤）-> `bmi = weight / (height * height)` -> 拼接输出。
 *   - 提示语中写清单位，避免用户输错单位。
 *   - 易错点：忘记给 height * height 加小括号会导致运算顺序错误。
 * ============================================================
 */

package com.heima.ch02;

import java.util.Scanner;

// ==================== 示例代码 ====================

public class BmiInput {
    public static void main(String[] args) {
        // 创建Scanner对象
        Scanner sc = new Scanner(System.in);
        // 录入身高（单位：米）
//        System.out.println("请输入您的身高（米）：");
//        double height = sc.nextDouble();
        System.out.println("请输入您的身高(cm)");
        double height = sc.nextDouble();
        height  = height / 100;
        // 录入体重（单位：公斤）
        System.out.println("请输入您的体重（公斤）：");
        double weight = sc.nextDouble();
        // 计算BMI：体重除以身高的平方
        double bmi = weight / (height * height);
        //计算标准体重
        double bbmi = height * height * 22;
        // 输出结果
        System.out.println("身高" + height + "米、体重" + weight + "公斤的BMI指数为：" + bmi);
        System.out.println(bbmi);
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 录入身高（米）与体重（公斤），输出 BMI 指数。
 * 2. 在第 1 题基础上，额外输出"标准体重"，标准体重 = 身高 × 身高 × 22。
 * 3. 挑战：录入身高时改用厘米（如 175），程序中先换算成米再计算 BMI，输出格式：`身高175cm，体重70.0kg，BMI为22.86`。
 * ============================================================
 */
