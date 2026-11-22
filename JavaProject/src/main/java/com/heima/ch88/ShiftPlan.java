/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：88-04
 * 课名：坐席排班：覆盖缺口计算
 * ------------------------------------------------------------
 * 知识点：
 *   - **话务曲线是双峰的**：**午峰（12-14 点）与晚峰（20-23 点）**，**均值排班两头都错**——**排班的本质是让「逐小时坐席数」贴着「逐小时所需坐席数」走**。
 *   - **每小时所需坐席用 Erlang C 反推**：**给定该小时话务量与目标 SL（20 秒/80%），搜索最小 N**——**88-03 的函数在这里被逐小时调用**。
 *   - **班次是覆盖矩阵的行**：**早班 9-16、中班 12-20、晚班 18-24**，**每小时在岗 = 覆盖它的班次人数之和**——**缺口 = 所需 − 在岗，负数就是断档时段**。
 *   - **缺口先补「覆盖窄的班次」**：**晚班只覆盖 6 小时但扛住晚峰**，**加 1 个人顶 6 个缺口小时**——**调班优先于加人**，**加人是最后的手段**。
 *   - **人时成本是排班的账**：**Σ(班次时长 × 人数)**，**双峰曲线的排班比全天均匀排班省 20% 以上**——**省钱不是砍人，是把人放到有话务的小时里**。
 *   - 易错点：全天均值排班峰值崩盘；缺口不看人时只看人数；班次重叠过密（峰值重复覆盖）；排班没留弹性 15 分钟交接；用日话务总量反推班次。
 * ============================================================
 */

package com.heima.ch88;

public class ShiftPlan {
    static final double AHT_MINUTES = 4;
    static final int[] HOURLY_CALLS = {15, 22, 30, 35, 25, 20, 17, 15, 20, 27, 37, 40, 30, 17};
    static final int OPEN_HOUR = 9;               // 9:00 起营，共 14 小时

    static double serviceLevel(double a, int n) {
        if (a / n >= 1) {
            return 0;
        }
        double e = 1;
        double sum = 1;
        for (int k = 1; k < n; k++) {
            e = e * a / k;
            sum += e;
        }
        e = e * a / n;
        double top = e / (1 - a / n);
        double pWait = top / (sum + top);
        return 1 - pWait * Math.exp(-(n - a) * 20 / (AHT_MINUTES * 60));
    }

    static int requiredAgents(double a) {
        int n = Math.max(1, (int) Math.ceil(a));
        while (serviceLevel(a, n) < 0.80) {
            n++;
        }
        return n;
    }

    static String hourLabel(int slot) {
        return (OPEN_HOUR + slot) + ":00-" + (OPEN_HOUR + slot + 1) + ":00";
    }

    public static void main(String[] args) {
        int slots = HOURLY_CALLS.length;
        int[] required = new int[slots];
        for (int i = 0; i < slots; i++) {
            double a = HOURLY_CALLS[i] * AHT_MINUTES / 60;
            required[i] = requiredAgents(a);
        }

        System.out.println("【1. 话务曲线：双峰（午峰 12-14 点、晚峰 20-23 点）】");
        for (int i = 0; i < slots; i++) {
            double a = HOURLY_CALLS[i] * AHT_MINUTES / 60;
            int h = OPEN_HOUR + i;
            String peak = h >= 19 ? "  <- 晚峰" : h >= 11 && h <= 13 ? "  <- 午峰" : "";
            System.out.printf("  %s  话务 %2d 通  A=%.2f  所需坐席 %d 人%s%n",
                    hourLabel(i), HOURLY_CALLS[i], a, required[i], peak);
        }

        System.out.println();
        System.out.println("【2. 三班次初始排班与覆盖矩阵】");
        int morning = 4, mid = 5, evening = 3;     // 早班 9-16、中班 12-20、晚班 18-24
        int[] coverage = new int[slots];
        for (int i = 0; i < slots; i++) {
            int h = OPEN_HOUR + i;
            if (h >= 9 && h < 16) {
                coverage[i] += morning;
            }
            if (h >= 12 && h < 20) {
                coverage[i] += mid;
            }
            if (h >= 18 && h < 24) {
                coverage[i] += evening;
            }
        }
        int totalGap = 0;
        for (int i = 0; i < slots; i++) {
            int gap = required[i] - coverage[i];
            totalGap += Math.max(0, gap);
            System.out.printf("  %s  所需 %d  在岗 %d  %s%n", hourLabel(i), required[i], coverage[i],
                    gap > 0 ? "缺口 " + gap + " 人" : "满足");
        }
        System.out.printf("  初始排班缺口合计 %d 人·小时（缺口集中在晚峰 20-22 点）%n", totalGap);

        System.out.println();
        System.out.println("【3. 调班优先于加人：晚班人数逐步上调直到缺口归零】");
        while (totalGap > 0) {
            evening++;
            for (int i = 0; i < slots; i++) {
                int h = OPEN_HOUR + i;
                if (h >= 18 && h < 24) {
                    coverage[i] += 1;
                }
            }
            totalGap = 0;
            for (int i = 0; i < slots; i++) {
                totalGap += Math.max(0, required[i] - coverage[i]);
            }
        }
        System.out.printf("  晚班 %d -> %d 人：晚峰 6 个小时每人补 1 份覆盖，性价比远高于全线加人%n",
                3, evening);
        for (int i = slots - 3; i < slots; i++) {
            System.out.printf("  %s  所需 %d  在岗 %d  %s%n", hourLabel(i), required[i], coverage[i],
                    coverage[i] >= required[i] ? "满足" : "缺口");
        }

        System.out.println();
        System.out.println("【4. 人时成本与灵敏度：排班的杠杆在「峰值高度」】");
        int morningHours = 7, midHours = 8, eveningHours = 6;
        int planCost = morningHours * morning + midHours * mid + eveningHours * evening;
        int flatStaff = maxOf(required);                // 全天均匀排班：按峰值配置
        int flatCost = flatStaff * slots;
        int planWaste = 0;
        int flatWaste = 0;
        for (int i = 0; i < slots; i++) {
            planWaste += coverage[i] - required[i];
            flatWaste += flatStaff - required[i];
        }
        System.out.printf("  双峰排班：早 %d×%dh + 中 %d×%dh + 晚 %d×%dh = %d 人·时（错配浪费 %d 人·时）%n",
                morning, morningHours, mid, midHours, evening, eveningHours, planCost, planWaste);
        System.out.printf("  均匀排班（按峰值 %d 人）：%d 人·时（错配浪费 %d 人·时）——本例曲线平缓（谷 3 峰 5），均匀反而更省%n",
                flatStaff, flatCost, flatWaste);
        System.out.println("  但灵敏度完全不同：峰值每 +1 人，均匀排班全天 +14 人·时，班次制只 +6~8 人·时——");
        System.out.println("  曲线越陡（真实大促谷 3 峰 10+），班次制的杠杆越大；曲线平缓时均匀排班就是最优解。");
    }

    static int maxOf(int[] arr) {
        int m = 0;
        for (int v : arr) {
            m = Math.max(m, v);
        }
        return m;
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 新增「峰值弹性班 20-23 点」按小时计酬（成本 1.5 倍），对比「晚班固定 6 人」与「弹性 3 人」的总成本。
 * 2. 把 SL 目标从 80% 提到 90%，重算全部 slot 的所需坐席与总人时，量化「每 10% 接通率的真实价格」。
 * 3. 思考题：班次之间 15 分钟交接重叠，覆盖矩阵怎么算重叠时段？重叠算冗余还是必要？
 * ============================================================
 */
