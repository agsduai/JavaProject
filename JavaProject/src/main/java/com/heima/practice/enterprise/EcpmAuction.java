/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 69-01
 * 课名：eCPM 排序与 GSP 计费
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】按 eCPM = 出价 × CTR × 1000 对三条广告排序，输出第一名，并按 GSP 规则用第二名 eCPM 计费；说明为什么不是按第一名自己的出价扣费。
 *   - 【考核点】eCPM 计算、排序、GSP 计费、机制解释
 *   - 【易错点】用出价直接排序（忽略 CTR）；按自己的出价计费；把分与元混用
 *   - 【提示】统一用“分”计算 eCPM；GSP 下第一名的计费由第二名的 eCPM 决定，而不是自己的出价
 * ============================================================
 */

package com.heima.practice.enterprise;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.List;

public class EcpmAuction {
    record EntBid(String ad, long bidFen, double ctr) {
    }

    public static void main(String[] args) {
        List<EntBid> bids = List.of(
                new EntBid("A-品牌", 300, 0.02),
                new EntBid("B-效果", 120, 0.08),
                new EntBid("C-低价", 60, 0.10));

        List<EntBid> ranked = new ArrayList<>(bids);
        ranked.sort((a, b) -> Double.compare(
                b.bidFen() * b.ctr(), a.bidFen() * a.ctr()));

        System.out.println("按 eCPM 排序：");
        for (EntBid bid : ranked) {
            System.out.printf("  %-6s 出价 %-4d 分  CTR %.2f  eCPM %.1f 分%n",
                    bid.ad(), bid.bidFen(), bid.ctr(), bid.bidFen() * bid.ctr() * 1000);
        }

        double winnerEcpm = ranked.get(0).bidFen() * ranked.get(0).ctr() * 1000;
        double secondEcpm = ranked.get(1).bidFen() * ranked.get(1).ctr() * 1000;
        System.out.printf("第一名 %s 的 eCPM：%.1f 分%n", ranked.get(0).ad(), winnerEcpm);
        System.out.printf("GSP 计费：按第二名的 eCPM %.1f 分计（不是自己的出价）%n", secondEcpm);
        System.out.println("原因：按自己的出价计费会鼓励压价，按下一名计费让出价接近真实价值");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把 C 的 CTR 改成 0.03 重算排序，说明“提价”和“提 CTR”哪个更能拿到曝光。
 * 2. 实现“预算约束”：A 的日预算只够 500 次曝光，超出后把它降到第二，输出新的排序与计费。
 * 3. 挑战：对比 GFP（按自己出价计费）与 GSP 的平台收入与广告主激励，说明为什么实际系统多用 GSP 或 VCG。
 * ============================================================
 */
