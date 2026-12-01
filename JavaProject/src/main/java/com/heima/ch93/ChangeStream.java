/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：93-09
 * 课名：变更流 Change Streams 与实时同步
 * ------------------------------------------------------------
 * 知识点：
 *   - **Change Streams = 订阅 oplog**：副本集把每次写记成 oplog（oplog 是一个**定容集合**，旧记录滚动淘汰），应用订阅它得到 insert/update/delete 事件——与 43 章 CDC、62 章 Kafka 日志、78 章事件驱动是同一家族。
 *   - **resume token 断点续传**：每条变更带一个不透明令牌，客户端记下「处理到哪」，重连后从令牌继续——**at-least-once** 语义：可能重复，绝不丢（对照 28 章 ACK 重试、62 章 offset 管理）。
 *   - **幂等消费是必须的**：同一条变更可能送达两次，下游写库/删缓存要按「文档 _id + 版本号」去重（28-05、78-03 同款纪律）。
 *   - **三种典型链路**：①MongoDB → 变更流 → 删 Redis 缓存（81 章缓存一致性落地）；②→ MQ/Kafka → 下游系统（78 章事件驱动）；③→ ES（38 章搜索库跟随主库，对应 38-09 数据同步）。
 *   - **更新事件的字段级 diff**：updateDescription 给出 changedFields 与 removedFields，只同步变化字段，避免整文档搬运。
 *   - **全量 + 增量**：新接入方先 dump 全量、记录起点令牌，再追增量——顺序不能反（对照 43-09 CDC 入仓的 bootstrap 流程）。
 *   - 易错点：把变更流当消息队列用（oplog 会淘汰、不能回放任意历史、没有分区键顺序保证）；单线程消费追不上高峰（要按 _id 哈希分发到 worker）；删除事件只有 _id 没有旧文档（需要前置镜像）。
 * ============================================================
 */

package com.heima.ch93;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ChangeStream {
    /** oplog 事件：op=i/u/d，ns=库.集合，o=文档/diff，ts=resume token */
    record Event(long ts, String op, String ns, Map<String, Object> o) {
    }

    /** 幂等消费器：按 ts 去重（生产里是 _id+版本号） */
    static class IdempotentConsumer {
        long lastToken = -1;
        final java.util.Set<Long> seen = new java.util.HashSet<>();
        int applied = 0;
        int duplicated = 0;

        void consume(Event e) {
            if (e.ts() <= lastToken || seen.contains(e.ts())) {
                duplicated++;
                System.out.println("  跳过重复事件 ts=" + e.ts() + "（at-least-once 的正常现象）");
                return;
            }
            apply(e);
            seen.add(e.ts());
            lastToken = e.ts();
            applied++;
        }

        void apply(Event e) {
            switch (e.op()) {
                case "i" -> System.out.printf("  ts=%d INSERT %s -> 新增商品，失效缓存%n", e.ts(), e.o().get("_id"));
                case "u" -> {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> changed = (Map<String, Object>) e.o().get("changedFields");
                    System.out.printf("  ts=%d UPDATE %s 变化字段=%s -> 删缓存 key=product:%s%n",
                            e.ts(), e.o().get("_id"), changed, e.o().get("_id"));
                }
                case "d" -> System.out.printf("  ts=%d DELETE %s -> 删缓存 + 通知搜索库%n", e.ts(), e.o().get("_id"));
                default -> {
                }
            }
        }
    }

    public static void main(String[] args) {
        // 模拟 oplog（定容、滚动；生产中是副本集 local.oplog.rs）
        List<Event> oplog = new ArrayList<>();
        oplog.add(new Event(101, "i", "shop.goods", new LinkedHashMap<>(Map.of("_id", "g1", "price", 100))));
        oplog.add(new Event(102, "u", "shop.goods", new LinkedHashMap<>(Map.of("_id", "g1",
                "changedFields", Map.of("price", 90)))));
        oplog.add(new Event(103, "d", "shop.goods", Map.of("_id", "g2")));

        System.out.println("【链路】MongoDB oplog -> ChangeStream -> 删 Redis / 发 MQ / 同步 ES");
        IdempotentConsumer consumer = new IdempotentConsumer();
        for (Event e : oplog) {
            consumer.consume(e);
        }

        // 重连：网络抖动导致 102 重投，断点从 resume token=101 继续
        System.out.println();
        System.out.println("【故障重放】消费者在 ts=102 后断线重连，服务端重放 102~103：");
        consumer.consume(oplog.get(1)); // 102 重复
        consumer.consume(oplog.get(2)); // 103 重复
        System.out.printf("  实际应用=%d 重复跳过=%d（缓存不会被错误重建为旧价格）%n",
                consumer.applied, consumer.duplicated);

        // 全量 + 增量的正确顺序
        System.out.println();
        System.out.println("【新下游接入】先记录当前 resume token -> dump 全量 -> 从 token 追增量");
        long bootstrapToken = 103;
        System.out.println("  起点 token=" + bootstrapToken + "，全量快照包含 ts<=" + bootstrapToken
                + " 的数据，增量只消费 ts>" + bootstrapToken + "，不重不漏");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把 IdempotentConsumer 的去重从「ts 集合」改成「_id + 版本号」：同一文档的旧版本事件晚到要被丢弃，输出每个事件的处理决策。
 * 2. 实现「全量 + 增量」引导器：全量导出耗时 30 秒（模拟 sleep 30ms × 30 批），期间 oplog 持续增长，验证引导结束后增量补齐了全量窗口内的变更，总数与源端一致。
 * 3. 思考题：为什么变更流不能替代 Kafka 承担「任意时间回放」？从 oplog 定容淘汰、单副本集范围、无业务分区键三点分析，并给出二者配合的架构。
 * ============================================================
 */

