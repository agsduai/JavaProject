# 第93章 MongoDB与文档数据库

MongoDB 是课程里缺席的最后一员主力持久化技术：MySQL 管强事务的关系数据、Redis 管纯内存的热点、ES 管全文检索，而「字段因品类而异、整对象读写、Schema 一直在变」的半结构化数据，正适合文档库。本章按「为什么需要文档数据库 → 文档CRUD → 查询进阶与数组字段 → 聚合管道 → 嵌入与引用建模 → 索引与执行计划 → 事务与写关注 → Spring Data MongoDB 分层 → 变更流与实时订阅 → 分片与副本集 → 商品详情与评价库综合案例」的顺序讲。所有示例仍是纯 JDK：双品类商品文档对比宽表、迷你文档库跑通 CRUD 与投影、$gt/$in/$or/$all 条件引擎、$match→$group→$sort→$project 管道模拟、嵌入/引用/混合 三种建模的读次对比、ESR 索引推荐与 explain 检视比、单文档原子 vs 多文档事务对照、w:1/w:majority 延迟账、派生查询名解析器、oplog 断点续传、哈希/范围分片与广播代价、端到端商品详情案例，全部真实运行。

### 93-01 为什么需要文档数据库

**知识点**
- **关系模型的痛点**：商品详情这类「字段多且因品类而异」的数据，在 MySQL 里要么宽表几百列、要么 EAV 拆行，**改一次字段要排队 DDL**（93-11 案例的现实起点）。
- **文档模型**：一条数据 = 一个 JSON/BSON 文档，字段随意、嵌套自然、**整对象一次读出**；但「无模式（schema-flexible）≠ 无设计」——建模纪律前移到「文档怎么组织」（93-05）。
- **MongoDB 的定位**：介于 MySQL（强关系、强事务）与 Redis（纯内存 KV）之间——**有索引、有聚合、有持久化的文档库**；选位口诀：交易用 MySQL、热点用 Redis、检索用 ES、**半结构化整对象读写用 MongoDB**。
- **BSON 与 _id**：BSON 是二进制 JSON，多出日期/32 位整数/二进制等类型；主键 `_id` 缺省是 ObjectId，**内嵌时间戳所以天然粗略有序**（93-11 评价游标翻页要用它）。
- **适用信号**：字段因品类而异、读多写少、整对象读写、Schema 频繁演进；**不适用**：多表强事务、复杂多表 JOIN、强一致的报表口径（这些留给 20/63/77 章）。
- 与已学章节的呼应：ch20 学过「建表与数据类型」，本章先问「为什么有些数据不适合建表」；ch39 讲海量数据分库分表，93-10 会给出另一条路；ch87 评价体系里的存储选型也在这里落地。
- 易错点：把「无模式」滥用成「想到什么存什么」；用拆表思维把一个文档拆成八个小集合再手动 JOIN；什么都塞一个文档顶到 16MB 上限。
- 关联：承接第20章 MySQL、第21章 JDBC、第25章 Redis、第38章 ES、第39章 分库分表、第77章 数据库内核；为无（本章为收官章）铺路。

**示例代码**
```java
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

public class WhyDocumentDb {
    /** 文档 = 嵌套 Map（模拟 BSON）；两条不同品类商品的字段完全不同 */
    static Map<String, Object> doc(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    /** 模拟 ObjectId：时间戳 + 随机数，天然粗略有序 */
    static String objectId() {
        long ts = Instant.now().getEpochSecond();
        int rand = (int) (Math.random() * 0xFFFFFF);
        return String.format("%08x%016x", ts, rand);
    }

    public static void main(String[] args) {
        // 1) 同一个集合里，两条文档结构可以完全不同——这是文档库的核心自由
        Map<String, Object> phone = doc(
                "_id", objectId(),
                "category", "数码", "title", "手机 X1", "price", 4999,
                "params", doc("screen", "6.7寸", "battery", "5000mAh", "weight_g", 193));
        Map<String, Object> shirt = doc(
                "_id", objectId(),
                "category", "服饰", "title", "棉麻衬衫", "price", 199,
                "sizes", new String[]{"S", "M", "L"},
                "color", "米白");

        System.out.println("【文档模型：一条数据一个文档，字段因品类而异】");
        phone.forEach((k, v) -> System.out.println("  数码: " + k + " = " + v));
        shirt.forEach((k, v) -> System.out.println("  服饰: " + k + " = " + v));

        // 2) 对比 MySQL 宽表：所有品类共享一张表，不用的列全是 NULL
        System.out.println();
        System.out.println("【MySQL 宽表 vs 文档】");
        System.out.printf("  宽表列数：数码用 %d 列，服饰用 %d 列，表却有 %d 列（其余全 NULL）%n",
                6, 5, 11);
        System.out.println("  文档：各存各的字段，读取时一次整对象带出，无 NULL 补齐");

        // 3) 选位对比表
        System.out.println();
        System.out.println("【四类存储的分工】");
        Map<String, String> roles = new LinkedHashMap<>();
        roles.put("MySQL", "交易/库存/账务：强事务、强关系（20/51 章）");
        roles.put("Redis", "热点缓存/计数器：纯内存、TTL（25/81 章）");
        roles.put("Elasticsearch", "全文检索/聚合分析：倒排索引（38 章）");
        roles.put("MongoDB", "商品详情/评价/用户档案：半结构化、整对象读写");
        roles.forEach((k, v) -> System.out.printf("  %-14s %s%n", k, v));

        // 4) 什么不该进来
        System.out.println();
        System.out.println("【不该选文档库的信号】多表强事务、复杂 JOIN、强一致报表口径"
                + " -> 仍交给 MySQL（20/77 章）");
    }
}
```

**课后练习**
1. 为你业务里一张「列多且经常 NULL」的表，按本章口诀判断是否适合迁到文档库，列出迁移后文档结构与保留在 MySQL 的部分。
2. 实现一个简化 ObjectId 生成器：时间戳（秒）+ 机器号 + 自增序列，要求同秒内生成的 _id 有序且不重复，并说明它为什么适合做游标翻页（93-11）。
3. 思考题：订单主表与订单明细为什么不适合合并成一个巨型文档？从 16MB 上限与「明细无限增长」两个角度分析。

### 93-02 文档CRUD：insert/find/update/delete

**知识点**
- **insertOne / insertMany**：不指定 `_id` 自动生成；`_id` 唯一，重复插入报 DuplicateKeyError——主键约束与 MySQL 一样存在。
- **find 三件套**：`sort`（排序）、`limit`（限量）、`skip`（跳过）对应 SQL 的 ORDER BY / LIMIT / OFFSET；**skip 深翻页是性能坑**（越翻越慢，39 章深分页同款问题，游标方案见 93-11）。
- **投影（projection）**：`find(filter, {"title": 1, "price": 1})` 只取需要的字段，省网络与内存；`_id` 默认总是返回，不要时要显式置 0。
- **updateOne / updateMany**：`$set` 部分更新——**可以顺手新增字段而不改任何表结构**，这是文档模型的独有便利；`$inc` 原子自增（库存/计数器常用）。
- **replaceOne vs updateOne**：replaceOne 是整文档替换（漏传字段=数据丢失），updateOne 配 $set 是部分更新——**业务代码里 99% 该用后者**。
- **deleteOne / deleteMany**：没有 undo，删除前先 find 预览命中数量；`countDocuments`（精确）与 `estimatedDocumentCount`（走元数据，近似）按场景选。
- 易错点：忘了投影导致大文档全量传输；把 updateOne 写成 replaceOne 把文档改残；skip 翻到第 1000 页还想快；删除集合/库操作在审批流之外执行。

**示例代码**
```java
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DocumentCrud {
    /** 迷你文档库：一个集合就是一个 List，_id -> 位置用 Map 加速 */
    static class MiniCollection {
        final String name;
        final List<Map<String, Object>> docs = new ArrayList<>();
        final Map<String, Integer> idIndex = new LinkedHashMap<>();
        int seq = 1;

        MiniCollection(String name) {
            this.name = name;
        }

        String insertOne(Map<String, Object> doc) {
            String id = doc.containsKey("_id") ? (String) doc.get("_id") : "id-" + seq++;
            if (idIndex.containsKey(id)) {
                throw new IllegalStateException("DuplicateKey: _id=" + id);
            }
            doc.put("_id", id);
            idIndex.put(id, docs.size());
            docs.add(doc);
            return id;
        }

        List<Map<String, Object>> find(Map<String, Object> filter, String[] projection) {
            List<Map<String, Object>> out = new ArrayList<>();
            for (Map<String, Object> d : docs) {
                if (match(d, filter)) {
                    if (projection == null) {
                        out.add(d);
                    } else {
                        Map<String, Object> p = new LinkedHashMap<>();
                        for (String key : projection) {
                            if (d.containsKey(key)) {
                                p.put(key, d.get(key));
                            }
                        }
                        p.put("_id", d.get("_id")); // _id 默认总是返回
                        out.add(p);
                    }
                }
            }
            return out;
        }

        int updateOne(String id, String setField, Object value) {
            Integer pos = idIndex.get(id);
            if (pos == null) {
                return 0;
            }
            docs.get(pos).put(setField, value); // $set：顺手新增字段也行
            return 1;
        }

        int deleteMany(Map<String, Object> filter) {
            int before = docs.size();
            docs.removeIf(d -> match(d, filter));
            idIndex.clear();
            for (int i = 0; i < docs.size(); i++) {
                idIndex.put((String) docs.get(i).get("_id"), i);
            }
            return before - docs.size();
        }

        static boolean match(Map<String, Object> d, Map<String, Object> f) {
            for (Map.Entry<String, Object> e : f.entrySet()) {
                if (!e.getValue().equals(d.get(e.getKey()))) {
                    return false;
                }
            }
            return true;
        }
    }

    public static void main(String[] args) {
        MiniCollection goods = new MiniCollection("goods");
        String a = goods.insertOne(new LinkedHashMap<>(Map.of("title", "手机 X1", "category", "数码", "price", 4999, "stock", 100)));
        goods.insertOne(new LinkedHashMap<>(Map.of("title", "耳机 P2", "category", "数码", "price", 399, "stock", 500)));
        goods.insertOne(new LinkedHashMap<>(Map.of("title", "棉麻衬衫", "category", "服饰", "price", 199, "stock", 300)));
        System.out.println("insert 完成，集合大小=" + goods.docs.size());

        try {
            goods.insertOne(new LinkedHashMap<>(Map.of("_id", a)));
        } catch (IllegalStateException e) {
            System.out.println("重复 _id -> " + e.getMessage());
        }

        // 投影查询：只取 title/price，_id 默认带出
        System.out.println("投影查询 category=数码 -> " + goods.find(
                Map.of("category", "数码"), new String[]{"title", "price"}));

        // $set：给服饰文档顺手加一个新字段，无需任何 DDL
        int n = goods.updateOne(goods.find(Map.of("category", "服饰"), null).get(0).get("_id").toString(), "season", "2026春");
        System.out.println("$set 新增字段 season，matched=" + n + " -> "
                + goods.find(Map.of("category", "服饰"), new String[]{"title", "season"}));

        // 删除前先 count 预览
        long hit = goods.find(Map.of("category", "服饰"), null).size();
        int deleted = goods.deleteMany(Map.of("category", "服饰"));
        System.out.println("deleteMany 预览命中=" + hit + "，实际删除=" + deleted
                + "，剩余=" + goods.docs.size());
    }
}
```

**课后练习**
1. 给 MiniCollection 增加 updateMany(filter, field, delta) 实现 $inc 语义：对 stock 做原子减库存，返回实际修改条数，并用并发两线程各扣 10 件验证不超卖（第 17 章 synchronized）。
2. 实现 sort + limit + skip 链式分页 find(filter, sortField, desc, limit, skip)，对 1 万条模拟数据做第 1 页与第 999 页的耗时对比，说明深分页问题。
3. 思考题：replaceOne 漏传字段会发生什么？设计一条团队规范（或封装一层 DAO）从机制上禁止误用。

### 93-03 查询进阶：条件、逻辑与数组字段

**知识点**
- **比较操作符**：`$gt/$gte/$lt/$lte/$ne/$in/$nin`，写法是 SQL WHERE 的「倒装」——`{"price": {"$gt": 100}}` 读作「price 大于 100」。
- **逻辑操作符**：同一文档多字段逗号并列 = 隐式 `$and`；`$or/$nor` 显式接条件数组；**同一字段要两个范围**（如 100~500）必须写进同一个操作符文档 `{"price":{"$gte":100,"$lte":500}}`。
- **数组字段的直觉匹配**：`{"tags": "促销"}` 直接命中「数组里含促销元素」的文档——不用写 any，MongoDB 对数组字段自动展开匹配（ch92 标签圈选同款思想）。
- `$all` 要求数组**同时包含**全部给定元素；`$size` 精确匹配长度（不能写范围）；对象数组要多条件用 **$elemMatch**（如 skills 含 {name:"java", level:$gte:5} 同一元素）。
- **点路径**：嵌套字段用 `"address.city"` 直达，不用先取出外层——与 ch20 的 JSON 函数、ch92 的标签字段访问一脉相承。
- `$exists` 查「有没有这个字段」、`$type` 查「字段什么类型」——无模式库的**数据体检必备**（同集合字段类型漂移是真实事故源）。
- 易错点：正则查询只有前缀锚定（^abc）才能走索引（93-06）；$size 写成范围直接报错；$or 里对同一字段放两个 $gt 结果与直觉不符（应合并进一个操作符文档）。

**示例代码**
```java
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;

public class QueryOperators {
    /** 支持 $gt/$gte/$in/$exists 与数组 $all/$size 的迷你查询引擎 */
    static boolean matchField(Object v, Object cond) {
        if (!(cond instanceof Map<?, ?> op)) {
            return String.valueOf(v).equals(String.valueOf(cond)) // 数组元素包含语义
                    || containsArray(v, cond);
        }
        for (Map.Entry<?, ?> e : op.entrySet()) {
            String k = String.valueOf(e.getKey());
            Object arg = e.getValue();
            boolean ok = switch (k) {
                case "$gt" -> cmp(v, arg) > 0;
                case "$gte" -> cmp(v, arg) >= 0;
                case "$lt" -> cmp(v, arg) < 0;
                case "$lte" -> cmp(v, arg) <= 0;
                case "$in" -> arg instanceof List<?> l && l.contains(v);
                case "$exists" -> (Boolean) arg == (v != null);
                case "$all" -> arg instanceof List<?> need && containsAll(v, need);
                case "$size" -> v instanceof List<?> l && l.size() == ((Number) arg).intValue();
                default -> throw new IllegalArgumentException("不支持 " + k);
            };
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    static int cmp(Object a, Object b) {
        return ((Comparable<Object>) a).compareTo(b);
    }

    static boolean containsArray(Object v, Object one) {
        if (v instanceof List<?> l) {
            for (Object e : l) {
                if (String.valueOf(e).equals(String.valueOf(one))) {
                    return true;
                }
            }
        }
        return false;
    }

    static boolean containsAll(Object v, List<?> need) {
        if (!(v instanceof List<?> l)) {
            return false;
        }
        for (Object n : need) {
            boolean found = false;
            for (Object e : l) {
                if (String.valueOf(e).equals(String.valueOf(n))) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                return false;
            }
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    static boolean match(Map<String, Object> d, Map<String, Object> q) {
        for (Map.Entry<String, Object> e : q.entrySet()) {
            if (e.getKey().equals("$or")) {
                boolean any = false;
                for (Object sub : (List<?>) e.getValue()) {
                    if (match(d, (Map<String, Object>) sub)) {
                        any = true;
                        break;
                    }
                }
                if (!any) {
                    return false;
                }
            } else {
                Object v = d.get(e.getKey());
                if (v == null || !matchField(v, e.getValue())) {
                    return false;
                }
            }
        }
        return true;
    }

    public static void main(String[] args) {
        List<Map<String, Object>> goods = new ArrayList<>();
        goods.add(new LinkedHashMap<>(Map.of("title", "手机 X1", "category", "数码", "price", 4999, "tags", List.of("新品", "5G"))));
        goods.add(new LinkedHashMap<>(Map.of("title", "耳机 P2", "category", "数码", "price", 399, "tags", List.of("促销"))));
        goods.add(new LinkedHashMap<>(Map.of("title", "棉麻衬衫", "category", "服饰", "price", 199, "tags", List.of("促销", "新品"))));
        goods.add(new LinkedHashMap<>(Map.of("title", "帆布鞋", "category", "服饰", "price", 129, "tags", List.of("清仓"))));

        System.out.println("price $gt 300        -> "
                + goods.stream().filter(d -> match(d, Map.of("price", Map.of("$gt", 300)))).map(d -> d.get("title")).toList());
        System.out.println("price $gte100 $lte500 -> "
                + goods.stream().filter(d -> match(d, Map.of("price", Map.of("$gte", 100, "$lte", 500)))).map(d -> d.get("title")).toList());
        System.out.println("category $in 数码/服饰 且 price>200 -> "
                + goods.stream().filter(d -> match(d, new LinkedHashMap<>(Map.of("category", Map.of("$in", List.of("数码", "服饰")))))).filter(d -> match(d, Map.of("price", Map.of("$gt", 200)))).map(d -> d.get("title")).toList());
        System.out.println("$or [category=服饰, price>4000] -> "
                + goods.stream().filter(d -> match(d, Map.of("$or", List.of(Map.of("category", "服饰"), Map.of("price", Map.of("$gt", 4000)))))).map(d -> d.get("title")).toList());
        System.out.println("tags $all [促销,新品] -> "
                + goods.stream().filter(d -> match(d, Map.of("tags", Map.of("$all", List.of("促销", "新品"))))).map(d -> d.get("title")).toList());
        System.out.println("tags 含「促销」（数组直觉匹配） -> "
                + goods.stream().filter(d -> match(d, Map.of("tags", "促销"))).map(d -> d.get("title")).toList());
        System.out.println("tags $size 1 -> "
                + goods.stream().filter(d -> match(d, Map.of("tags", Map.of("$size", 1)))).map(d -> d.get("title")).toList());
    }
}
```

**课后练习**
1. 为查询引擎补上 $ne/$nin/$not/$elemMatch 四个操作符，并用「price 不等于 199 且 category 不在服饰」等 6 组查询验证，说明 $not 的操作数为什么是操作符文档而不是值，$elemMatch 为什么不能用两个平铺条件代替。
2. 实现点路径取值 getIn(doc, "address.city")：支持任意深度嵌套，然后改造 matchField 支持 "address.city": "杭州" 查询，并测试字段缺失时返回 null 的行为。
3. 思考题：tags 数组 10 万条文档里查询「含促销」没有索引会怎样？对比 ch34 哈希表与 92-09 倒排索引，说明给数组字段建多键索引（multikey）解决的是什么问题。

### 93-04 聚合管道 Aggregation

**知识点**
- **聚合 = 流水线**：文档依次流过多个阶段，上一站的输出就是下一站的输入——`$match`（过滤）→ `$group`（分组）→ `$sort`（排序）→ `$project`（整形）→ `$limit/$skip`。
- **$group 的 `_id` 就是分组键**：可以是单字段，也可以是组合键文档；累加器 `$sum/$avg/$min/$max/$count` 负责统计——与 SQL 的 GROUP BY + 聚合函数一一对应（20-05 呼应）。
- **$project**：重命名、算计算字段、剔除字段，是「输出长什么样」的最后一站；`$unwind` 把数组**拆成多行**再分组——「展开再聚合」是文档库的招牌动作（一单多商品拆行统计）。
- **顺序即性能**：`$match` 放最前面先减量，聚合面越小越快——与 39 章深分页（延迟关联先减量再取行）、46 章 Parquet 统计裁剪是同一条原则。
- **多级 $group**：第一轮按天、第二轮按月，可以实现同比/环比这类两段计算，对应 SQL 的子查询嵌套。
- 易错点：$group 之后只剩 `_id` 与累加字段，原字段全部丢失（要带走请放进累加器如 $first/$push）；$sort 放 $group 前后语义不同（前者排原始文档、后者排分组结果）；大聚合默认 100MB 内存上限，先 $match 减量或 allowDiskUse 落盘。

**示例代码**
```java
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.DoubleSummaryStatistics;
import java.util.stream.Collectors;

public class AggregationPipeline {
    record Order(String id, String category, int price, int qty, List<String> tags) {
        Map<String, Object> toDoc() {
            return new LinkedHashMap<>(Map.of("id", id, "category", category,
                    "price", price, "qty", qty, "tags", tags));
        }
    }

    public static void main(String[] args) {
        List<Order> orders = List.of(
                new Order("o1", "数码", 4999, 1, List.of("5G", "新品")),
                new Order("o2", "数码", 399, 3, List.of("促销")),
                new Order("o3", "服饰", 199, 2, List.of("新品")),
                new Order("o4", "服饰", 129, 5, List.of("清仓", "促销")),
                new Order("o5", "家居", 89, 4, List.of("日用")));

        // 1) $match -> $group -> $sort：类目销售额与均价
        System.out.println("【管道1】$match(price>100) -> $group(类目: 销售额/均价/单数) -> $sort(销售额 desc)");
        System.out.println("  SQL 对照: SELECT category, SUM(price*qty), AVG(price) ... WHERE price>100 GROUP BY category ORDER BY 2 DESC");
        orders.stream()
                .filter(o -> o.price() > 100)                       // $match 先减量
                .collect(Collectors.groupingBy(Order::category,
                        Collectors.summingInt(o -> o.price() * o.qty())))
                .entrySet().stream()
                .sorted((a, b) -> b.getValue() - a.getValue())      // $sort
                .forEach(e -> {
                    List<Order> sub = orders.stream().filter(o -> o.category().equals(e.getKey())
                            && o.price() > 100).toList();
                    DoubleSummaryStatistics st = sub.stream().mapToDouble(Order::price).summaryStatistics();
                    System.out.printf("  %-4s 销售额=%6d  均价=%7.1f  单数=%d%n",
                            e.getKey(), e.getValue(), st.getAverage(), sub.size());
                });

        // 2) $unwind：把 tags 拆成多行再统计每个标签出现在多少订单里
        System.out.println();
        System.out.println("【管道2】$unwind(tags) -> $group(tag: 订单数) -> $sort");
        Map<String, Long> tagCount = new LinkedHashMap<>();
        for (Order o : orders) {
            for (String t : o.tags()) {
                tagCount.merge(t, 1L, Long::sum);
            }
        }
        tagCount.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                .forEach(e -> System.out.printf("  %-4s 出现 %d 次%n", e.getKey(), e.getValue()));

        // 3) $project：重命名 + 计算字段 + 剔除
        System.out.println();
        System.out.println("【管道3】$project(输出 name=category, turnover=price*qty, 剔除 tags)");
        orders.stream().limit(2).forEach(o -> {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("name", o.category());
            out.put("turnover", o.price() * o.qty());
            System.out.println("  " + out);
        });

        // 4) 多级 $group：先按类目取最大单价，再算「各类目占总额比例」
        System.out.println();
        System.out.println("【管道4】两级 $group：类目小计 -> 占总销售额比例");
        int total = orders.stream().mapToInt(o -> o.price() * o.qty()).sum();
        orders.stream()
                .collect(Collectors.groupingBy(Order::category,
                        Collectors.summingInt(o -> o.price() * o.qty())))
                .forEach((k, v) -> System.out.printf("  %-4s %5d 元（%.1f%%）%n", k, v, v * 100.0 / total));
    }
}
```

**课后练习**
1. 在订单数据上追加下单日期字段，写「两级 $group」管道：先按 类目+日期 统计日销售额，再按类目汇总月销售额，输出对照表。
2. 实现 $unwind 的 preserveNullAndEmptyIndexes 语义：tags 为空数组的订单拆行后是「消失」还是保留一条 tags=null？用数据验证并说明对统计口径的影响。
3. 思考题：一个聚合先 $sort 再 $limit 与先 $limit 再 $sort 结果有何不同？$group 后取「每组前 3 名」为什么不加 $topN 时容易写错？

### 93-05 文档建模：嵌入 vs 引用

**知识点**
- **一对多的三种建法**：**嵌入**（子文档数组放进父文档）、**引用**（父文档只存子的 `_id`，查询时二次取）、**混合**（父嵌常用摘要、全量明细引用）——没有对错，只有读写模式匹配与否。
- **决策三问**：①父子**总是一起读**吗？②子会**无限增长**吗（单文档 16MB 上限）？③需要**按子维度独立查询/排序**吗？三问全「是/否」倾向就明显了。
- **嵌入的收益与代价**：一次读出零 JOIN（读放大最小）；代价是更新要同步整文档、存储放大、增长受限——「评论塞商品文档」会在 16MB 处爆炸，**必须拆出去引用**。
- **快照型数据要嵌入且不回填**：订单里的商品价格、收货地址是**下单那一刻的定格**，嵌进订单文档永不更新——既保审计正确又免去关联查询（与 51 章支付凭证、84 章履约快照同理）。
- **引用没有外键**：引用指向的文档可能已删除，一致性靠应用层校验或多文档事务（93-07）兜底——这是文档库「自由」的对价（20 章外键约束在此缺席）。
- **多对多**：用中间集合存两端 `_id`（同 20 章关联表思想），不要在两端互嵌数组无限膨胀。
- 易错点：嵌套超过 3 层（难索引、难读、难更新）；把「someday 可能用到」的字段全塞进文档；用了引用却忘了给引用字段建索引（93-06）；反过来把高频更新字段嵌进大文档（每次改一个数字重写整文档）。

**示例代码**
```java
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;

public class DocumentModeling {
    /** 商品 + 评价的三种建法：读放大与增长风险对比 */
    record Review(String id, String user, int stars, String content) {
    }

    public static void main(String[] args) {
        List<Review> reviews = List.of(
                new Review("r1", "u1", 5, "很好用"),
                new Review("r2", "u2", 4, "性价比高"),
                new Review("r3", "u3", 3, "一般"));

        // 方案A：嵌入——商品文档直接带评论数组
        Map<String, Object> embedded = new LinkedHashMap<>();
        embedded.put("title", "手机 X1");
        embedded.put("reviews", reviews.stream().map(r -> Map.of(
                "user", r.user(), "stars", r.stars())).toList());
        System.out.println("【A 嵌入】商品详情页 1 次读取全部拿到：");
        embedded.forEach((k, v) -> System.out.println("  " + k + " = " + v));
        System.out.println("  风险：评价涨到 10 万条 -> 文档逼近 16MB，商品文档被读放大");

        // 方案B：引用——商品只存评价 _id
        Map<String, Object> reference = new LinkedHashMap<>();
        reference.put("title", "手机 X1");
        reference.put("review_ids", reviews.stream().map(Review::id).toList());
        System.out.println();
        System.out.println("【B 引用】商品文档小而稳：");
        reference.forEach((k, v) -> System.out.println("  " + k + " = " + v));
        System.out.println("  代价：详情页要 1+N 次读取（商品 1 次 + 每条评价 1 次）");

        // 方案C：混合——嵌「最新 3 条摘要」，全量在独立集合
        Map<String, Object> hybrid = new LinkedHashMap<>();
        hybrid.put("title", "手机 X1");
        hybrid.put("review_summary", Map.of("count", 102_400, "avg_stars", 4.3,
                "latest", reviews.stream().limit(2).map(Review::content).toList()));
        System.out.println();
        System.out.println("【C 混合】详情页 1 次读出摘要，评价列表独立分页：");
        hybrid.forEach((k, v) -> System.out.println("  " + k + " = " + v));
        System.out.println("  评价列表按 _id 游标分页（93-11），摘要由异步任务回填");

        // 决策三问打分
        System.out.println();
        System.out.println("【决策三问】");
        String[][] qs = {
                {"一起读吗", "详情页要评论摘要 -> 是", "倾向嵌入摘要"},
                {"会无限增长吗", "评论 10 万+ -> 是", "倾向引用全量"},
                {"按子维度查吗", "按星级/用户查评论 -> 是", "倾向引用 + 独立索引"},
        };
        for (String[] q : qs) {
            System.out.printf("  %-8s | %-28s | %s%n", q[0], q[1], q[2]);
        }
        System.out.println("  结论：商品嵌评价摘要 + 评价独立集合引用商品 _id（方案C）");
    }
}
```

**课后练习**
1. 为「课程 + 章节 + 学习进度」做建模：课程详情页要展示章节标题列表，学习进度按用户×章节高频更新。用决策三问给出文档结构，并说明进度为什么不嵌进课程文档。
2. 实现「快照定价」：下单时把商品价格、名称嵌进订单文档，随后商品改价、改名，验证订单里的快照不变，并解释审计场景为什么必须这样。
3. 思考题：引用商品 _id 的评价集合，如果没有对 product_id 建索引，「查某商品的全部评价」会是什么执行形态？结合 93-06 的 explain 指标量化。

### 93-06 索引与执行计划

**知识点**
- **默认只有 _id 索引**：任何其他查询没索引就是 **COLLSCAN（全集合扫描）**——与 20 章全表扫、77 章 B+ 树同一件事的文档库版本。
- **复合索引与 ESR 原则**：**E**quality 等值字段在前 → **S**ort 排序字段居中 → **R**ange 范围字段殿后；顺序错了，排序就要在内存里现做（sort 阶段超 100MB 直接报错）。
- **explain 三档**：`queryPlanner` 只看选了什么计划；`executionStats` 真实执行，看 **totalDocsExamined / nReturned 的检视比**——比值越接近 1 越健康，1 万比 10 就是没走对索引（77 章执行计划同款方法论）。
- **覆盖查询（covered query）**：查询条件 + 投影字段全部在索引里时**不回表取文档**——与 77 章覆盖索引完全同构，是详情页 QPS 的最后一档加速。
- **部分索引 / TTL 索引**：只给满足条件的文档建索引（如 only 未完成订单）省空间省写放大；**TTL 索引**按时间自动删文档——会话、验证码、临时任务场景对照 25 章 Redis 过期。
- **索引的写税**：每个索引都让写入多维护一棵树——写入密集集合要克制；低选择性字段（性别、状态）单独建索引几乎无效（区分度思想同 77 章）。
- 易错点：正则只有前缀锚定 `^abc` 走索引，中间匹配 `abc.*` 不走；$in 大列表让索引退化；为每个查询各建一个索引而不是合并成复合索引；建了索引从不看 explain 就上线。

**示例代码**
```java
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class IndexAndExplain {
    /** ESR 索引顾问 + explain 检视比模拟 */
    record QueryPlan(String desc, long docsExamined, long nReturned) {
        double ratio() {
            return nReturned == 0 ? Double.POSITIVE_INFINITY : (double) docsExamined / nReturned;
        }
    }

    /** 按 ESR 顺序给查询推荐复合索引字段顺序 */
    static String esrIndex(String eq, String sortField, String range) {
        StringBuilder sb = new StringBuilder("{ ");
        if (eq != null) {
            sb.append(eq).append(": 1, ");
        }
        if (sortField != null) {
            sb.append(sortField).append(": -1, ");
        }
        if (range != null) {
            sb.append(range).append(": 1");
        }
        return sb.append(" }").toString().replaceAll(", }$", " }");
    }

    public static void main(String[] args) {
        // 1) 详情页查询：类目等值 + 销量倒序 + 价格区间
        System.out.println("【查询】{category: \"数码\"} 排序 sales desc 范围 price 100~3000");
        System.out.println("ESR 推荐索引 = " + esrIndex("category", "sales", "price"));
        System.out.println("  E=category(等值) S=sales(排序) R=price(范围) —— 顺序不可换");

        // 2) explain executionStats：有没有索引差多少
        System.out.println();
        System.out.println("【explain】检视比 = totalDocsExamined / nReturned");
        List<QueryPlan> plans = List.of(
                new QueryPlan("COLLSCAN 无索引（10 万文档取 50 条）", 100_000, 50),
                new QueryPlan("IXSCAN 但字段顺序错（先 range）", 12_000, 50),
                new QueryPlan("IXSCAN ESR 正确 + 覆盖投影", 57, 50));
        for (QueryPlan p : plans) {
            System.out.printf("  %-38s examined=%7d returned=%3d 检视比=%8.0f%n",
                    p.desc(), p.docsExamined(), p.nReturned(), p.ratio());
        }
        System.out.println("  判据：检视比接近 1 才叫走对了索引；>100 先修索引再谈加机器");

        // 3) 覆盖查询：条件与投影全在索引里，不回表
        System.out.println();
        System.out.println("【覆盖查询】索引 {category:1, sales:-1, price:1} 查 category+投影 sales/price");
        System.out.println("  totalDocsExamined=0（只读索引），fetch 阶段消失 —— 77 章覆盖索引同款");

        // 4) TTL 索引：验证码文档 300 秒后由 mongod 自动删除
        System.out.println();
        System.out.println("【TTL 索引】expireAfterSeconds=300");
        long now = System.currentTimeMillis() / 1000;
        Map<String, Long> captcha = new LinkedHashMap<>();
        captcha.put("c1", now - 100); // 存活
        captcha.put("c2", now - 301); // 过期
        captcha.forEach((k, v) -> System.out.printf("  %s 创建于 %ds 前 -> %s%n",
                k, now - v, now - v > 300 ? "TTL 后台删除" : "存活"));

        // 5) 写税
        System.out.println();
        System.out.println("【索引不是越多越好】每个索引：写入多一棵树 + 内存一份驻留");
        System.out.println("  规则：读密集集合按 ESR 精建；写入密集集合宁可用 COLLSCAN 的低频查询也不滥建");
    }
}
```

**课后练习**
1. 给「订单集合：{userId 等值, createdAt 排序, amount 范围}」写出 ESR 索引；再把范围字段挪到最前，画两次执行的 examined/returned 对比，解释为什么 E 在前 S 在中 R 在后。
2. 为 MiniCollection（93-02）实现一个真索引：category -> 文档位置的倒排 Map，用 1 万条数据对比有索引与无索引的查询扫描次数，输出你自己的 executionStats。
3. 思考题：TTL 索引与 Redis 的 EXPIRE 有什么本质差别（谁负责删除、删除精度、能否当主键）？哪些场景两者都能用，你选哪个，为什么？

### 93-07 事务与写关注

**知识点**
- **单文档原子性是文档库的第一设计原则**：一次 updateOne 对一个文档天然原子——**把「必须一起变」的字段组织进同一文档**（余额+冻结额、计数器+版本号），是最便宜的「事务」。
- **多文档事务（4.0+）**：startSession → startTransaction → commit/abort，跨集合/跨文档 ACID；但锁与快照开销大——**能用单文档建模就不要开事务**（与 45 章共识代价、51 章资金事务同理）。
- **writeConcern 写关注**：`w:1` 主节点确认即返回（快，故障时可能丢已确认写）；`w:majority` 多数派确认（慢，但已确认写不会被选举回滚）——**就是 45 章 Quorum 读写在写路径的应用**。
- **readConcern 读关注**：`local` 可能读到未多数派确认的数据；`majority` 只读已确认数据；`snapshot` 事务内一致性快照——与 77 章 MVCC 的读视图同一思想。
- **retryable writes**：网络抖动时驱动自动重试一次写操作，靠 `_id` 保证幂等——业务仍要自己兜底（27 章幂等清单照样适用）。
- **因果一致性**：读己之写场景（改完头像马上看）可让读跟随上次写的时间戳路由——比强制读主更省，比放任延迟更稳。
- 易错点：事务里做 RPC/慢计算（长时间占住快照）；无脑全开 w:majority（写延迟近乎翻倍）；以为「文档库不用管事务」把转账拆成两次 updateOne；用事务替代建模（该嵌入的不嵌入）。

**示例代码**
```java
import java.util.LinkedHashMap;
import java.util.Map;

public class TransactionAndWriteConcern {
    static class Account {
        String name;
        long balanceFen;
        Account(String name, long balanceFen) {
            this.name = name;
            this.balanceFen = balanceFen;
        }
        @Override
        public String toString() {
            return name + "=" + balanceFen + "分";
        }
    }

    public static void main(String[] args) {
        // 1) 单文档原子性：余额+冻结额一起变，一次 updateOne 完成
        System.out.println("【单文档原子性】账户文档 {balance, frozen} 一次 $inc 同时改两个字段");
        Map<String, Object> account = new LinkedHashMap<>();
        account.put("user", "u1");
        account.put("balance", 10000);
        account.put("frozen", 0);
        System.out.println("  冻结 3000：balance -= 3000, frozen += 3000（同一文档同一原子操作）");
        account.put("balance", (Integer) account.get("balance") - 3000);
        account.put("frozen", (Integer) account.get("frozen") + 3000);
        System.out.println("  " + account + " <- 不可能看到改了一半的状态");

        // 2) 多文档转账：没有事务 vs 有事务
        System.out.println();
        System.out.println("【多文档转账】A -> B 各 2000 分");
        Account a = new Account("A", 5000);
        Account b = new Account("B", 1000);

        System.out.println("  无事务（第一次 update 成功、进程崩溃）：");
        a.balanceFen -= 2000;
        System.out.println("    A 已扣，B 未加 -> " + a + ", " + b + "  <- 2000 分凭空消失");
        System.out.println("  有事务（两步同一事务）：");
        Account a2 = new Account("A", 5000);
        Account b2 = new Account("B", 1000);
        a2.balanceFen -= 2000;
        boolean crash = false;
        if (!crash) {
            b2.balanceFen += 2000;
            System.out.println("    commit -> " + a2 + ", " + b2);
        } else {
            System.out.println("    abort -> " + a2 + ", " + b2 + "（回到 5000/1000）");
        }

        // 3) writeConcern 的账本
        System.out.println();
        System.out.println("【writeConcern】");
        System.out.printf("  %-12s 写延迟 ~%dms | 已确认写在主故障时 %s%n", "w:1", 2, "可能被回滚丢失");
        System.out.printf("  %-12s 写延迟 ~%dms | 已确认写在主故障时 %s%n", "w:majority", 5, "多数派持有，不丢");
        System.out.println("  选择：日志/埋点用 w:1；资金/库存关键写用 w:majority（45 章 Quorum）");

        // 4) readConcern
        System.out.println();
        System.out.println("【readConcern】local 快但可能读到未确认数据；majority 稳；事务内用 snapshot");
        System.out.println("  口诀：读报表 local，读资金 majority，事务内 snapshot");
    }
}
```

**课后练习**
1. 把「账户 + 流水」设计成文档模型：余额变更用单文档原子更新，流水独立集合追加写入；模拟「扣款成功、写流水失败」的故障，给出用事务或补偿修复的两版方案并比较。
2. 实现一个带重试的 updateOne 封装：网络异常（模拟抛 IllegalStateException）时最多重试 2 次，用 _id + 版本号字段保证重试不重复生效（对应 retryable writes 原理）。
3. 思考题：为什么「秒杀库存」即使文档库也常把库存文档 + 扣减日志分开存再对账，而不是全部塞一个文档？从单文档大小、更新频率、审计三个角度分析。

### 93-08 Spring Data MongoDB 分层用法

**知识点**
- **两把刀**：`MongoRepository`——接口声明即实现，方法名派生查询（findByCategoryAndPriceLessThan 自动翻译成条件）；`MongoTemplate`——手写 Criteria/Query，复杂条件、聚合、批量用它。**约定覆盖 80% 简单场景，Template 收拾 20% 硬骨头**。
- **分层纪律**：Controller 只碰 DTO，Service 依赖 Repository/Template，**禁止在 Controller 直接摸库**；查询逻辑优先长在 Repository 派生方法或 @Query 注解里，长不出来再下沉到 Template。
- **实体映射三件套**：`@Document("collection")` 指定集合名、`@Id` 标主键、`@Field("biz_name")` 改字段名；BigDecimal/LocalDate 等类型要显式注册 Converter，否则**悄悄存成别的类型**（老坑）。
- **分页**：Repository 的 Pageable 是 skip+limit 的封装——翻到深处照样慢；**深翻页一律换 _id 游标**（39 章方案，93-11 落地）。
- **派生查询的可读性边界**：findByCategoryAndSalesAuthorityCodeAndStatusOrderBySalesDesc 这种方法名本身就是坏味道——**可读性优先于约定**，写 @Query 或 Template 更诚实。
- **N+1 与注入**：循环里逐个 findById 是文档版 N+1，用 `$in` 一次批量取回；把用户输入拼进查询字符串是注入同款（21 章 SQL 注入的 NoSQL 版），必须参数化 Criteria。
- 易错点：实体字段名与文档字段对不上**不报错、静默映射成 null**（比异常更可怕）；Repository 与 Template 混用导致同一集合两套命名；把聚合逻辑散落在多个 Service 里无人维护。

**示例代码**
```java
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;

public class SpringDataMongo {
    record Goods(String id, String category, int price, int sales) {
        Map<String, Object> doc() {
            return new LinkedHashMap<>(Map.of("_id", id, "category", category,
                    "price", price, "sales", sales));
        }
    }

    /** 简化的 Criteria：条件用类型安全的 builder 拼，杜绝字符串拼接 */
    record Criteria(String field, String op, Object value) {
        static Criteria is(String field, Object v) {
            return new Criteria(field, "eq", v);
        }
        static Criteria lt(String field, Object v) {
            return new Criteria(field, "lt", v);
        }
        static Criteria gt(String field, Object v) {
            return new Criteria(field, "gt", v);
        }
        String toMongo() {
            return "eq".equals(op) ? field + ": " + value : field + ": {$" + op + ": " + value + "}";
        }
    }

    /** MongoRepository 模拟：方法名派生查询 */
    static class GoodsRepository {
        final List<Goods> store;

        GoodsRepository(List<Goods> store) {
            this.store = store;
        }

        /** findByCategoryAndPriceLessThan —— 派生查询名解析器 */
        List<Goods> findByCategoryAndPriceLessThan(String category, int price) {
            Criteria[] cs = {Criteria.is("category", category), Criteria.lt("price", price)};
            System.out.println("  [派生] findByCategoryAndPriceLessThan -> "
                    + cs[0].toMongo() + " AND " + cs[1].toMongo());
            return store.stream().filter(g -> g.category().equals(category)
                    && g.price() < price).toList();
        }

        /** $in 批量取回，替代循环 findById */
        List<Goods> findAllByIdIn(List<String> ids) {
            System.out.println("  [派生] findAllByIdIn -> _id: {$in: " + ids + "}");
            return store.stream().filter(g -> ids.contains(g.id())).toList();
        }
    }

    /** MongoTemplate 模拟：手写 Criteria 组合 */
    static class GoodsTemplate {
        final List<Goods> store;

        GoodsTemplate(List<Goods> store) {
            this.store = store;
        }

        List<Goods> find(List<Criteria> cs) {
            System.out.println("  [模板] find(" + cs.stream().map(Criteria::toMongo)
                    .reduce((a, b) -> a + ", " + b).orElse("{}") + ")");
            return store.stream().filter(g -> cs.stream().allMatch(c -> switch (c.op()) {
                case "eq" -> field(g, c.field()).equals(c.value());
                case "lt" -> toInt(field(g, c.field())) < toInt(c.value());
                case "gt" -> toInt(field(g, c.field())) > toInt(c.value());
                default -> false;
            })).toList();
        }

        static Object field(Goods g, String f) {
            return switch (f) {
                case "category" -> g.category();
                case "price" -> g.price();
                case "sales" -> g.sales();
                default -> null;
            };
        }

        static int toInt(Object o) {
            return ((Number) o).intValue();
        }
    }

    public static void main(String[] args) {
        List<Goods> store = List.of(
                new Goods("g1", "数码", 4999, 900),
                new Goods("g2", "数码", 399, 8800),
                new Goods("g3", "服饰", 199, 6000),
                new Goods("g4", "服饰", 129, 15000));

        System.out.println("【Repository：简单 CRUD 走约定】");
        GoodsRepository repo = new GoodsRepository(store);
        repo.findByCategoryAndPriceLessThan("数码", 4000).forEach(g -> System.out.println("    " + g));
        repo.findAllByIdIn(List.of("g1", "g3")).forEach(g -> System.out.println("    " + g));

        System.out.println();
        System.out.println("【Template：复杂条件走手写】");
        GoodsTemplate tpl = new GoodsTemplate(store);
        tpl.find(List.of(Criteria.is("category", "服饰"), Criteria.gt("sales", 7000)))
                .forEach(g -> System.out.println("    " + g));

        System.out.println();
        System.out.println("【分层纪律】Controller(DTO) -> Service(业务) -> Repository/Template(数据)");
        System.out.println("  反例：循环 findById（N+1）、字符串拼查询（注入）、方法名 60 个字符长");
    }
}
```

**课后练习**
1. 给 GoodsRepository 增加 findByCategoryAndSalesGreaterThanOrderBySalesDesc 派生方法：先把方法名解析成 Criteria + 排序再执行；然后把同一个查询改写成 @Query 风格，对比两种写法的可读性。
2. 模拟「静默映射坑」：实体字段 priceCents 与文档字段 price 对不上，打印映射结果为 null 的现象；再用 @Field 修复并总结上线路径（启动时字段比对检查）。
3. 思考题：Controller 里直接注入 Template 写查询为什么是坏味道？从测试替身（33 章 Mock）、查询复用、权限校验三处各给一个理由。

### 93-09 变更流 Change Streams 与实时同步

**知识点**
- **Change Streams = 订阅 oplog**：副本集把每次写记成 oplog（oplog 是一个**定容集合**，旧记录滚动淘汰），应用订阅它得到 insert/update/delete 事件——与 43 章 CDC、62 章 Kafka 日志、78 章事件驱动是同一家族。
- **resume token 断点续传**：每条变更带一个不透明令牌，客户端记下「处理到哪」，重连后从令牌继续——**at-least-once** 语义：可能重复，绝不丢（对照 28 章 ACK 重试、62 章 offset 管理）。
- **幂等消费是必须的**：同一条变更可能送达两次，下游写库/删缓存要按「文档 _id + 版本号」去重（28-05、78-03 同款纪律）。
- **三种典型链路**：①MongoDB → 变更流 → 删 Redis 缓存（81 章缓存一致性落地）；②→ MQ/Kafka → 下游系统（78 章事件驱动）；③→ ES（38 章搜索库跟随主库，对应 38-09 数据同步）。
- **更新事件的字段级 diff**：updateDescription 给出 changedFields 与 removedFields，只同步变化字段，避免整文档搬运。
- **全量 + 增量**：新接入方先 dump 全量、记录起点令牌，再追增量——顺序不能反（对照 43-09 CDC 入仓的 bootstrap 流程）。
- 易错点：把变更流当消息队列用（oplog 会淘汰、不能回放任意历史、没有分区键顺序保证）；单线程消费追不上高峰（要按 _id 哈希分发到 worker）；删除事件只有 _id 没有旧文档（需要前置镜像）。

**示例代码**
```java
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
```

**课后练习**
1. 把 IdempotentConsumer 的去重从「ts 集合」改成「_id + 版本号」：同一文档的旧版本事件晚到要被丢弃，输出每个事件的处理决策。
2. 实现「全量 + 增量」引导器：全量导出耗时 30 秒（模拟 sleep 30ms × 30 批），期间 oplog 持续增长，验证引导结束后增量补齐了全量窗口内的变更，总数与源端一致。
3. 思考题：为什么变更流不能替代 Kafka 承担「任意时间回放」？从 oplog 定容淘汰、单副本集范围、无业务分区键三点分析，并给出二者配合的架构。

### 93-10 分片与副本集

**知识点**
- **副本集（replica set）解决高可用**：一主多从，主写从读，心跳 + 选举（Raft 家族的工程实现，对照 45-03/45-04）；默认**写多数派**才算确认（93-07 的 w:majority）。
- **分片（sharding）解决水平扩展**：数据按 **shard key** 分散到多个副本集；mongos 路由 + config server 存元数据——与 39 章分库分表是同一个问题的托管版。
- **好分片键三条件**：**高基数**（取值足够多，否则大分片无法再切）、**低频率**（取值不随时间单调倾斜，避免热点）、**查询常带**（带分片键的查询点射一个分片；不带则 **scatter-gather 广播**到所有分片）。
- **三种分片策略**：范围分片（支持范围查询，易热点）、哈希分片（均匀但只支持等值）、**区域/zone 分片**（按地理或租户钉到指定分片，55 章多租户、67 章 LBS 呼应）。
- **广播查询的代价**：N 个分片 = N 次网络往返 + 结果归并排序；count/分页/唯一约束在不带分片键时全部变贵——**唯一索引在分片集合上必须以分片键开头**。
- **扩缩容不是 rehash 重来**：MongoDB 按 chunk（默认 64MB）迁移，在线均衡，业务无感；但迁移期有额外 IO，大促窗口冻结 balancer（对照 39-06 扩容、56 章大促手册）。
- 易错点：选 ObjectId 当前缀做范围分片键（时间单调 = 所有写入压在最后一个分片）；分片后期待跨分片 JOIN；以为加了分片就能解决「不带分片键的分页深翻」（广播 + 归并只会更慢）。

**示例代码**
```java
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
```

**课后练习**
1. 扩展 Shard 模拟范围分片（key 区间：A[0,100)、B[100,200)），分别写入 1、99、100、199，验证点射查询与范围查询（90~110）各访问哪些分片，并解释范围分片为何容易产生写热点。
2. 实现 scatter-gather 的分页归并：每个分片返回按 _id 排序的一页，用归并排序合并出全局第 2 页，量化「翻到第 100 页」时每个分片要扫描的数据量。
3. 思考题：订单集合按 userId 哈希分片后，「按订单号 _id 查单」怎么办？给出两种工程方案（冗余映射表 / geneID 内含 userId）并比较查询路径与写入成本（对照 39 章基因法）。

### 93-11 综合案例：商品详情与评价库端到端

**知识点**
- **全章收口**：一条商品详情链路把建模（93-05）、索引（93-06）、游标翻页（93-02）、缓存一致性（93-09 + 81 章）串成闭环，决策全部可量化。
- **存储分工**：MySQL 存交易与库存（强事务）、MongoDB 存商品详情与评价（半结构化 + 整对象读）、Redis 存热点详情（缓存）、ES 存可搜索副本（93-09 变更流驱动）——四个库各做自己最擅长的事。
- **读路径**：详情页 = 商品文档一次投影读出（含评价摘要）；评价列表 = product_id 等值 + _id 游标，每页 10 条，不 skip。
- **写路径**：改价在 MySQL 事务提交 → MongoDB 变更流收到 update → 删 Redis 缓存（下次读回源重建）；**先落库后删缓存**的顺序是一致性关键（81-05/81-06）。
- **验证口径**：每一步都拿数字说话——检视比接近 1:1、翻页延迟不随页数增长、缓存不一致窗口 = 变更流延迟（通常亚秒）。

**示例代码**
```java
import java.util.ArrayList;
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
}
```

**课后练习**
1. 把案例改成可运行的三层结构：GoodsRepository（Mongo 语义）+ ReviewService（游标翻页）+ CacheLayer（get/delete），改价方法里严格按「MySQL 提交 → 变更流 → 删缓存」顺序调用，打印完整时序。
2. 为评价翻页加上一页/总数边界：末页不足 10 条时正确结束，空集合与游标越界都不抛异常；写 5 条断言（对照 33 章测试用例）。
3. 思考题：如果变更流在 t1 积压了 30 秒，这期间用户可能读到什么？给出「读旧值可接受的业务」与「不可接受必须回源 MySQL」的业务各一个，并说明缓存 TTL 为什么仍是最后一道防线。

## 本章综合练习

### 综合题：商品详情与评价的文档库落地

**场景**

中型电商的商品库遇到瓶颈：商品字段因品类差异极大（服饰有尺码表、数码有参数表），MySQL 宽表 300 列还在长，改一次字段要排 DDL 工单；商品详情页 QPS 1 万，评价已积累 5000 万条，评价深翻页 越翻越慢。要求给出 MongoDB 落地方案：建模、索引、读写路径、与 MySQL/Redis 的分工、变更同步 与分片键论证，并用验证数据支撑每个决策。

**呼应**

文档库补齐课程最后一块存储版图：交易归 MySQL、热点归 Redis、检索归 ES、半结构化整对象归 MongoDB。

**任务**
1. 建模：用「嵌入 vs 引用」三问（一起读吗、会无限增长吗、要按子维度查吗）决定商品/SKU/评价/参数表各放哪，画出文档结构并说明 16MB 上限与增长约束怎么影响决策。
2. 索引：为详情页查询（类目等值 + 销量排序 + 价格区间过滤）写出符合 ESR 原则的复合索引，并用 explain 的 examined/returned 比值验证索引是否有效。
3. 读写路径：详情页要一次投影读出（不二次回表）；评价列表改用 _id 游标翻页替代 skip；写出「类目均价 Top3」聚合管道并说明 $match 放最前面的原因。
4. 分工与一致性：明确 MySQL 管交易库存、MongoDB 管详情评价、Redis 管热点的边界；给出改价后「MySQL 事务提交 → 变更流通知 → 删缓存」的时序，并与 ch81 延迟双删对比优劣。
5. 容量：为 5000 万条评价选分片键，用高基数、低突变、查询常带三条件论证；预测按商品查评价与不带分片键查询各自的执行形态（点射 vs 广播）。

**验收清单**
- [ ] [ ] 每个集合的建模决策都有三问依据，每一处引用都配了对应索引说明。
- [ ] [ ] 详情页读取只需一次文档查询，explain 的 examined/returned 接近 1:1。
- [ ] [ ] 评价深翻页不再用 skip，游标翻页可复现且每页条数稳定。
- [ ] [ ] 多文档事务只出现在确需跨文档一致的场景，其余全部用单文档原子性覆盖。
- [ ] [ ] 分片键论证覆盖高基数、低突变、查询常带三点，并量化了广播查询的代价。
- [ ] [ ] 改价链路时序图完整：MySQL 先落库、变更流后删缓存，缓存 miss 回源读到新价格。

## 本章关联
- 承接自：第20章 MySQL、第21章 JDBC、第25章 Redis、第38章 ES、第39章 分库分表、第77章 数据库内核
- 铺垫：无（本章为收官章）
- 呼应：文档库补齐课程最后一块存储版图：交易归 MySQL、热点归 Redis、检索归 ES、半结构化整对象归 MongoDB。
