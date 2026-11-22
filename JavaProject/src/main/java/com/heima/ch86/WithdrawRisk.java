/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：86-07
 * 课名：提现与风控
 * ------------------------------------------------------------
 * 知识点：
 *   - **提现是「商家的钱离开平台」的最后一道闸**：**状态机 申请 -> 审核 -> 打款 -> 成功/失败**，**审核拒绝要给理由**——**打出去的钱追不回，闸必须在打款之前**。
 *   - **风控规则打分而不是一票否决**：**新店首提 +30、单笔超 5 万 +25、24h 重复 +20、结算单未确认 +15**，**≥40 转人工、≥60 拒绝**——**与 84-08 虚假签收同一套打分哲学**。
 *   - **结论必须带证据链**：**拒绝要给出命中了哪几条规则、各多少分**，**否则商家申诉一来你就说不清**——**只有分数没有证据的拦截必被投诉**。
 *   - **可提余额不是结算净额**：**可提 = 已确认结算单 − 资金占用（准备金、冻结）**——**把未确认结算单当余额提走，退款一来就是资损**。
 *   - **大额与重复是欺诈的前两个信号**：**正常商家不会 24 小时内提两笔大额**，**规则叠加到阈值才拦**，**单条规则单独成立只是「可疑」不是「犯罪」**。
 *   - 易错点：风控规则一票否决误伤正常商家；拒绝不给证据；可提余额用了未确认结算单；打款失败后不回滚状态机；人工审核没有超时升级。
 * ============================================================
 */

package com.heima.ch86;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class WithdrawRisk {
    enum State {APPLIED, REVIEWING, PAYING, SUCCESS, FAILED, REJECTED}

    static final Map<State, Set<State>> ALLOWED = new EnumMap<>(Map.of(
            State.APPLIED, EnumSet.of(State.REVIEWING),
            State.REVIEWING, EnumSet.of(State.PAYING, State.REJECTED),
            State.PAYING, EnumSet.of(State.SUCCESS, State.FAILED),
            State.FAILED, EnumSet.of(State.PAYING),
            State.SUCCESS, EnumSet.noneOf(State.class),
            State.REJECTED, EnumSet.noneOf(State.class)));

    record Withdraw(String id, String merchant, long amountFen, boolean newShop,
                    boolean repeat24h, boolean unconfirmedSettle) {
        int score() {
            int s = 0;
            if (newShop) {
                s += 30;
            }
            if (amountFen > 5_000_000L) {
                s += 25;
            }
            if (repeat24h) {
                s += 20;
            }
            if (unconfirmedSettle) {
                s += 15;
            }
            return s;
        }

        String grade() {
            int s = score();
            return s >= 60 ? "拒绝" : s >= 40 ? "人工审核" : "自动放行";
        }
    }

    static final long WITHDRAWABLE = 2_960_000L;      // 可提余额 2.96 万（分）

    static String yuan(long fen) {
        return String.format("%.2f", fen / 100.0);
    }

    public static void main(String[] args) {
        System.out.println("【1. 提现状态机：闸在打款之前】");
        for (State from : State.values()) {
            List<String> to = ALLOWED.get(from).stream().map(Enum::name).sorted().toList();
            System.out.printf("  %-9s -> %s%n", from, to.isEmpty() ? "（终态）" : String.join(", ", to));
        }
        System.out.println("  FAILED -> PAYING 可重试；REJECTED 是终态，重新申请要新单——状态机不回头。");

        System.out.println();
        System.out.println("【2. 风控规则表：单条只加分，叠加过线才拦】");
        System.out.println("  R1 新店首提（注册 <30 天）+30    R2 单笔 > 5 万 +25");
        System.out.println("  R3 24h 内重复申请 +20           R4 结算单未确认 +15");
        System.out.println("  判级：<40 自动放行；>=40 人工审核；>=60 拒绝");

        System.out.println();
        System.out.println("【3. 五笔申请逐笔打分】");
        List<Withdraw> requests = List.of(
                new Withdraw("W1", "甲（老店）", 2_800_000L, false, false, false),
                new Withdraw("W2", "乙（新店 10 天）", 2_000_000L, true, false, false),
                new Withdraw("W3", "丙（老店）", 8_000_000L, false, true, false),
                new Withdraw("W4", "丁（老店）", 8_000_000L, false, false, true),
                new Withdraw("W5", "戊（新店）", 8_000_000L, true, true, false));
        for (Withdraw w : requests) {
            StringBuilder hits = new StringBuilder();
            if (w.newShop()) {
                hits.append("R1新店+30 ");
            }
            if (w.amountFen() > 5_000_000L) {
                hits.append("R2大额+25 ");
            }
            if (w.repeat24h()) {
                hits.append("R3重复+20 ");
            }
            if (w.unconfirmedSettle()) {
                hits.append("R4未确认+15 ");
            }
            System.out.printf("  %-3s %-12s %9s 元  命中 [%-22s] 总分 %2d -> %s%n",
                    w.id(), w.merchant(), yuan(w.amountFen()),
                    hits.length() == 0 ? "无" : hits.toString(), w.score(), w.grade());
        }

        System.out.println();
        System.out.println("【4. 判级与证据链：拒绝必须能说清】");
        for (Withdraw w : requests) {
            if (w.grade().equals("拒绝")) {
                System.out.printf("  %s 拒绝证据：单笔 8 万超阈值（R2+25）；24h 内第二笔（R3+20）；新店（R1+30）%n", w.id());
                System.out.println("    -> 三条叠加 75 分，且与「新店注册 10 天即大额抽逃」的欺诈模式吻合，转风控组复核");
            }
        }
        System.out.println("  W3/W4 只有 45/40 分：单独看每条都可能是正常经营（大促后集中提现很常见），人工核实而不是机器判死。");

        System.out.println();
        System.out.println("【5. 余额校验：可提余额不是结算净额】");
        System.out.printf("  可提余额 %s 元（已确认结算单 - 准备金占用）%n", yuan(WITHDRAWABLE));
        for (Withdraw w : requests) {
            boolean over = w.amountFen() > WITHDRAWABLE;
            System.out.printf("  %-3s 申请 %s -> %s%n", w.id(), yuan(w.amountFen()),
                    over ? "超额拦截（余额不足，未确认结算单不能提）" : "余额足够");
        }
        System.out.println("  W3/W4 的 8 万全部超额：就算风控放行，余额闸也会拦住——两道闸是串联的，不是二选一。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 新增规则 R5「近 7 天差评率 > 5% +10」，给 W2 加上该命中，重算判级并观察它从放行变人工的临界点。
 * 2. 给人工审核加「48 小时未处理自动升级 + 放行倒计时」，说明超时自动放行和自动拒绝各自的风险由谁承担。
 * 3. 思考题：欺诈商家可以把 8 万拆成 40 笔 2000 元绕过大额规则——单笔规则失效后，什么维度的规则还能抓住他？
 * ============================================================
 */
