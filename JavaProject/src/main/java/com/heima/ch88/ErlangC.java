/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：88-03
 * 课名：排队论与 Erlang C
 * ------------------------------------------------------------
 * 知识点：
 *   - **话务中心是排队论的经典场景**：**话务量 A = 到达率 λ × 平均处理时长 AHT**（单位 Erlang）——**90 通/小时 × 4 分钟 = 6 Erlang：6 个坐席满负荷才扛得住**。
 *   - **Erlang C 给出「等待概率」**：**P(等待) = [A^N/(N!·(1−A/N))] / [Σ_{k<N} A^k/k! + A^N/(N!·(1−A/N))]**，**递推计算避免 N! 溢出**——**它是排班与接通率承诺的数学底座**。
 *   - **多加一个坐席的边际收益递减**：**N=7 等待率 61.4%、N=8 35.7%、N=9 19.6%**——**从 7 到 9 只加了 2 个人，等待率掉了 42 个百分点**；**再往上加就平了**。
 *   - **服务水平是「N 秒内接通的比例」**：**SL = 1 − P_wait × e^(−(N−A)·AWT/AHT)**——**20 秒目标下 N=9 才到 84.7%**，**坐席数承诺要用这个公式反推**。
 *   - **ρ = A/N 必须小于 1**：**负荷率超 100% 的排班在数学上必然崩盘**——**Erlang C 直接无法收敛，这是排班算法的第一道校验**。
 *   - 易错点：N! 直接算溢出（要递推）；AHT 含话后处理时长才算真实负荷；λ 用平均而不是分时段峰值；ρ >= 1 还继续算；承诺接通率不看 SL 只看等待率。
 * ============================================================
 */

package com.heima.ch88;

public class ErlangC {
    static final double ARRIVALS_PER_HOUR = 90;   // 到达率 λ
    static final double AHT_MINUTES = 4;          // 平均处理时长（含话后处理）
    static final double AWT_SECONDS = 20;         // 目标等待时间

    static double offeredLoad() {
        return ARRIVALS_PER_HOUR * AHT_MINUTES / 60;   // 90 × 4/60 = 6 Erlang
    }

    // Erlang C：递推 e_k = A^k/k!，避免 N! 溢出
    static double waitProbability(double a, int n) {
        if (a / n >= 1) {
            return 1;                              // 负荷率超 100%，必然排队崩盘
        }
        double e = 1;                              // e_0
        double sum = 1;                            // Σ A^k/k! (k=0..N-1)
        for (int k = 1; k < n; k++) {
            e = e * a / k;
            sum += e;
        }
        e = e * a / n;                             // e_N
        double top = e / (1 - a / n);
        return top / (sum + top);
    }

    static double serviceLevel(double a, int n) {
        double pWait = waitProbability(a, n);
        double ahtSec = AHT_MINUTES * 60;
        return 1 - pWait * Math.exp(-(n - a) * AWT_SECONDS / ahtSec);
    }

    public static void main(String[] args) {
        double a = offeredLoad();
        System.out.println("【1. 话务量：A = λ × AHT】");
        System.out.printf("  到达率 %.0f 通/小时 × AHT %.0f 分钟 = %.0f Erlang（%.0f 个坐席满负荷才能扛住）%n",
                ARRIVALS_PER_HOUR, AHT_MINUTES, a, a);
        System.out.println("  AHT 必须含话后处理（工单录入、小结）：只算通话时长的排班永远缺人。");

        System.out.println();
        System.out.println("【2. Erlang C：坐席数与等待概率】");
        System.out.printf("  %-6s %8s %10s %12s%n", "坐席数", "负荷率ρ", "等待概率", "20s 内接通率");
        int[] seatCounts = {6, 7, 8, 9, 10};
        for (int n : seatCounts) {
            System.out.printf("  %-6d %7.1f%% %9.1f%% %11.1f%%%n",
                    n, a / n * 100, waitProbability(a, n) * 100, serviceLevel(a, n) * 100);
        }

        System.out.println();
        System.out.println("【3. 边际收益递减：多加一个人的价值】");
        for (int n = 7; n <= 9; n++) {
            double drop = waitProbability(a, n - 1) - waitProbability(a, n);
            System.out.printf("  坐席 %d -> %d：等待概率下降 %.1f 个百分点%s%n",
                    n - 1, n, drop * 100,
                    n == 8 ? "（边际收益最大的一段）" : n == 9 ? "（开始趋平）" : "");
        }
        System.out.println("  排班的价值区间就在这段陡坡上：6 Erlang 的团队配 8~9 人最划算，配 12 人是浪费。");

        System.out.println();
        System.out.println("【4. 反推最小坐席数：20 秒内接通 80%】");
        int n = (int) Math.ceil(a);
        while (serviceLevel(a, n) < 0.80) {
            n++;
        }
        System.out.printf("  目标 SL >= 80%%：从 %d 起，最少需要 %d 个坐席（SL = %.1f%%）%n",
                (int) Math.ceil(a), n, serviceLevel(a, n) * 100);
        System.out.println("  这个反推就是 88-04 排班的核心函数：每小时话务不同，所需坐席数逐小时变化。");

        System.out.println();
        System.out.println("【5. 校验：负荷率 >= 100% 直接拒绝】");
        System.out.printf("  A = %.0f，N = 6：ρ = 100%% -> 等待概率 %.0f（排班校验：拒绝这种配置）%n",
                a, waitProbability(a, 6) * 100);
        System.out.println("  ρ >= 1 的班表在数学上必崩：排队长度无限增长，接通率归零——第一道校验就拦住。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 大促洪峰 λ 涨到 240 通/小时（A=16 Erlang），重算 20s/80% 目标的最小坐席数，验证坐席不是线性涨到 24。
 * 2. 把 AHT 从 4 分钟降到 3 分钟（话术优化），重算 N=8 的等待概率与 SL，量化「缩时长」和「加人」哪个划算。
 * 3. 思考题：Erlang C 假设先到先服务、无放弃——真实队列里有 20% 用户等 30 秒就挂断，放弃率如何修正排班？
 * ============================================================
 */
