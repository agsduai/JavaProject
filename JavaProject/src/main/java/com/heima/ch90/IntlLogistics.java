/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：90-06
 * 课名：国际物流与 ETA 分位
 * ------------------------------------------------------------
 * 知识点：
 *   - **跨境物流是四段链**：**头程（国内仓->口岸）24h + 干线（口岸->海外）120h + 清关 24h + 尾程 48h**——**每段独立波动，ETA 不是单点数字**。
 *   - **ETA 要给分位不给均值**：**均值 9 天，90 分位 12 天**——**承诺写均值，一成用户永远失望**（与 84-05 的 90 分位承诺同一原则）。
 *   - **清关是最不确定的一段**：**查验 +72h**，**波动主要来自这里**——**分位数分布要单独为清关建模**。
 *   - **分段 ETA 是可解释的**：**每段给用户「当前在哪一段」**——**比「还有 X 天」更安抚（与 84-07 轨迹时间线同思想）**。
 *   - **国际段的合并规则不同**：**段与段之间换承运主体**，**轨迹按「段 + 节点等级」合并**——**84-07 的合并器加一段维度即可复用**。
 *   - 易错点：ETA 用均值承诺；四段 ETA 简单相加不取分位；清关查验不建模；分段轨迹丢段；跨境单用国内 SLA 考核。
 * ============================================================
 */

package com.heima.ch90;

public class IntlLogistics {
    record Leg(String name, int hours) {
    }

    static final Leg[] LEGS = {
            new Leg("头程（国内仓 -> 口岸）", 24),
            new Leg("干线（口岸 -> 海外）", 120),
            new Leg("清关", 24),
            new Leg("尾程（海外仓 -> 用户）", 48)};

    public static void main(String[] args) {
        int etaMean = 0;
        for (Leg leg : LEGS) {
            etaMean += leg.hours();
        }
        System.out.println("【1. 四段链与均值 ETA】");
        for (Leg leg : LEGS) {
            System.out.printf("  %-18s %3d 小时（%.0f 天）%n", leg.name(), leg.hours(), leg.hours() / 24.0);
        }
        System.out.printf("  均值 ETA = %d 小时 = %.0f 天%n", etaMean, etaMean / 24.0);

        System.out.println();
        System.out.println("【2. 波动建模：30 笔历史订单的签收天数分位】");
        int[] samples = {8, 8, 9, 9, 9, 9, 10, 10, 10, 10, 11, 11, 11, 11, 11, 11,
                12, 12, 12, 12, 12, 12, 13, 13, 13, 13, 14, 14, 15, 16};
        int p50 = samples[(int) Math.round(samples.length * 0.5) - 1];
        int p90 = samples[(int) Math.ceil(samples.length * 0.9) - 1];
        System.out.printf("  样本 30 笔：P50 = %d 天，P90 = %d 天%n", p50, p90);
        System.out.printf("  中位数 %d 天承诺 -> %d%% 用户失望；承诺 P90 = %d 天 -> 90%% 用户在承诺内收货%n",
                samples[samples.length / 2], 10, p90);
        System.out.println("  清关查验 +3 天是长尾主因：波动建模要单独给清关段加重权。");

        System.out.println();
        System.out.println("【3. 分段进度：用户可解释的 ETA】");
        int elapsedHours = 160;                    // 已走 160 小时
        int remain = elapsedHours;
        String current = null;
        for (Leg leg : LEGS) {
            if (remain >= leg.hours()) {
                remain -= leg.hours();
            } else {
                current = leg.name();
                break;
            }
        }
        System.out.printf("  已走 %d 小时 -> 当前段：%s，剩余 %d 小时（均值口径）%n",
                elapsedHours, current, etaMean - elapsedHours);
        System.out.println("  「包裹在清关段」比「还有 2 天」更安抚——分段进度是跨境物流体验的关键。");

        System.out.println();
        System.out.println("【4. 与国内 SLA 的区别】");
        System.out.println("  国内承诺「48h 达」用 84-05 分位；跨境承诺「P90 天数 + 段位查询」——");
        System.out.println("  跨境单绝不套用国内 48h SLA 考核：量级差 5 倍，考核错位会让物流团队动作变形。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把清关查验（+72h）的发生率设为 15%，用蒙特卡洛模拟 30 笔估算 P90，对比本题静态样本。
 * 2. 给分段进度加「段内子节点」（干线中的转口港），设计节点等级表并复用 84-07 合并器。
 * 3. 思考题：海外仓直发（跳过头程与清关）与口岸直邮两种模式的 ETA 分布差异，怎么影响「承诺时效」的定价？
 * ============================================================
 */
