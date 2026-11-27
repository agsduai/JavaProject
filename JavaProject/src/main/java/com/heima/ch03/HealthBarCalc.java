/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 课号：3-02
 * 课名：练习：游戏血条计算
 * ------------------------------------------------------------
 * 知识点：
 *   - 练习1：游戏角色当前血量 100，本回合受到 45 点伤害，计算剩余血量，若小于等于 0 输出"角色阵亡"，否则输出当前血量
 *   - 练习2：键盘录入当前血量，低于等于总血量 100 的 30% 时输出"血量危险"，否则输出"状态良好"
 *   - 游戏数值的本质就是变量运算：扣血写作 `blood = blood - hurt`
 *   - if 只在条件成立时执行，所以"阵亡"和"存活"两种情况要写成两个互补的 if
 *   - 比较"是否阵亡"用 `blood <= 0`，注意临界值 0 也要算进去
 * ============================================================
 */

package com.heima.ch03;

// ==================== 示例代码 ====================

import java.util.Scanner;

public class HealthBarCalc {
    public static void main(String[] args) {
//        // 角色初始血量
//        int blood = 100;
//        // 本回合受到的伤害
//        int hurt = 45;
//        System.out.println("受到 " + hurt + " 点伤害");
//        // 扣血：剩余血量 = 原血量 - 伤害
//        blood = blood - hurt;
//        // 判断角色是否阵亡
//        if (blood <= 0) {
//            System.out.println("角色阵亡");
//        }
//        // 没有阵亡时打印当前状态
//        if (blood > 0) {
//            System.out.println("角色存活，当前血量为 " + blood);
//        }
        int blood = 100;
//        int hurt1 = 20;
//        blood = blood - hurt1;
//        if (blood > 0){
//            System.out.println("当前血量为" + blood);
//        }else {
//            System.out.println("角色阵亡");
//        }
//        int hurt2 = 50;
//        blood =  blood - hurt2;
//        if (blood > 0){
//            System.out.println("当前血量为" + blood);
//        }else {
//            System.out.println("角色阵亡");
//        }
//
//        if (blood < 30) {
//            System.out.println("当前血量为" + blood + "血量危险，请及时治疗");
//        }else {
//            System.out.println("当前血量为" + blood + "状态良好");
//        }
        Scanner sc = new Scanner(System.in);
        System.out.println("请输入受到的伤害值：");
        int hurt = sc.nextInt();
        blood = blood - hurt;
        // 区间判断要闭合：<=0 / 1~30 / 31~70 / >70，逐段收窄避免端点漏判
        if (blood <= 0) {
            System.out.println("阵亡");
        } else if (blood <= 30) {
            System.out.println("残血，快撤退");
        } else if (blood <= 70) {
            System.out.println("受伤");
        } else {
            System.out.println("血量健康");
        }

    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 键盘录入当前血量（总血量 100），小于等于 30 时输出"血量危险，请及时治疗"，否则输出"状态良好"。例如输入 25 输出：血量危险，请及时治疗。
 * 2. 角色初始血量 100，连续受到两波伤害（用变量 hurt1、hurt2 表示），每波伤害后都判断一次角色是否阵亡，未阵亡则打印当前血量。
 * 3. 变形：键盘录入受到的伤害值（初始血量 100），扣血后血量小于等于 0 输出"阵亡"，1~30 输出"残血，快撤退"，31~70 输出"受伤"，大于 70 输出"血量健康"。
 * ============================================================
 */
