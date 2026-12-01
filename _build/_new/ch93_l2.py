# -*- coding: utf-8 -*-
LESSONS = [
    dict(
        cls="DocumentModeling",
        title="文档建模：嵌入 vs 引用",
        points=[
            "**一对多的三种建法**：**嵌入**（子文档数组放进父文档）、**引用**（父文档只存子的 `_id`，查询时二次取）、**混合**（父嵌常用摘要、全量明细引用）——没有对错，只有读写模式匹配与否。",
            "**决策三问**：①父子**总是一起读**吗？②子会**无限增长**吗（单文档 16MB 上限）？③需要**按子维度独立查询/排序**吗？三问全「是/否」倾向就明显了。",
            "**嵌入的收益与代价**：一次读出零 JOIN（读放大最小）；代价是更新要同步整文档、存储放大、增长受限——「评论塞商品文档」会在 16MB 处爆炸，**必须拆出去引用**。",
            "**快照型数据要嵌入且不回填**：订单里的商品价格、收货地址是**下单那一刻的定格**，嵌进订单文档永不更新——既保审计正确又免去关联查询（与 51 章支付凭证、84 章履约快照同理）。",
            "**引用没有外键**：引用指向的文档可能已删除，一致性靠应用层校验或多文档事务（93-07）兜底——这是文档库「自由」的对价（20 章外键约束在此缺席）。",
            "**多对多**：用中间集合存两端 `_id`（同 20 章关联表思想），不要在两端互嵌数组无限膨胀。",
            "易错点：嵌套超过 3 层（难索引、难读、难更新）；把「someday 可能用到」的字段全塞进文档；用了引用却忘了给引用字段建索引（93-06）；反过来把高频更新字段嵌进大文档（每次改一个数字重写整文档）。",
        ],
        code=r'''import java.util.List;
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
}''',
        exercises=[
            "为「课程 + 章节 + 学习进度」做建模：课程详情页要展示章节标题列表，学习进度按用户×章节高频更新。用决策三问给出文档结构，并说明进度为什么不嵌进课程文档。",
            "实现「快照定价」：下单时把商品价格、名称嵌进订单文档，随后商品改价、改名，验证订单里的快照不变，并解释审计场景为什么必须这样。",
            "思考题：引用商品 _id 的评价集合，如果没有对 product_id 建索引，「查某商品的全部评价」会是什么执行形态？结合 93-06 的 explain 指标量化。",
        ],
    ),
    dict(
        cls="IndexAndExplain",
        title="索引与执行计划",
        points=[
            "**默认只有 _id 索引**：任何其他查询没索引就是 **COLLSCAN（全集合扫描）**——与 20 章全表扫、77 章 B+ 树同一件事的文档库版本。",
            "**复合索引与 ESR 原则**：**E**quality 等值字段在前 → **S**ort 排序字段居中 → **R**ange 范围字段殿后；顺序错了，排序就要在内存里现做（sort 阶段超 100MB 直接报错）。",
            "**explain 三档**：`queryPlanner` 只看选了什么计划；`executionStats` 真实执行，看 **totalDocsExamined / nReturned 的检视比**——比值越接近 1 越健康，1 万比 10 就是没走对索引（77 章执行计划同款方法论）。",
            "**覆盖查询（covered query）**：查询条件 + 投影字段全部在索引里时**不回表取文档**——与 77 章覆盖索引完全同构，是详情页 QPS 的最后一档加速。",
            "**部分索引 / TTL 索引**：只给满足条件的文档建索引（如 only 未完成订单）省空间省写放大；**TTL 索引**按时间自动删文档——会话、验证码、临时任务场景对照 25 章 Redis 过期。",
            "**索引的写税**：每个索引都让写入多维护一棵树——写入密集集合要克制；低选择性字段（性别、状态）单独建索引几乎无效（区分度思想同 77 章）。",
            "易错点：正则只有前缀锚定 `^abc` 走索引，中间匹配 `abc.*` 不走；$in 大列表让索引退化；为每个查询各建一个索引而不是合并成复合索引；建了索引从不看 explain 就上线。",
        ],
        code=r'''import java.util.LinkedHashMap;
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
}''',
        exercises=[
            "给「订单集合：{userId 等值, createdAt 排序, amount 范围}」写出 ESR 索引；再把范围字段挪到最前，画两次执行的 examined/returned 对比，解释为什么 E 在前 S 在中 R 在后。",
            "为 MiniCollection（93-02）实现一个真索引：category -> 文档位置的倒排 Map，用 1 万条数据对比有索引与无索引的查询扫描次数，输出你自己的 executionStats。",
            "思考题：TTL 索引与 Redis 的 EXPIRE 有什么本质差别（谁负责删除、删除精度、能否当主键）？哪些场景两者都能用，你选哪个，为什么？",
        ],
    ),
    dict(
        cls="TransactionAndWriteConcern",
        title="事务与写关注",
        points=[
            "**单文档原子性是文档库的第一设计原则**：一次 updateOne 对一个文档天然原子——**把「必须一起变」的字段组织进同一文档**（余额+冻结额、计数器+版本号），是最便宜的「事务」。",
            "**多文档事务（4.0+）**：startSession → startTransaction → commit/abort，跨集合/跨文档 ACID；但锁与快照开销大——**能用单文档建模就不要开事务**（与 45 章共识代价、51 章资金事务同理）。",
            "**writeConcern 写关注**：`w:1` 主节点确认即返回（快，故障时可能丢已确认写）；`w:majority` 多数派确认（慢，但已确认写不会被选举回滚）——**就是 45 章 Quorum 读写在写路径的应用**。",
            "**readConcern 读关注**：`local` 可能读到未多数派确认的数据；`majority` 只读已确认数据；`snapshot` 事务内一致性快照——与 77 章 MVCC 的读视图同一思想。",
            "**retryable writes**：网络抖动时驱动自动重试一次写操作，靠 `_id` 保证幂等——业务仍要自己兜底（27 章幂等清单照样适用）。",
            "**因果一致性**：读己之写场景（改完头像马上看）可让读跟随上次写的时间戳路由——比强制读主更省，比放任延迟更稳。",
            "易错点：事务里做 RPC/慢计算（长时间占住快照）；无脑全开 w:majority（写延迟近乎翻倍）；以为「文档库不用管事务」把转账拆成两次 updateOne；用事务替代建模（该嵌入的不嵌入）。",
        ],
        code=r'''import java.util.LinkedHashMap;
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
}''',
        exercises=[
            "把「账户 + 流水」设计成文档模型：余额变更用单文档原子更新，流水独立集合追加写入；模拟「扣款成功、写流水失败」的故障，给出用事务或补偿修复的两版方案并比较。",
            "实现一个带重试的 updateOne 封装：网络异常（模拟抛 IllegalStateException）时最多重试 2 次，用 _id + 版本号字段保证重试不重复生效（对应 retryable writes 原理）。",
            "思考题：为什么「秒杀库存」即使文档库也常把库存文档 + 扣减日志分开存再对账，而不是全部塞一个文档？从单文档大小、更新频率、审计三个角度分析。",
        ],
    ),
    dict(
        cls="SpringDataMongo",
        title="Spring Data MongoDB 分层用法",
        points=[
            "**两把刀**：`MongoRepository`——接口声明即实现，方法名派生查询（findByCategoryAndPriceLessThan 自动翻译成条件）；`MongoTemplate`——手写 Criteria/Query，复杂条件、聚合、批量用它。**约定覆盖 80% 简单场景，Template 收拾 20% 硬骨头**。",
            "**分层纪律**：Controller 只碰 DTO，Service 依赖 Repository/Template，**禁止在 Controller 直接摸库**；查询逻辑优先长在 Repository 派生方法或 @Query 注解里，长不出来再下沉到 Template。",
            "**实体映射三件套**：`@Document(\"collection\")` 指定集合名、`@Id` 标主键、`@Field(\"biz_name\")` 改字段名；BigDecimal/LocalDate 等类型要显式注册 Converter，否则**悄悄存成别的类型**（老坑）。",
            "**分页**：Repository 的 Pageable 是 skip+limit 的封装——翻到深处照样慢；**深翻页一律换 _id 游标**（39 章方案，93-11 落地）。",
            "**派生查询的可读性边界**：findByCategoryAndSalesAuthorityCodeAndStatusOrderBySalesDesc 这种方法名本身就是坏味道——**可读性优先于约定**，写 @Query 或 Template 更诚实。",
            "**N+1 与注入**：循环里逐个 findById 是文档版 N+1，用 `$in` 一次批量取回；把用户输入拼进查询字符串是注入同款（21 章 SQL 注入的 NoSQL 版），必须参数化 Criteria。",
            "易错点：实体字段名与文档字段对不上**不报错、静默映射成 null**（比异常更可怕）；Repository 与 Template 混用导致同一集合两套命名；把聚合逻辑散落在多个 Service 里无人维护。",
        ],
        code=r'''import java.util.ArrayList;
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
}''',
        exercises=[
            "给 GoodsRepository 增加 findByCategoryAndSalesGreaterThanOrderBySalesDesc 派生方法：先把方法名解析成 Criteria + 排序再执行；然后把同一个查询改写成 @Query 风格，对比两种写法的可读性。",
            "模拟「静默映射坑」：实体字段 priceCents 与文档字段 price 对不上，打印映射结果为 null 的现象；再用 @Field 修复并总结上线路径（启动时字段比对检查）。",
            "思考题：Controller 里直接注入 Template 写查询为什么是坏味道？从测试替身（33 章 Mock）、查询复用、权限校验三处各给一个理由。",
        ],
    ),
]
