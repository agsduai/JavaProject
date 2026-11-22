/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：88-01
 * 课名：客服全景与工单生命周期
 * ------------------------------------------------------------
 * 知识点：
 *   - **客服平台是电商链路的最后一环**：**营销（83）-> 履约（84）-> 结算（86）-> 评价（87）**，**出了问题全部汇进客服**——**工单是所有客诉的唯一载体**。
 *   - **工单有生命周期状态机**：**新建 -> 待分配 -> 处理中 -> 待用户 -> 已解决 -> 已关闭**，**旁支升级与重开**——**与 83-05/87-01 同一套白名单写法**。
 *   - **一事件一工单**：**一个客诉只允许一张主工单**，**多次跟进是工单内的记录**——**同一客诉开两张单，SLA 与统计全部翻倍失真**。
 *   - **重开是信任的信号**：**已解决 7 天内用户可重开**——**重开率高说明「假解决」（话术打发）**，**它是比满意度更狠的质量指标**。
 *   - **工单必须关联业务对象**：**订单号/退款单号/商品**三选一必填**，**没有关联的工单无法自动处理也无法统计归因**。
 *   - 易错点：一客诉多单；重开生成新单（历史断裂）；升级生成新单（SLA 重新计时）；状态机直接跳关闭；无关联对象的「裸工单」。
 *   - 关联：承接第84章 履约、第61章 任务调度、第79章 研发效能；为第89章 会员、第92章 画像铺路。
 * ============================================================
 */

package com.heima.ch88;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class TicketLifecycle {
    enum State {CREATED, ASSIGNED, PROCESSING, WAIT_USER, RESOLVED, CLOSED, ESCALATED, REOPENED}

    static final Map<State, Set<State>> ALLOWED = new EnumMap<>(Map.of(
            State.CREATED, EnumSet.of(State.ASSIGNED, State.ESCALATED),
            State.ASSIGNED, EnumSet.of(State.PROCESSING, State.ESCALATED),
            State.PROCESSING, EnumSet.of(State.WAIT_USER, State.RESOLVED, State.ESCALATED),
            State.WAIT_USER, EnumSet.of(State.PROCESSING, State.RESOLVED, State.CLOSED),
            State.RESOLVED, EnumSet.of(State.CLOSED, State.REOPENED),
            State.CLOSED, EnumSet.of(State.REOPENED),
            State.ESCALATED, EnumSet.of(State.PROCESSING),
            State.REOPENED, EnumSet.of(State.PROCESSING, State.ESCALATED)));

    record Ticket(String id, String channel, String orderRef, State state, int reopenCount) {
    }

    public static void main(String[] args) {
        System.out.println("【1. 客服全景：一条链路收口所有客诉】");
        System.out.println("  渠道：在线会话 / 电话 / 投诉专席 / 评价差评自动生成（87-09 舆情工单）");
        System.out.println("  链路：分流（88-02/05）-> 排队（88-03 Erlang C）-> 排班（88-04）-> SLA（88-06）");
        System.out.println("       -> 退款工单（88-07）-> 质检（88-08）-> 满意度（88-09）-> 人效（88-10）");

        System.out.println();
        System.out.println("【2. 工单状态机：合法迁移矩阵】");
        for (State from : State.values()) {
            List<String> to = ALLOWED.get(from).stream().map(Enum::name).sorted().toList();
            System.out.printf("  %-10s -> %s%n", from, to.isEmpty() ? "（终态）" : String.join(", ", to));
        }

        System.out.println();
        System.out.println("【3. 非法迁移被白名单拒绝】");
        System.out.printf("  新建 -> 直接关闭：%s（没处理就关闭等于假装客诉不存在）%n",
                ALLOWED.get(State.CREATED).contains(State.CLOSED) ? "允许（错！）" : "拒绝");
        System.out.printf("  处理中 -> 已解决 -> 重开 -> 处理中：%s（重开是唯一的后悔药）%n",
                ALLOWED.get(State.REOPENED).contains(State.PROCESSING) ? "允许" : "拒绝");
        System.out.printf("  已关闭 -> 重开：%s（7 天窗口内可重开，超过则新开单并关联历史）%n",
                ALLOWED.get(State.CLOSED).contains(State.REOPENED) ? "允许" : "拒绝");

        System.out.println();
        System.out.println("【4. 三张工单的生命周期流转】");
        Ticket t1 = new Ticket("T1", "在线会话", "O-881001", State.PROCESSING, 0);
        Ticket t2 = new Ticket("T2", "投诉专席", "O-881002", State.ESCALATED, 0);
        Ticket t3 = new Ticket("T3", "在线会话", "O-881003", State.REOPENED, 1);
        System.out.printf("  %s：%s（%s，关联订单 %s）-> 坐席答复后待用户确认%n",
                t1.id(), t1.state(), t1.channel(), t1.orderRef());
        System.out.printf("  %s：处理超时 -> 升级（%s）-> 二线接管处理，SLA 不重新计时%n",
                t2.id(), t2.state());
        System.out.printf("  %s：已解决 2 天后用户重开（第 %d 次）-> 处理中 -> 假解决被数据抓住%n",
                t3.id(), t3.reopenCount());

        System.out.println();
        System.out.println("【5. 一事件一工单：统计不失真的前提】");
        System.out.println("  追问/补充凭证 -> 工单内追加记录；关联客诉 -> 主工单挂子单；");
        System.out.println("  同一用户同一订单的 3 次咨询如果开 3 张单，AHT、SLA、满意度全部被稀释 3 倍。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给状态机加「WAIT_USER 超时 7 天自动关闭」的定时迁移，说明它与人工关闭在统计口径上的区别。
 * 2. 把重开窗口从 7 天改成 30 天，重算重开率（假设 8% 的解决单在第 10 天重开），说明窗口长短对指标的影响。
 * 3. 思考题：升级生成新单并重新计时 SLA，对用户是「更快」还是「更慢」？升级的正确语义应该是什么？
 * ============================================================
 */
