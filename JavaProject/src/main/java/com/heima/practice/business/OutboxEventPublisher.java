/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 78-01
 * 课名：本地消息表与可靠投递
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】用本地消息表（outbox）模拟“业务与消息同事务、后台投递、失败重试、死信告警”：输出投递成功/重试数量与最终状态，说明重复投递如何靠幂等键去重。
 *   - 【考核点】状态机建模、重试与死信、幂等设计、同事务说明
 *   - 【易错点】先发消息再写库导致消息早于业务；失败无限重试；消费端不去重
 *   - 【提示】outbox 行与业务行在同一事务里落库；投递成功改 SENT，失败累加 retries，超限进 DEAD
 * ============================================================
 */

package com.heima.practice.business;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.List;

public class OutboxEventPublisher {
    record EntOutboxRow(long id, String event, String status, int retries) {
    }

    public static void main(String[] args) {
        List<EntOutboxRow> rows = new ArrayList<>(List.of(
                new EntOutboxRow(1, "OrderPaid:1001", "PENDING", 0),
                new EntOutboxRow(2, "OrderPaid:1002", "PENDING", 0),
                new EntOutboxRow(3, "OrderPaid:1003", "DEAD", 3)));

        int delivered = 0;
        int retried = 0;
        for (int i = 0; i < rows.size(); i++) {
            EntOutboxRow row = rows.get(i);
            if (!"PENDING".equals(row.status())) {
                continue;
            }
            boolean success = row.id() == 1;
            if (success) {
                rows.set(i, new EntOutboxRow(row.id(), row.event(), "SENT", row.retries()));
                delivered++;
            } else {
                rows.set(i, new EntOutboxRow(row.id(), row.event(), "PENDING", row.retries() + 1));
                retried++;
            }
        }

        System.out.println("投递成功：" + delivered + "，进入重试：" + retried);
        System.out.println("状态快照：");
        for (EntOutboxRow row : rows) {
            System.out.println("   " + row);
        }
        System.out.println("关键：业务写库与 outbox 写库必须同一事务，否则会出现“业务成功但消息没写”");
        System.out.println("幂等：消费者按 event 唯一键去重，同一事件投递 5 次也只处理一次");
        System.out.println("超过 3 次进 DEAD 并告警，人工重放要带幂等键，不能裸删重发");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给投递加“指数退避”：重试间隔 200ms、400ms、800ms，输出每次重试的时间点与总等待。
 * 2. 实现“扫描器”：只捞 PENDING 且 retries < 3 的行，按 id 顺序投递，说明为什么要限批与加锁。
 * 3. 挑战：对比事务消息与本地消息表的可靠性、侵入性与运维成本，说明各自适用场景。
 * ============================================================
 */
