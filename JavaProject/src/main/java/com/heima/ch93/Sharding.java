/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：93-10
 * 课名：分片与副本集
 * ------------------------------------------------------------
 * 知识点：
 *   - **副本集（replica set）解决高可用**：一主多从，主写从读，心跳 + 选举（Raft 家族的工程实现，对照 45-03/45-04）；默认**写多数派**才算确认（93-07 的 w:majority）。
 *   - **分片（sharding）解决水平扩展**：数据按 **shard key** 分散到多个副本集；mongos 路由 + config server 存元数据——与 39 章分库分表是同一个问题的托管版。
 *   - **好分片键三条件**：**高基数**（取值足够多，否则大分片无法再切）、**低频率**（取值不随时间单调倾斜，避免热点）、**查询常带**（带分片键的查询点射一个分片；不带则 **scatter-gather 广播**到所有分片）。
 *   - **三种分片策略**：范围分片（支持范围查询，易热点）、哈希分片（均匀但只支持等值）、**区域/zone 分片**（按地理或租户钉到指定分片，55 章多租户、67 章 LBS 呼应）。
 *   - **广播查询的代价**：N 个分片 = N 次网络往返 + 结果归并排序；count/分页/唯一约束在不带分片键时全部变贵——**唯一索引在分片集合上必须以分片键开头**。
 *   - **扩缩容不是 rehash 重来**：MongoDB 按 chunk（默认 64MB）迁移，在线均衡，业务无感；但迁移期有额外 IO，大促窗口冻结 balancer（对照 39-06 扩容、56 章大促手册）。
 *   - 易错点：选 ObjectId 当前缀做范围分片键（时间单调 = 所有写入压在最后一个分片）；分片后期待跨分片 JOIN；以为加了分片就能解决「不带分片键的分页深翻」（广播 + 归并只会更慢）。
 * ============================================================
 */

package com.heima.ch93;

// ==================== 示例代码 ====================

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class Sharding {
    /** 3 个分片（每个分片背后是一个副本集） */
    static class Shard {
        final String name;
        final Map<String, Map<String, Object>> data = new LinkedHashMap<>();
        int queries;

        Shard(String name) {
            this.name = name;
        }

        void put(String key, Map<String, Object> doc) {
            data.put(key, doc);
        }

        List<Map<String, Object>> query(String key) {
            queries++;
            return key == null ? List.copyOf(data.values())
                    : data.containsKey(key) ? List.of(data.get(key)) : List.of();
        }
    }

    public static void main(String[] args) {
        // 1) 副本集故障切换（Raft 家族）
        System.out.println("【副本集】1 主 2 从，写关注 w:majority");
        System.out.println("  主节点宕机 -> 心跳超时 -> 多数派选出新主（45 章 Raft 选举）");
        System.out.println("  已 majority 确认的写不丢；w:1 的写可能回滚");

        // 2) 哈希分片：productId -> shard
        List<Shard> shards = List.of(new Shard("shard-A"), new Shard("shard-B"), new Shard("shard-C"));
        for (int i = 1; i <= 12; i++) {
            String pid = "g" + i;
            int idx = Math.floorMod(pid.hashCode(), shards.size());
            shards.get(idx).put(pid, Map.of("_id", pid, "owner", (i % 2 == 0 ? "u1" : "u2")));
        }
        System.out.println();
        System.out.println("【哈希分片】12 个商品分布：");
        for (Shard s : shards) {
            System.out.println("  " + s.name + ": " + s.data.keySet());
        }

        // 3) 点射 vs 广播
        System.out.println();
        String target = "g7";
        int idx = Math.floorMod(target.hashCode(), shards.size());
        shards.get(idx).query(target);
        System.out.println("带分片键查 g7 -> 只访问 " + shards.get(idx).name + "（点射）");

        for (Shard s : shards) {
            s.query(null);
        }
        System.out.println("不带分片键查「我的订单」-> scatter-gather 访问全部 "
                + shards.size() + " 个分片 + 归并");
        int totalQueries = shards.stream().mapToInt(s -> s.queries).sum();
        System.out.println("  本轮总分片查询次数 = " + totalQueries);

        // 4) 唯一索引约束
        System.out.println();
        System.out.println("【唯一约束】分片集合上唯一索引必须以分片键开头：");
        System.out.println("  {_id:1} 天然满足；{phone:1} 不带 _id -> 无法全局保证唯一（各分片只能自查）");

        // 5) chunk 迁移
        System.out.println();
        System.out.println("【扩容】chunk(64MB) 在线迁移 + balancer 均衡，业务无感；");
        System.out.println("  迁移期双倍 IO，大促冻结均衡（39-06 / 56 章大促手册同款纪律）");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 扩展 Shard 模拟范围分片（key 区间：A[0,100)、B[100,200)），分别写入 1、99、100、199，验证点射查询与范围查询（90~110）各访问哪些分片，并解释范围分片为何容易产生写热点。
 * 2. 实现 scatter-gather 的分页归并：每个分片返回按 _id 排序的一页，用归并排序合并出全局第 2 页，量化「翻到第 100 页」时每个分片要扫描的数据量。
 * 3. 思考题：订单集合按 userId 哈希分片后，「按订单号 _id 查单」怎么办？给出两种工程方案（冗余映射表 / geneID 内含 userId）并比较查询路径与写入成本（对照 39 章基因法）。
 * ============================================================
 */

