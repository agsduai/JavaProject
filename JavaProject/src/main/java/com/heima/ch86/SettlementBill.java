/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：86-05
 * 课名：结算单生成与账期
 * ------------------------------------------------------------
 * 知识点：
 *   - **结算单是周期的聚合器**：**按商家 × 周期（半月）把正向货款、佣金、服务费、售后冲抵全部聚合**，**商家看到的不是几百笔流水，是一张净额**。
 *   - **账期是「出账 -> 确认 -> 打款」三段**：**T+1 出账（PENDING）**，**商家 T+7 内确认（CONFIRMED）**，**打款（PAYING -> PAID）**——**未确认不打款，异议先挂 DISPUTED**。
 *   - **结算单有自己的状态机**：**PENDING -> CONFIRMED -> PAYING -> PAID**，**旁支 DISPUTED 与 FAILED 重试**——**与 83-05/86-06 同一套白名单写法**。
 *   - **负结算必须挂账不能打负款**：**退款多于销售的周期，净额为负**——**滚入下期冲抵或从保证金扣**，**直接打负款是结算系统里最荒谬的事故**。
 *   - **结算单净额 == 账户变动**：**商家对账的第一锚点**，**打款凭证金额必须与结算单净额分毫不差**——**差一分就等于账不平**。
 *   - 易错点：流水直接打款没有聚合单；周期内新增售后没进当期结算单（口径时间点模糊）；负结算打负款；DISPUTED 挂起后没人跟进；账期按自然日算撞上节假日。
 * ============================================================
 */

package com.heima.ch86;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class SettlementBill {
    enum State {PENDING, CONFIRMED, DISPUTED, PAYING, PAID, FAILED}

    static final Map<State, Set<State>> ALLOWED = new EnumMap<>(Map.of(
            State.PENDING, EnumSet.of(State.CONFIRMED, State.DISPUTED),
            State.DISPUTED, EnumSet.of(State.CONFIRMED, State.PENDING),
            State.CONFIRMED, EnumSet.of(State.PAYING),
            State.PAYING, EnumSet.of(State.PAID, State.FAILED),
            State.FAILED, EnumSet.of(State.PAYING),
            State.PAID, EnumSet.noneOf(State.class)));

    record CycleItem(String note, long loan, long commission, long serviceFee) {
        // 三个字段均为带符号金额：正向为正、冲抵/返还为负，直接求和
        long net() {
            return loan + commission + serviceFee;
        }
    }

    static String yuan(long fen) {
        return String.format("%.2f", fen / 100.0);
    }

    public static void main(String[] args) {
        System.out.println("【1. 周期与账期：半月聚合，T+1 出账，T+7 确认打款】");
        System.out.println("  周期：每月 1~15 日、16 日~月末；周期结束次日（T+1）出结算单");
        System.out.println("  账期：商家确认后 T+7 打款（节假日顺延）；未确认不打款，异议进 DISPUTED");

        System.out.println();
        System.out.println("【2. 商家 A 的 11-16~11-30 周期：6 笔正向 + 1 笔售后】");
        List<CycleItem> items = List.of(
                new CycleItem("正向销售合计（6 笔）", 32000, -1600, -640),
                new CycleItem("售后冲抵（整单退款 1 笔）", -1500, 75, 30));
        long net = 0;
        for (CycleItem it : items) {
            net += it.net();
            System.out.printf("  %-24s 货款 %10s  佣金 %8s  服务费 %8s  小计 %10s%n",
                    it.note(), yuan(it.loan()), yuan(it.commission()), yuan(it.serviceFee()), yuan(it.net()));
        }
        System.out.printf("  结算净额 %s 元 = 货款 320.00 - 佣金 16.00 - 服务费 6.40 - 退款 15.00 + 费收返还 1.05%n",
                yuan(net));
        System.out.println("  商家在页面上看到的是这一行净额，点开才是明细——聚合是给商家省心的，明细是给商家查账的。");

        System.out.println();
        System.out.println("【3. 结算单状态机与时间线】");
        for (State from : State.values()) {
            List<String> to = ALLOWED.get(from).stream().map(Enum::name).sorted().toList();
            System.out.printf("  %-10s -> %s%n", from, to.isEmpty() ? "（终态）" : String.join(", ", to));
        }
        System.out.println("  时间线：11-30 周期结束 -> 12-01 出账 PENDING -> 12-02 商家确认 CONFIRMED");
        System.out.println("          -> 12-08 账期到 PAYING -> 12-09 打款成功 PAID");

        System.out.println();
        System.out.println("【4. 负结算：退款多于销售的周期必须挂账】");
        long bLoan = 800;
        long bCommission = 40;
        long bFee = 16;
        long bRefund = 1200;
        long bNet = bLoan - bCommission - bFee - bRefund;
        System.out.printf("  商家 B：货款 %s - 佣金 %s - 服务费 %s - 售后 %s = 净额 %s 元%n",
                yuan(bLoan), yuan(bCommission), yuan(bFee), yuan(bRefund), yuan(bNet));
        System.out.println("  净额为负：不打负款 -> 挂账滚入下期冲抵，或从保证金扣（金额大时）——打负款是最荒谬的事故");

        System.out.println();
        System.out.println("【5. 对账锚点：结算单净额 == 账户实际变动】");
        long paidOut = net;
        System.out.printf("  商家 A：结算单净额 %s 元，打款凭证 %s 元 -> %s%n",
                yuan(net), yuan(paidOut), net == paidOut ? "分毫不差" : "差一分都是事故");
        System.out.println("  第二锚点是打款后账户流水（渠道账），第三锚点是商家 ERP 自记账（86-06 商家对账）——");
        System.out.println("  三层锚点全对上，这个结算周期才算真正关账。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把账期改成「确认后 T+3」，画出撞上周六周日的顺延时间线，说明顺延规则必须写在哪份文档里。
 * 2. 给周期内加一笔「周期结束后、出账前」的退款，说明这笔该进当期结算单还是下期，口径时间点选哪个、为什么。
 * 3. 思考题：DISPUTED 状态的结算单挂了 30 天没人处理——超时自动确认还是继续挂？两种规则各自的风险由谁承担？
 * ============================================================
 */
