/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：92-07
 * 课名：实时标签与状态可恢复
 * ------------------------------------------------------------
 * 知识点：
 *   - **实时标签「快」但「易错」**：**下单立即打「高价值」标签**——**但要可恢复，否则任务挂了状态丢失**（与 91-08 漏斗告警、91-09 预聚合同源）。
 *   - **实时标签只处理「事件流」**：**登录、下单、加购等行为事件 -> 更新标签**——**别把 T+1 的复杂算法塞进实时**。
 *   - **幂等处理防重放**：**同一事件重复消费要能识别**——**用 eventId + 已处理集合去重，否则标签被重复累加**。
 *   - **本地状态可恢复**：**实时累加值要能持久化快照**（每 N 事件或定时）——**崩溃恢复后从快照继续，不从头重算**。
 *   - **迟到事件要容错**：**窗口外的迟到事件要么丢弃要么补算**——**写死策略，别默默丢掉**。
 *   - 易错点：事件重复消费不幂等；本地状态不落盘；崩溃后全量重算；迟到事件无策略；实时口径与离线不一致。
 * ============================================================
 */

package com.heima.ch92;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class RealTimeTag {
    record Event(long id, long userId, String action, int amountFen) {
    }

    public static void main(String[] args) {
        Map<Long, Integer> orderCnt = new HashMap<>();
        Map<Long, Integer> orderAmt = new HashMap<>();
        Set<Long> seen = new HashSet<>(); // 幂等：已处理事件 ID

        System.out.println("【1. 事件流 -> 实时标签】");
        Event[] events = {
                new Event(1, 1001, "order", 25000),
                new Event(2, 1001, "order", 18000),
                new Event(3, 1002, "order", 9900),
                new Event(1, 1001, "order", 25000), // 重复事件（重放）
                new Event(4, 1001, "order", 32000)};

        for (Event e : events) {
            if (!seen.add(e.id())) {
                System.out.printf("  事件 %d 重复，跳过（幂等防重放）%n", e.id());
                continue;
            }
            orderCnt.merge(e.userId(), 1, Integer::sum);
            orderAmt.merge(e.userId(), e.amountFen(), Integer::sum);
            System.out.printf("  事件 %d：user=%d 下单 %d 分%n", e.id(), e.userId(), e.amountFen());
        }

        System.out.println();
        System.out.println("【2. 实时标签 = 当前累计状态】");
        for (long uid : orderCnt.keySet()) {
            boolean highValue = orderAmt.get(uid) >= 50000; // 累计消费 >= 500 元
            System.out.printf("  user=%d：近实时订单 %d 单，金额 %d 分 -> 高价值=%s%n",
                    uid, orderCnt.get(uid), orderAmt.get(uid), highValue);
        }

        System.out.println();
        System.out.println("【3. 状态可恢复：快照落盘，崩溃后从快照继续】");
        Map<Long, Integer> snapshot = new HashMap<>(orderCnt);
        System.out.println("  快照（落盘）：订单数 " + snapshot);
        // 模拟崩溃后从快照恢复，继续消费新事件
        Map<Long, Integer> recovered = new HashMap<>(snapshot);
        Event late = new Event(5, 1002, "order", 12000);
        recovered.merge(late.userId(), 1, Integer::sum);
        System.out.println("  从快照恢复后继续消费事件 5：user=1002 订单数 = " + recovered.get(1002L));
        System.out.println("  结论：实时标签要「幂等 + 快照」，缺一个都会在故障时产生脏标签。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给 Event 加「发生时间」，实现「窗口外迟到事件丢弃」策略，并打印被丢弃的事件。
 * 2. 把 orderCnt 与 orderAmt 合并成一个 record TagState(cnt, amtFen)，重写实时累加逻辑。
 * 3. 思考题：实时标签「高价值」用累计金额，离线标签用近 90 天金额，两者口径不一致时如何对齐与对外解释？
 * ============================================================
 */
