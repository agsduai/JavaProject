/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 58-01
 * 课名：规则引擎求值与命中链
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】实现按优先级求值的规则引擎：规则含最小金额门槛、加分与拦截动作，求值后输出命中链、总分、是否拦截与原因，并说明优先级冲突时以谁为准。
 *   - 【考核点】规则建模、优先级排序、短路执行、可解释输出
 *   - 【易错点】按插入顺序执行而不是优先级；拦截后仍继续跑后面的规则；只输出最终结果不输出命中链
 *   - 【提示】先按 priority 降序排序，命中即记录；block 规则命中后立即 break，最高优先级的拦截规则说了算
 * ============================================================
 */

package com.heima.practice.enterprise;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.List;

public class RuleEngineEvaluator {
    record EntRule(String name, int priority, long minAmountFen, boolean block, int scoreDelta) {
    }

    record EntDecision(List<String> hits, boolean blocked, int score, String reason) {
    }

    static EntDecision evaluate(long amountFen, int baseScore, List<EntRule> rules) {
        List<String> hits = new ArrayList<>();
        boolean blocked = false;
        int score = baseScore;
        String reason = "通过";

        List<EntRule> sorted = new ArrayList<>(rules);
        sorted.sort((a, b) -> Integer.compare(b.priority(), a.priority()));
        for (EntRule rule : sorted) {
            if (amountFen < rule.minAmountFen()) {
                continue;
            }
            hits.add(rule.name());
            score += rule.scoreDelta();
            if (rule.block()) {
                blocked = true;
                reason = rule.name();
                break;
            }
        }
        return new EntDecision(hits, blocked, score, reason);
    }

    public static void main(String[] args) {
        List<EntRule> rules = List.of(
                new EntRule("超额拦截", 100, 1_000_000, true, 100),
                new EntRule("大额交易", 90, 500_000, false, 30),
                new EntRule("夜间高频", 70, 100_000, false, 20));
        long[] amounts = {9_900, 300_000, 600_000, 1_200_000};
        for (long amount : amounts) {
            EntDecision d = evaluate(amount, 50, rules);
            System.out.printf("金额 %-9d 命中 %-30s 分数 %-4d 拦截 %-5s 原因 %s%n",
                    amount, d.hits(), d.score(), d.blocked(), d.reason());
        }
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给规则加“生效时间窗口”（startSec/endSec），求值时跳过未生效规则，并说明优先级与时间窗冲突时以谁为准。
 * 2. 实现“可解释求值”：输出每条命中规则的分数增量，验证总分 = 初始分 + 增量之和。
 * 3. 挑战：把规则链改成决策表（条件 × 动作矩阵），与链式版本对比新增一条规则时的改动量，说明哪种更适合风控运营自助配置。
 * ============================================================
 */
