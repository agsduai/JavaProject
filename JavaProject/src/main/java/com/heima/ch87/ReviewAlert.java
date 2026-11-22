/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：87-09
 * 课名：差评预警与舆情升级
 * ------------------------------------------------------------
 * 知识点：
 *   - **差评是商品质量的事后传感器**：**差评率突增往往先于退货率上涨**——**差评监控是最便宜的质量雷达**。
 *   - **滑动窗口是最朴素的实现**：**取最近 N 条评价算差评率**，**对比基线（历史均值）的 3 倍**——**比固定时间窗更稳定，评价稀疏的品不会空窗**。
 *   - **触发要带最低样本量**：**样本 < 10 不触发**——**3 条差评的 100% 没有统计意义**，**与 87-03 的 Wilson 是同一思想的两个实现**。
 *   - **舆情升级是另一条线**：**连续 3 条差评含同一敏感关键词（假货/安全事故）-> 立即工单**——**差评告警看的是「率」，舆情看的是「内容」，两条线并行**。
 *   - **告警要有恢复出口**：**窗口滑出后自动降级**，**工单处理后销案**——**只报警不销案的监控，三周后没人再点开**。
 *   - 易错点：固定时间窗在低量商品上空窗；无最低样本量误报；舆情关键词只查差评不查追评；告警没有分级（率超阈值与内容敏感同级）；窗口大小写死全品类一刀切。
 * ============================================================
 */

package com.heima.ch87;

public class ReviewAlert {
    static final int WINDOW = 10;             // 滑动窗口：最近 10 条
    static final double BASELINE = 0.08;      // 基线差评率 8%
    static final double ALERT_MULTIPLE = 3;   // 超基线 3 倍告警
    static final int MIN_SAMPLE = 10;         // 最低样本量
    static final int STREAK_FOR_INCIDENT = 3; // 连续 3 条敏感差评 -> 舆情工单

    record Event(String id, boolean bad, boolean fakeKeyword) {
    }

    public static void main(String[] args) {
        // 24 条评价流：第 3、11、13、15、18 条差评；第 21~23 条连续差评且含「假货」
        boolean[] bad = new boolean[24];
        boolean[] fake = new boolean[24];
        int[] badAt = {3, 11, 13, 15, 18, 21, 22, 23};
        for (int i : badAt) {
            bad[i - 1] = true;
        }
        for (int i = 21; i <= 23; i++) {
            fake[i - 1] = true;
        }

        System.out.println("【1. 监控规则】");
        System.out.printf("  滑动窗口最近 %d 条；差评率 >= 基线 %.0f%% 的 %.0f 倍且样本 >= %d -> 差评告警%n",
                WINDOW, BASELINE * 100, ALERT_MULTIPLE, MIN_SAMPLE);
        System.out.println("  连续 " + STREAK_FOR_INCIDENT + " 条差评含敏感词（假货/安全事故）-> 舆情工单（与差评告警并行的另一条线）");

        System.out.println();
        System.out.println("【2. 24 条评价流逐条推演（x=差评 .=好评）】");
        int firstAlert = -1;
        int alertCount = 0;
        int incidentAt = -1;
        int fakeStreak = 0;
        StringBuilder strip = new StringBuilder();
        for (int i = 0; i < 24; i++) {
            // 滑动窗口差评率
            if (i + 1 >= MIN_SAMPLE) {
                int windowBad = 0;
                for (int k = i - WINDOW + 1; k <= i; k++) {
                    if (bad[k]) {
                        windowBad++;
                    }
                }
                double rate = windowBad * 1.0 / WINDOW;
                boolean alert = rate >= BASELINE * ALERT_MULTIPLE;
                if (alert) {
                    if (firstAlert < 0) {
                        firstAlert = i + 1;
                    }
                    alertCount++;
                }
                // 舆情：连续敏感差评
                fakeStreak = bad[i] && fake[i] ? fakeStreak + 1 : 0;
                if (fakeStreak >= STREAK_FOR_INCIDENT && incidentAt < 0) {
                    incidentAt = i + 1;
                }
                if (i == WINDOW - 1 || alert || (i + 1) % 8 == 0 || fakeStreak >= 1) {
                    System.out.printf("  第 %2d 条：窗口差评 %d/%d = %5.1f%% %s%s%n",
                            i + 1, windowBad, WINDOW, rate * 100,
                            alert ? "-> 告警！" : "-> 正常",
                            fakeStreak >= 1 ? "（含敏感词连击 " + fakeStreak + "）" : "");
                }
            }
            strip.append(bad[i] ? 'x' : '.');
        }
        System.out.println("  评价序列（x=差评）：" + strip);

        System.out.println();
        System.out.println("【3. 结果：两条线各自的触发点】");
        System.out.printf("  差评告警：首次触发第 %d 条，持续 %d 个采样点（窗口差评率 30%%~50%%）%n", firstAlert, alertCount);
        System.out.printf("  舆情工单：第 %d 条触发（连续 %d 条差评含「假货」）-> 立即建单，与差评告警互不替代%n",
                incidentAt, STREAK_FOR_INCIDENT);
        System.out.println("  告警在第 15 条触发时只消耗了 3 条差评——等退货率涨起来，损失已经发生了一周。");
        System.out.println("  窗口滑出后差评率自然回落、告警自动降级；舆情工单要人工销案——监控有报警也要有出口。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把窗口从 10 条改成 20 条，重演 24 条流，观察告警触发点提前还是延后、误报率怎么变。
 * 2. 给舆情线加「追评中的敏感词也计数」，设计一个差评只被折叠但追评敏感的场景，说明为什么追评不能漏。
 * 3. 思考题：告警阈值「基线 ×3」对新品（基线样本不足）会失真——新品的基线该怎么定？借用同类目基线有什么风险？
 * ============================================================
 */
