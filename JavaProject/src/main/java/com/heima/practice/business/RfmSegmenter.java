/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 89-01
 * 课名：RFM 分层与人群策略
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】按最近购买、频次、金额三个维度各打 1~5 分，组合成 8 类客户（重要价值/保持/发展/挽留等），输出每个用户的层级与对应运营建议。
 *   - 【考核点】RFM 打分、8 类分层、策略映射、边界说明
 *   - 【易错点】分箱阈值拍脑袋；只打总分不分层；策略与层级对不上
 *   - 【提示】各维先按阈值打分，再用“是否 ≥4”组合成 8 类；不同层级给不同动作（维护/唤醒/提频/提客单）
 * ============================================================
 */

package com.heima.practice.business;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.List;

public class RfmSegmenter {
    record EntUser(String id, int recencyDays, int frequency, long moneyFen) {
    }

    static int scoreRecency(int days) {
        if (days <= 7) {
            return 5;
        }
        if (days <= 30) {
            return 4;
        }
        if (days <= 90) {
            return 3;
        }
        if (days <= 180) {
            return 2;
        }
        return 1;
    }

    static int scoreFrequency(int frequency) {
        if (frequency >= 10) {
            return 5;
        }
        if (frequency >= 5) {
            return 4;
        }
        if (frequency >= 3) {
            return 3;
        }
        if (frequency >= 2) {
            return 2;
        }
        return 1;
    }

    static int scoreMoney(long moneyFen) {
        if (moneyFen >= 500_000) {
            return 5;
        }
        if (moneyFen >= 200_000) {
            return 4;
        }
        if (moneyFen >= 100_000) {
            return 3;
        }
        if (moneyFen >= 50_000) {
            return 2;
        }
        return 1;
    }

    static String segment(int r, int f, int m) {
        boolean highR = r >= 4;
        boolean highF = f >= 4;
        boolean highM = m >= 4;
        if (highR && highF && highM) {
            return "重要价值客户（维护，给专属权益）";
        }
        if (!highR && highF && highM) {
            return "重要保持客户（唤醒，防流失）";
        }
        if (highR && !highF && highM) {
            return "重要发展客户（提频，推复购）";
        }
        if (!highR && !highF && highM) {
            return "重要挽留客户（回访，发大额券）";
        }
        if (highR && highF && !highM) {
            return "一般价值客户（提客单，推高价品）";
        }
        if (!highR && highF && !highM) {
            return "一般保持客户（低成本触达）";
        }
        if (highR && !highF && !highM) {
            return "一般发展客户（引导二次购买）";
        }
        return "一般挽留客户（低预算触达）";
    }

    public static void main(String[] args) {
        List<EntUser> users = List.of(
                new EntUser("u1", 3, 12, 600_000),
                new EntUser("u2", 120, 8, 300_000),
                new EntUser("u3", 20, 1, 250_000),
                new EntUser("u4", 200, 2, 60_000));
        for (EntUser user : users) {
            int r = scoreRecency(user.recencyDays());
            int f = scoreFrequency(user.frequency());
            int m = scoreMoney(user.moneyFen());
            System.out.printf("%-4s R=%d F=%d M=%d -> %s%n", user.id(), r, f, m, segment(r, f, m));
        }
        System.out.println("结论：RFM 只用于分层与预算分配，具体动作仍要结合品类与生命周期");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把“是否 ≥4”改成“≥3”，重算四个用户的分层，说明阈值如何影响人群规模与运营成本。
 * 2. 给分层加“生命周期”过滤：新客 30 天内不参与流失挽留，验证规则冲突时谁优先。
 * 3. 挑战：设计 RFM 的月度更新与人群下发流程：离线算分、标签写入、推送频控，说明每一步的失败兜底。
 * ============================================================
 */
