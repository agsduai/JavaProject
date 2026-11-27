/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 88-01
 * 课名：Erlang C 排班反推坐席数
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】用 Erlang C 递推计算等待概率与 20 秒接通率，给定 λ、AHT 与目标 SL 反推最小坐席数，并验证未满负荷时加人的边际收益递减。
 *   - 【考核点】Erlang C 递推、SL 公式、最小坐席反推、边际收益
 *   - 【易错点】N! 直接算溢出；ρ≥1 还继续算；把等待概率当接通率
 *   - 【提示】先递推 A^k/k!，再算 A^n/n! × n/(n-A)；SL = 1 - P_wait × e^(-(n-A)×目标秒/AHT秒)
 * ============================================================
 */

package com.heima.practice.business;

// ==================== 示例代码 ====================

public class ErlangCScheduler {
    static double waitProbability(int agents, double traffic) {
        if (agents <= traffic) {
            return Double.NaN;
        }
        double term = 1.0;
        double sum = 1.0;
        for (int k = 1; k < agents; k++) {
            term = term * traffic / k;
            sum += term;
        }
        double top = term * traffic / (agents - traffic);
        return top / (sum + top);
    }

    static double serviceLevel(int agents, double traffic, double ahtMinutes, double targetSeconds) {
        double wait = waitProbability(agents, traffic);
        return 1 - wait * Math.exp(-(agents - traffic) * targetSeconds / (ahtMinutes * 60));
    }

    public static void main(String[] args) {
        double callsPerHour = 90;
        double ahtMinutes = 4;
        double targetSeconds = 20;
        double traffic = callsPerHour * ahtMinutes / 60;
        System.out.printf("话务量 A = %.1f Erlang（%.0f 通/小时 × %.0f 分钟）%n",
                traffic, callsPerHour, ahtMinutes);

        int minAgents = -1;
        for (int agents = (int) Math.ceil(traffic) + 1; agents <= 20; agents++) {
            double wait = waitProbability(agents, traffic);
            double sl = serviceLevel(agents, traffic, ahtMinutes, targetSeconds);
            System.out.printf("  坐席 %2d：等待概率 %5.1f%%，20 秒接通率 %5.1f%%%n",
                    agents, wait * 100, sl * 100);
            if (minAgents < 0 && sl >= 0.80) {
                minAgents = agents;
            }
        }
        System.out.println("目标 SL≥80% 的最小坐席：" + minAgents + " 人");
        System.out.println("ρ = A/N 必须 < 100%，否则排队必然发散，排班直接拒绝");
        System.out.println("边际收益：N=7→8 等待率降约 26 个百分点，N=9→10 只降约 9 个百分点");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把话务量涨到 16 Erlang（240 通/小时），重算最小坐席，验证“坐席数不是线性增长”。
 * 2. AHT 从 4 分钟降到 3 分钟（话术优化），重算 N=8 的等待概率与 SL，说明和“加人”相比哪个更划算。
 * 3. 挑战：考虑 20% 用户等 30 秒就挂断（放弃率），说明 Erlang C 假设的偏差与修正思路。
 * ============================================================
 */
