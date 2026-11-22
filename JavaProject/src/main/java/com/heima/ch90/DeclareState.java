/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：90-05
 * 课名：清关申报状态机
 * ------------------------------------------------------------
 * 知识点：
 *   - **清关申报有自己的状态机**：**待申报 -> 申报中 -> 海关受理 -> 放行**，**旁支查验与退单**——**与 87-01/88-01 同一套白名单写法，第三次数**。
 *   - **退单是常态不是异常**：**身份证不符、金额不符、商品禁售**，**退单 -> 修正 -> 重报**——**退单率是申报质量的体检表**。
 *   - **查验不是退单**：**查验 = 海关开箱核验（+3 天）**，**通过照常放行**——**查验与退单走两条不同的边，混成一个状态会让重报逻辑爆炸**。
 *   - **申报失败不影响退款**：**退单 -> 用户可选等重报或退款**，**两条线并行**——**卡在口岸的单让用户无限等是最差体验**。
 *   - **申报单与订单分表**：**一单可多次申报**，**申报历史全留痕**——**重报不覆盖历史，海关稽查可回放**。
 *   - 易错点：查验与退单混态；重报覆盖历史；退单原因不留码；申报失败同步退款把用户资产清掉；状态机轮询无超时上限。
 * ============================================================
 */

package com.heima.ch90;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class DeclareState {
    enum State {PENDING, DECLARING, ACCEPTED, RELEASED, INSPECTING, REJECTED}

    static final Map<State, Set<State>> ALLOWED = new EnumMap<>(Map.of(
            State.PENDING, EnumSet.of(State.DECLARING),
            State.DECLARING, EnumSet.of(State.ACCEPTED, State.REJECTED),
            State.ACCEPTED, EnumSet.of(State.RELEASED, State.INSPECTING),
            State.INSPECTING, EnumSet.of(State.RELEASED, State.REJECTED),
            State.RELEASED, EnumSet.noneOf(State.class),
            State.REJECTED, EnumSet.of(State.DECLARING)));

    record Declaration(String id, State state, String reason) {
    }

    public static void main(String[] args) {
        System.out.println("【1. 申报状态机：合法迁移矩阵】");
        for (State from : State.values()) {
            List<String> to = ALLOWED.get(from).stream().map(Enum::name).sorted().toList();
            System.out.printf("  %-10s -> %s%n", from, to.isEmpty() ? "（终态）" : String.join(", ", to));
        }

        System.out.println();
        System.out.println("【2. 五张申报单流转（3 放行 / 1 查验 / 1 退单重报）】");
        Declaration[] decls = {
                new Declaration("D1", State.RELEASED, null),
                new Declaration("D2", State.RELEASED, null),
                new Declaration("D3", State.RELEASED, null),
                new Declaration("D4", State.INSPECTING, "海关开箱核验（+3 天）"),
                new Declaration("D5", State.REJECTED, "E101 身份证信息不符")};
        for (Declaration d : decls) {
            System.out.printf("  %-3s -> %-10s %s%n", d.id(), d.state(),
                    d.reason() == null ? "" : d.reason());
        }
        System.out.println("  D4 查验通过照常放行（查验 != 退单）；D5 退单 -> 修正身份证 -> 重报（历史留痕）");

        System.out.println();
        System.out.println("【3. 退单后的用户选项：等待重报 or 转退款】");
        System.out.println("  D5 退单 -> 站内信通知用户二选一：等重报（预计 2 天）或 全额退款；");
        System.out.println("  卡在口岸的单让用户无限等是最差体验——申报失败不影响退款是底线（86 章资金链路不受阻）。");

        System.out.println();
        System.out.println("【4. 退单率是申报质量的体检表】");
        System.out.printf("  本批 5 单：放行 3、查验 1、退单 1 -> 退单率 20%%（阈值 5%%，超阈值 -> 排查实名校验链路）%n");
        System.out.println("  退单原因码 E101/E102/E201 分 类统计：哪个原因占大头就修哪个环节——原因码是体检表。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给申报状态机加「申报超时 48 小时未受理自动告警」的扫描逻辑（联动 88-06 SLA 思想），设计扫描规则。
 * 2. 把退单原因码做成枚举表（E1xx 身份证 / E2xx 金额 / E3xx 商品），统计各码占比并输出整改建议。
 * 3. 思考题：查验期间用户申请退款——货物在海关手里，退款后货物去哪？设计查验期间退款的特殊流程。
 * ============================================================
 */
