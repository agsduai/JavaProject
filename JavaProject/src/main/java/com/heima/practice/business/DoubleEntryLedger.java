/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 86-01
 * 课名：复式记账与试算平衡
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】为一笔支付与一笔退款生成借贷分录，校验借贷合计相等；再故意把方向写反，验证试算平衡能发现错误，说明复式记账为什么自带纠错。
 *   - 【考核点】借贷分录、金额守恒、试算平衡、错误检测
 *   - 【易错点】只记单边（单式记账）；借贷方向写反；金额单位混用元与分
 *   - 【提示】每笔业务借贷合计必须相等；汇总所有分录后借方总额 == 贷方总额 即为平衡
 * ============================================================
 */

package com.heima.practice.business;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.List;

public class DoubleEntryLedger {
    record EntEntry(String account, long debitFen, long creditFen) {
    }

    static long debitTotal(List<EntEntry> entries) {
        long total = 0;
        for (EntEntry entry : entries) {
            total += entry.debitFen();
        }
        return total;
    }

    static long creditTotal(List<EntEntry> entries) {
        long total = 0;
        for (EntEntry entry : entries) {
            total += entry.creditFen();
        }
        return total;
    }

    public static void main(String[] args) {
        List<EntEntry> entries = new ArrayList<>();
        entries.add(new EntEntry("银行存款", 10_000, 0));
        entries.add(new EntEntry("用户余额", 0, 10_000));
        entries.add(new EntEntry("用户余额", 3_000, 0));
        entries.add(new EntEntry("银行存款", 0, 3_000));

        System.out.println("分录：");
        for (EntEntry entry : entries) {
            System.out.printf("  借 %-8s %6d / 贷 %6d%n", entry.account(), entry.debitFen(), entry.creditFen());
        }
        long debit = debitTotal(entries);
        long credit = creditTotal(entries);
        System.out.println("借方合计 " + debit + " 分，贷方合计 " + credit + " 分，平衡？" + (debit == credit));

        List<EntEntry> broken = new ArrayList<>(entries);
        broken.set(0, new EntEntry("银行存款", 0, 10_000));
        broken.set(1, new EntEntry("用户余额", 0, 10_000));
        System.out.println("方向写反后：借 " + debitTotal(broken) + " / 贷 " + creditTotal(broken)
                + "，平衡？" + (debitTotal(broken) == creditTotal(broken)));
        System.out.println("结论：借贷平衡是数学约束，单边出错必然被试算发现；单式记账只能靠对账");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给分录加“业务类型”与“幂等键”，同一笔支付重复入账时拒绝，并说明幂等与复式记账如何配合。
 * 2. 实现“分账”：一笔 100 元交易按 6% 手续费拆分平台与商家两条分录，验证借贷仍平衡。
 * 3. 挑战：设计“日终对账”：把渠道账单与本地分录逐笔比对，输出长款/短款/金额不符三类差异及处理建议。
 * ============================================================
 */
