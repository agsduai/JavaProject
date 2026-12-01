# -*- coding: utf-8 -*-
LESSONS = [
    dict(
        cls="WhyDocumentDb",
        title="为什么需要文档数据库",
        points=[
            "**关系模型的痛点**：商品详情这类「字段多且因品类而异」的数据，在 MySQL 里要么宽表几百列、要么 EAV 拆行，**改一次字段要排队 DDL**（93-11 案例的现实起点）。",
            "**文档模型**：一条数据 = 一个 JSON/BSON 文档，字段随意、嵌套自然、**整对象一次读出**；但「无模式（schema-flexible）≠ 无设计」——建模纪律前移到「文档怎么组织」（93-05）。",
            "**MongoDB 的定位**：介于 MySQL（强关系、强事务）与 Redis（纯内存 KV）之间——**有索引、有聚合、有持久化的文档库**；选位口诀：交易用 MySQL、热点用 Redis、检索用 ES、**半结构化整对象读写用 MongoDB**。",
            "**BSON 与 _id**：BSON 是二进制 JSON，多出日期/32 位整数/二进制等类型；主键 `_id` 缺省是 ObjectId，**内嵌时间戳所以天然粗略有序**（93-11 评价游标翻页要用它）。",
            "**适用信号**：字段因品类而异、读多写少、整对象读写、Schema 频繁演进；**不适用**：多表强事务、复杂多表 JOIN、强一致的报表口径（这些留给 20/63/77 章）。",
            "与已学章节的呼应：ch20 学过「建表与数据类型」，本章先问「为什么有些数据不适合建表」；ch39 讲海量数据分库分表，93-10 会给出另一条路；ch87 评价体系里的存储选型也在这里落地。",
            "易错点：把「无模式」滥用成「想到什么存什么」；用拆表思维把一个文档拆成八个小集合再手动 JOIN；什么都塞一个文档顶到 16MB 上限。",
        ],
        code=r'''import java.time.Instant;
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
}''',
        exercises=[
            "为你业务里一张「列多且经常 NULL」的表，按本章口诀判断是否适合迁到文档库，列出迁移后文档结构与保留在 MySQL 的部分。",
            "实现一个简化 ObjectId 生成器：时间戳（秒）+ 机器号 + 自增序列，要求同秒内生成的 _id 有序且不重复，并说明它为什么适合做游标翻页（93-11）。",
            "思考题：订单主表与订单明细为什么不适合合并成一个巨型文档？从 16MB 上限与「明细无限增长」两个角度分析。",
        ],
    ),
    dict(
        cls="DocumentCrud",
        title="文档CRUD：insert/find/update/delete",
        points=[
            "**insertOne / insertMany**：不指定 `_id` 自动生成；`_id` 唯一，重复插入报 DuplicateKeyError——主键约束与 MySQL 一样存在。",
            "**find 三件套**：`sort`（排序）、`limit`（限量）、`skip`（跳过）对应 SQL 的 ORDER BY / LIMIT / OFFSET；**skip 深翻页是性能坑**（越翻越慢，39 章深分页同款问题，游标方案见 93-11）。",
            "**投影（projection）**：`find(filter, {\"title\": 1, \"price\": 1})` 只取需要的字段，省网络与内存；`_id` 默认总是返回，不要时要显式置 0。",
            "**updateOne / updateMany**：`$set` 部分更新——**可以顺手新增字段而不改任何表结构**，这是文档模型的独有便利；`$inc` 原子自增（库存/计数器常用）。",
            "**replaceOne vs updateOne**：replaceOne 是整文档替换（漏传字段=数据丢失），updateOne 配 $set 是部分更新——**业务代码里 99% 该用后者**。",
            "**deleteOne / deleteMany**：没有 undo，删除前先 find 预览命中数量；`countDocuments`（精确）与 `estimatedDocumentCount`（走元数据，近似）按场景选。",
            "易错点：忘了投影导致大文档全量传输；把 updateOne 写成 replaceOne 把文档改残；skip 翻到第 1000 页还想快；删除集合/库操作在审批流之外执行。",
        ],
        code=r'''import java.util.ArrayList;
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
}''',
        exercises=[
            "给 MiniCollection 增加 updateMany(filter, field, delta) 实现 $inc 语义：对 stock 做原子减库存，返回实际修改条数，并用并发两线程各扣 10 件验证不超卖（第 17 章 synchronized）。",
            "实现 sort + limit + skip 链式分页 find(filter, sortField, desc, limit, skip)，对 1 万条模拟数据做第 1 页与第 999 页的耗时对比，说明深分页问题。",
            "思考题：replaceOne 漏传字段会发生什么？设计一条团队规范（或封装一层 DAO）从机制上禁止误用。",
        ],
    ),
    dict(
        cls="QueryOperators",
        title="查询进阶：条件、逻辑与数组字段",
        points=[
            "**比较操作符**：`$gt/$gte/$lt/$lte/$ne/$in/$nin`，写法是 SQL WHERE 的「倒装」——`{\"price\": {\"$gt\": 100}}` 读作「price 大于 100」。",
            "**逻辑操作符**：同一文档多字段逗号并列 = 隐式 `$and`；`$or/$nor` 显式接条件数组；**同一字段要两个范围**（如 100~500）必须写进同一个操作符文档 `{\"price\":{\"$gte\":100,\"$lte\":500}}`。",
            "**数组字段的直觉匹配**：`{\"tags\": \"促销\"}` 直接命中「数组里含促销元素」的文档——不用写 any，MongoDB 对数组字段自动展开匹配（ch92 标签圈选同款思想）。",
            "`$all` 要求数组**同时包含**全部给定元素；`$size` 精确匹配长度（不能写范围）；对象数组要多条件用 **$elemMatch**（如 skills 含 {name:\"java\", level:$gte:5} 同一元素）。",
            "**点路径**：嵌套字段用 `\"address.city\"` 直达，不用先取出外层——与 ch20 的 JSON 函数、ch92 的标签字段访问一脉相承。",
            "`$exists` 查「有没有这个字段」、`$type` 查「字段什么类型」——无模式库的**数据体检必备**（同集合字段类型漂移是真实事故源）。",
            "易错点：正则查询只有前缀锚定（^abc）才能走索引（93-06）；$size 写成范围直接报错；$or 里对同一字段放两个 $gt 结果与直觉不符（应合并进一个操作符文档）。",
        ],
        code=r'''import java.util.ArrayList;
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
}''',
        exercises=[
            "为查询引擎补上 $ne/$nin/$not/$elemMatch 四个操作符，并用「price 不等于 199 且 category 不在服饰」等 6 组查询验证，说明 $not 的操作数为什么是操作符文档而不是值，$elemMatch 为什么不能用两个平铺条件代替。",
            "实现点路径取值 getIn(doc, \"address.city\")：支持任意深度嵌套，然后改造 matchField 支持 \"address.city\": \"杭州\" 查询，并测试字段缺失时返回 null 的行为。",
            "思考题：tags 数组 10 万条文档里查询「含促销」没有索引会怎样？对比 ch34 哈希表与 92-09 倒排索引，说明给数组字段建多键索引（multikey）解决的是什么问题。",
        ],
    ),
    dict(
        cls="AggregationPipeline",
        title="聚合管道 Aggregation",
        points=[
            "**聚合 = 流水线**：文档依次流过多个阶段，上一站的输出就是下一站的输入——`$match`（过滤）→ `$group`（分组）→ `$sort`（排序）→ `$project`（整形）→ `$limit/$skip`。",
            "**$group 的 `_id` 就是分组键**：可以是单字段，也可以是组合键文档；累加器 `$sum/$avg/$min/$max/$count` 负责统计——与 SQL 的 GROUP BY + 聚合函数一一对应（20-05 呼应）。",
            "**$project**：重命名、算计算字段、剔除字段，是「输出长什么样」的最后一站；`$unwind` 把数组**拆成多行**再分组——「展开再聚合」是文档库的招牌动作（一单多商品拆行统计）。",
            "**顺序即性能**：`$match` 放最前面先减量，聚合面越小越快——与 39 章深分页（延迟关联先减量再取行）、46 章 Parquet 统计裁剪是同一条原则。",
            "**多级 $group**：第一轮按天、第二轮按月，可以实现同比/环比这类两段计算，对应 SQL 的子查询嵌套。",
            "易错点：$group 之后只剩 `_id` 与累加字段，原字段全部丢失（要带走请放进累加器如 $first/$push）；$sort 放 $group 前后语义不同（前者排原始文档、后者排分组结果）；大聚合默认 100MB 内存上限，先 $match 减量或 allowDiskUse 落盘。",
        ],
        code=r'''import java.util.ArrayList;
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
}''',
        exercises=[
            "在订单数据上追加下单日期字段，写「两级 $group」管道：先按 类目+日期 统计日销售额，再按类目汇总月销售额，输出对照表。",
            "实现 $unwind 的 preserveNullAndEmptyIndexes 语义：tags 为空数组的订单拆行后是「消失」还是保留一条 tags=null？用数据验证并说明对统计口径的影响。",
            "思考题：一个聚合先 $sort 再 $limit 与先 $limit 再 $sort 结果有何不同？$group 后取「每组前 3 名」为什么不加 $topN 时容易写错？",
        ],
    ),
]
