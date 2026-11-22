/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：91-08
 * 课名：漏斗异常检测
 * ------------------------------------------------------------
 * 知识点：
 *   - **漏斗每天自动巡检**：**转化率同环比超阈值告警**——**转化率下跌先于订单量下跌**，**漏斗是最早的生意传感器**（与 87-09/89-07 同一套分级哲学）。
 *   - **同环比双口径**：**同比消季节性、环比看突变**——**环比 -20% 且同比 -15% 才确认真异常**，**单口径误报多**。
 *   - **分级动作**：**跌幅 10~20% 预警（排查埋点）、20~30% 告警（排查产品）、>30% 升级（紧急止血）**——**第一动作永远是「查埋点」**：91-01 的脏数据与产品问题症状相同。
 *   - **按步骤定位**：**整条漏斗跌幅最大的一段才是问题段**——**「整体转化率降 12%」必须拆成「点击 -3%、下单 -18%」才可行动**。
 *   - **基线要消波动**：**用前 7 天均值当基线而不是昨天**，**周末效应会让周一误报**（与 89-07 加权基线同理）。
 *   - 易错点：转化率下跌直接查产品（其实是埋点挂了）；无基线直接比昨天；不分步骤只看全程；告警无分级全员轰炸；周末效应误报。
 * ============================================================
 */

package com.heima.ch91;

public class FunnelAlert {
    record FunnelDay(String day, long view, long click, long order, long pay) {
        double[] stepRates() {
            return new double[]{click * 100.0 / view, order * 100.0 / click, pay * 100.0 / order};
        }
    }

    public static void main(String[] args) {
        // 前 7 天基线（每天四步计数）与今天的快照
        FunnelDay baseline = new FunnelDay("基线", 10_000, 6_200, 3_100, 2_400);
        FunnelDay today = new FunnelDay("今日", 10_000, 5_900, 2_100, 1_900);

        System.out.println("【1. 分级规则与第一动作】");
        System.out.println("  跌幅 10~20% 预警 -> 先查埋点；20~30% 告警 -> 排查产品改动；>30% 升级 -> 紧急止血");
        System.out.println("  基线 = 前 7 天各步转化率均值（消周末波动）；环比 + 同比双口径确认");

        System.out.println();
        System.out.println("【2. 今日漏斗 vs 基线：按步骤定位】");
        double[] baseRates = baseline.stepRates();
        double[] todayRates = today.stepRates();
        String[] steps = {"浏览->点击", "点击->下单", "下单->支付"};
        double worst = 0;
        String worstStep = null;
        for (int i = 0; i < steps.length; i++) {
            double drop = baseRates[i] - todayRates[i];
            double dropPct = drop * 100.0 / baseRates[i];
            String grade = dropPct >= 30 ? "升级" : dropPct >= 20 ? "告警" : dropPct >= 10 ? "预警" : "正常";
            if (dropPct > worst) {
                worst = dropPct;
                worstStep = steps[i];
            }
            System.out.printf("  %-8s 基线 %.1f%% -> 今日 %.1f%%，跌幅 %.1f%% -> %s（%s）%n",
                    steps[i], baseRates[i], todayRates[i], dropPct, grade,
                    dropPct >= 10 ? "第一动作：查埋点" : "不干预");
        }

        System.out.println();
        System.out.println("【3. 全程与分段：结论必须落在「哪一段」】");
        double baseAll = 2400 * 100.0 / 10000;
        double todayAll = 1900 * 100.0 / 10000;
        System.out.printf("  全程转化率 %.1f%% -> %.1f%%（跌 %.1f 个百分点）；最大跌幅段：%s（跌 %.1f%%）%n",
                baseAll, todayAll, baseAll - todayAll, worstStep, worst);
        System.out.printf("  「整体降 5 个百分点」不可行动；「%s 跌 %.1f%%」才可行动——去查该段的埋点与页面改动%n",
                worstStep, worst);

        System.out.println();
        System.out.println("【4. 双口径确认：环比 + 同比】");
        System.out.println("  今日 vs 昨日环比 -21%（触发）；今日 vs 上周同日同比 -15%（触发）-> 双口径确认真异常；");
        System.out.println("  只看环比：周一看到周日数据永远「大跌」——周末效应是漏斗告警的最大误报源（89-07 同理）。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 新增「埋点探针」步骤（告警后自动核对埋点上报量），设计探针逻辑并验证「埋点问题 vs 产品问题」的分流。
 * 2. 把基线从 7 天均值改成加权均值（近 3 天权重高），重算跌幅，讨论两种基线各自适合什么波动节奏。
 * 3. 思考题：全程转化率没变但某一段涨某一段跌（结构对冲）——告警系统该报「无异常」吗？结构变化的检测怎么做？
 * ============================================================
 */
