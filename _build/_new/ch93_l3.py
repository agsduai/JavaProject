# -*- coding: utf-8 -*-
LESSONS = [
    dict(
        cls="ChangeStream",
        title="变更流 Change Streams 与实时同步",
        points=[
            "**Change Streams = 订阅 oplog**：副本集把每次写记成 oplog（oplog 是一个**定容集合**，旧记录滚动淘汰），应用订阅它得到 insert/update/delete 事件——与 43 章 CDC、62 章 Kafka 日志、78 章事件驱动是同一家族。",
            "**resume token 断点续传**：每条变更带一个不透明令牌，客户端记下「处理到哪」，重连后从令牌继续——**at-least-once** 语义：可能重复，绝不丢（对照 28 章 ACK 重试、62 章 offset 管理）。",
            "**幂等消费是必须的**：同一条变更可能送达两次，下游写库/删缓存要按「文档 _id + 版本号」去重（28-05、78-03 同款纪律）。",
            "**三种典型链路**：①MongoDB → 变更流 → 删 Redis 缓存（81 章缓存一致性落地）；②→ MQ/Kafka → 下游系统（78 章事件驱动）；③→ ES（38 章搜索库跟随主库，对应 38-09 数据同步）。",
            "**更新事件的字段级 diff**：updateDescription 给出 changedFields 与 removedFields，只同步变化字段，避免整文档搬运。",
            "**全量 + 增量**：新接入方先 dump 全量、记录起点令牌，再追增量——顺序不能反（对照 43-09 CDC 入仓的 bootstrap 流程）。",
            "易错点：把变更流当消息队列用（oplog 会淘汰、不能回放任意历史、没有分区键顺序保证）；单线程消费追不上高峰（要按 _id 哈希分发到 worker）；删除事件只有 _id 没有旧文档（需要前置镜像）。",
        ],
        code=r'''import java.util.ArrayList;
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
}''',
        exercises=[
            "把 IdempotentConsumer 的去重从「ts 集合」改成「_id + 版本号」：同一文档的旧版本事件晚到要被丢弃，输出每个事件的处理决策。",
            "实现「全量 + 增量」引导器：全量导出耗时 30 秒（模拟 sleep 30ms × 30 批），期间 oplog 持续增长，验证引导结束后增量补齐了全量窗口内的变更，总数与源端一致。",
            "思考题：为什么变更流不能替代 Kafka 承担「任意时间回放」？从 oplog 定容淘汰、单副本集范围、无业务分区键三点分析，并给出二者配合的架构。",
        ],
    ),
    dict(
        cls="Sharding",
        title="分片与副本集",
        points=[
            "**副本集（replica set）解决高可用**：一主多从，主写从读，心跳 + 选举（Raft 家族的工程实现，对照 45-03/45-04）；默认**写多数派**才算确认（93-07 的 w:majority）。",
            "**分片（sharding）解决水平扩展**：数据按 **shard key** 分散到多个副本集；mongos 路由 + config server 存元数据——与 39 章分库分表是同一个问题的托管版。",
            "**好分片键三条件**：**高基数**（取值足够多，否则大分片无法再切）、**低频率**（取值不随时间单调倾斜，避免热点）、**查询常带**（带分片键的查询点射一个分片；不带则 **scatter-gather 广播**到所有分片）。",
            "**三种分片策略**：范围分片（支持范围查询，易热点）、哈希分片（均匀但只支持等值）、**区域/zone 分片**（按地理或租户钉到指定分片，55 章多租户、67 章 LBS 呼应）。",
            "**广播查询的代价**：N 个分片 = N 次网络往返 + 结果归并排序；count/分页/唯一约束在不带分片键时全部变贵——**唯一索引在分片集合上必须以分片键开头**。",
            "**扩缩容不是 rehash 重来**：MongoDB 按 chunk（默认 64MB）迁移，在线均衡，业务无感；但迁移期有额外 IO，大促窗口冻结 balancer（对照 39-06 扩容、56 章大促手册）。",
            "易错点：选 ObjectId 当前缀做范围分片键（时间单调 = 所有写入压在最后一个分片）；分片后期待跨分片 JOIN；以为加了分片就能解决「不带分片键的分页深翻」（广播 + 归并只会更慢）。",
        ],
        code=r'''import java.util.LinkedHashMap;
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
}''',
        exercises=[
            "扩展 Shard 模拟范围分片（key 区间：A[0,100)、B[100,200)），分别写入 1、99、100、199，验证点射查询与范围查询（90~110）各访问哪些分片，并解释范围分片为何容易产生写热点。",
            "实现 scatter-gather 的分页归并：每个分片返回按 _id 排序的一页，用归并排序合并出全局第 2 页，量化「翻到第 100 页」时每个分片要扫描的数据量。",
            "思考题：订单集合按 userId 哈希分片后，「按订单号 _id 查单」怎么办？给出两种工程方案（冗余映射表 / geneID 内含 userId）并比较查询路径与写入成本（对照 39 章基因法）。",
        ],
    ),
    dict(
        cls="ProductReviewCase",
        title="综合案例：商品详情与评价库端到端",
        points=[
            "**全章收口**：一条商品详情链路把建模（93-05）、索引（93-06）、游标翻页（93-02）、缓存一致性（93-09 + 81 章）串成闭环，决策全部可量化。",
            "**存储分工**：MySQL 存交易与库存（强事务）、MongoDB 存商品详情与评价（半结构化 + 整对象读）、Redis 存热点详情（缓存）、ES 存可搜索副本（93-09 变更流驱动）——四个库各做自己最擅长的事。",
            "**读路径**：详情页 = 商品文档一次投影读出（含评价摘要）；评价列表 = product_id 等值 + _id 游标，每页 10 条，不 skip。",
            "**写路径**：改价在 MySQL 事务提交 → MongoDB 变更流收到 update → 删 Redis 缓存（下次读回源重建）；**先落库后删缓存**的顺序是一致性关键（81-05/81-06）。",
            "**验证口径**：每一步都拿数字说话——检视比接近 1:1、翻页延迟不随页数增长、缓存不一致窗口 = 变更流延迟（通常亚秒）。",
        ],
        code=r'''import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ProductReviewCase {
    /** 商品文档：嵌评价摘要（混合建模 93-05），全量评价在独立集合 */
    static Map<String, Object> productDoc() {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("_id", "g1");
        p.put("category", "数码");
        p.put("title", "手机 X1");
        p.put("price", 4999);
        p.put("params", Map.of("screen", "6.7寸", "battery", "5000mAh"));
        p.put("review_summary", Map.of("count", 102_400, "avg_stars", 4.3,
                "latest", List.of("续航强", "拍照好")));
        return p;
    }

    /** 评价集合：按 product_id + _id 游标翻页（93-02/93-11） */
    static List<Map<String, Object>> reviewsPage(List<Map<String, Object>> all,
                                                  String productId, String cursor, int size) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : all) {
            if (!productId.equals(r.get("product_id"))) {
                continue;
            }
            if (cursor != null && ((String) r.get("_id")).compareTo(cursor) <= 0) {
                continue; // _id 天然粗略有序，只往后翻
            }
            out.add(r);
            if (out.size() == size) {
                break;
            }
        }
        return out;
    }

    public static void main(String[] args) {
        System.out.println("========== 商品详情与评价库落地 ==========");

        // 1) 存储分工
        System.out.println("【存储分工】");
        System.out.println("  MySQL   : SKU/库存/订单（强事务，20/51 章）");
        System.out.println("  MongoDB : 商品详情（品类异构字段）+ 评价（93 章）");
        System.out.println("  Redis   : 热点详情缓存（25/81 章）");
        System.out.println("  ES      : 商品搜索副本（变更流驱动，38 章）");

        // 2) 读路径：一次投影 + 游标翻页
        System.out.println();
        System.out.println("【读路径】详情页一次投影读出（无二次回表）：");
        Map<String, Object> p = productDoc();
        System.out.println("  {title, price, params, review_summary} = "
                + p.get("title") + " / ￥" + p.get("price") + " / " + p.get("review_summary"));

        List<Map<String, Object>> reviews = new ArrayList<>();
        for (int i = 1; i <= 23; i++) {
            reviews.add(Map.of("_id", String.format("r%03d", i), "product_id", "g1",
                    "stars", i % 5 + 1, "content", "评价内容" + i));
        }
        String cursor = null;
        System.out.println();
        System.out.println("【评价游标翻页】每页 10 条，无 skip：");
        for (int page = 1; page <= 3; page++) {
            List<Map<String, Object>> rows = reviewsPage(reviews, "g1", cursor, 10);
            if (rows.isEmpty()) {
                System.out.println("  第" + page + "页：无数据");
                break;
            }
            cursor = (String) rows.get(rows.size() - 1).get("_id");
            System.out.printf("  第%d页：%s ... 下一页游标=%s%n", page,
                    rows.get(0).get("_id") + "~" + cursor, cursor);
        }

        // 3) 索引
        System.out.println();
        System.out.println("【索引】评价集合 {product_id:1, _id:1}");
        System.out.println("  ESR：等值 product_id=E，_id 排序=S；explain 检视比 10:10 ≈ 1:1");

        // 4) 写路径时序
        System.out.println();
        System.out.println("【改价时序】");
        System.out.println("  t0 MySQL 事务提交 price=4599（库存交易库先落）");
        System.out.println("  t1 变更流收到 update（changedFields={price:4599}）");
        System.out.println("  t2 删除 Redis key=product:g1（亚秒级，缓存不一致窗口≈t2-t0）");
        System.out.println("  t3 下个读请求 miss -> 从 MongoDB 回源重建 -> 用户看到新价格");
        System.out.println("  纪律：先改库后删缓存；删缓存失败靠变更流重试 + 81 章延迟双删兜底");

        // 5) 分片键
        System.out.println();
        System.out.println("【分片】评价集合按 productId 哈希：");
        System.out.println("  高基数（商品多）+ 查询必带 product_id（点射）+ 取值不随时间倾斜");
        System.out.println("  不带 product_id 的全局评价统计走离线（59/63 章），不做在线广播");
    }
}''',
        exercises=[
            "把案例改成可运行的三层结构：GoodsRepository（Mongo 语义）+ ReviewService（游标翻页）+ CacheLayer（get/delete），改价方法里严格按「MySQL 提交 → 变更流 → 删缓存」顺序调用，打印完整时序。",
            "为评价翻页加上一页/总数边界：末页不足 10 条时正确结束，空集合与游标越界都不抛异常；写 5 条断言（对照 33 章测试用例）。",
            "思考题：如果变更流在 t1 积压了 30 秒，这期间用户可能读到什么？给出「读旧值可接受的业务」与「不可接受必须回源 MySQL」的业务各一个，并说明缓存 TTL 为什么仍是最后一道防线。",
        ],
    ),
]
