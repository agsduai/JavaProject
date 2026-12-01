# -*- coding: utf-8 -*-
LESSONS = [
    dict(
        cls="VectorizedAggregation",
        title="向量化执行与聚合",
        points=[
            "**两种执行方式**：逐行（一行一次接口调用 + 装箱拆箱 + 不可预测的分支）vs 向量化（一次一个 int[] 连续块、循环紧贴流水线）——传统 OLTP 引擎逐行，ClickHouse 全程向量化，94-02 的「块」在这里兑现。",
            "**向量化为什么快**：类型齐整 → 无分支预测惩罚；连续内存 → 硬件预取生效；批量算子 → 函数调用开销摊薄几千倍（34 章动态数组摊还同思想）。",
            "**哈希聚合三步**：分组键批量算哈希进表、值列批量累加、聚合表按分组基数收缩——**分组基数是聚合内存的第一变量**：基数 10 的表几百字节，基数 100 万的表几百 MB。",
            "**COUNT/DISTINCT 代价分级**：`count()` 走元数据近零成本；`count(column)` 要解压列；`uniqExact` 精确去重要哈希全集，`uniq` 近似（HyperLogLog，91-05 用 1KB 估 2 万 UV）——**报表口径必须写清用了哪个**，混用就是口径漂移。",
            "**度量要防死代码**：基准循环的结果必须「消费」掉（打印或写入 volatile），否则 JIT 判定无害直接消除——80-02 的教训在写基准时天天遇到。",
            "易错点：拿逐行接口的耗时冒充「列存快」（没做向量化就下结论）；GROUP BY 键挑了高基数列（聚合表爆炸）；uniq/uniqExact 混用导致同一报表两个 UV 口径。",
        ],
        code=r'''import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public class VectorizedAggregation {
    static long SINK; // 基准结果消费口：防 JIT 死代码消除（80-02）

    /** 逐行执行：Iterator<Integer> 每行一次调用 + 一次装箱 */
    static long sumByRow(List<Integer> rows) {
        long sum = 0;
        Iterator<Integer> it = rows.iterator();
        while (it.hasNext()) {
            sum += it.next(); // 拆箱
        }
        return sum;
    }

    /** 向量化执行：int[] 块内紧密循环 */
    static long sumByColumn(int[] col) {
        long sum = 0;
        for (int v : col) {
            sum += v;
        }
        return sum;
    }

    static long medianNs(long[] xs) {
        Arrays.sort(xs);
        return xs[xs.length / 2];
    }

    /** 哈希聚合：分组键 -> [sum, count] */
    static Map<Integer, long[]> hashAggregate(int[] keys, int[] vals) {
        Map<Integer, long[]> agg = new HashMap<>();
        for (int i = 0; i < keys.length; i++) {
            long[] st = agg.get(keys[i]);
            if (st == null) {
                agg.put(keys[i], st = new long[2]);
            }
            st[0] += vals[i];
            st[1]++;
        }
        return agg;
    }

    public static void main(String[] args) {
        int rows = 1_000_000;
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        int[] vals = new int[rows];
        List<Integer> boxed = new ArrayList<>(rows);
        for (int i = 0; i < rows; i++) {
            int v = rnd.nextInt(1000);
            vals[i] = v;
            boxed.add(v);
        }

        System.out.println("【逐行 vs 向量化：100 万行求和】");
        for (int i = 0; i < 3; i++) {
            SINK += sumByRow(boxed);
            SINK += sumByColumn(vals);
        }
        long[] rowNs = new long[5];
        long[] colNs = new long[5];
        long s1 = 0, s2 = 0;
        for (int i = 0; i < 5; i++) {
            long st = System.nanoTime();
            s1 = sumByRow(boxed);
            rowNs[i] = System.nanoTime() - st;
            st = System.nanoTime();
            s2 = sumByColumn(vals);
            colNs[i] = System.nanoTime() - st;
        }
        long r = medianNs(rowNs), c = medianNs(colNs);
        System.out.printf("  逐行(装箱+接口) 中位 %,.0f us | 向量化(int[] 块) 中位 %,.0f us | %.1f 倍%n",
                r / 1_000.0, c / 1_000.0, (double) r / c);
        System.out.println("  结果校验 s1=" + s1 + " s2=" + s2 + " 一致=" + (s1 == s2)
                + "（SINK=" + SINK + "，结果已消费防消除）");

        System.out.println("【哈希聚合：分组基数的内存账】");
        for (int distinct : new int[]{10, 1_000, 100_000}) {
            int[] keys = new int[rows];
            for (int i = 0; i < rows; i++) {
                keys[i] = rnd.nextInt(distinct);
            }
            long st = System.nanoTime();
            Map<Integer, long[]> agg = hashAggregate(keys, vals);
            long ns = System.nanoTime() - st;
            System.out.printf("  基数 %7d -> 分组 %7d 个，聚合耗时 %4d ms，聚合表估算 %5.1f MB%n",
                    distinct, agg.size(), ns / 1_000_000, agg.size() * 96.0 / 1024 / 1024);
        }

        System.out.println("【uniqExact vs uniq：口径与误差】");
        int[] users = new int[rows];
        for (int i = 0; i < rows; i++) {
            users[i] = rnd.nextInt(100_000); // 真实去重基数 10 万
        }
        Set<Integer> exact = new HashSet<>();
        for (int u : users) {
            exact.add(u);
        }
        int m = 256; // HLL 桶数
        byte[] regs = new byte[m];
        for (int u : users) {
            // Murmur3 finalizer 雪崩（91-05 的教训：朴素乘法哈希低位有结构，桶号必须高位均匀）
            long h = u;
            h ^= h >>> 33;
            h *= 0xFF51AFD7ED558CCDL;
            h ^= h >>> 33;
            h *= 0xC4CEB9FE1A85EC53L;
            h ^= h >>> 33;
            int bucket = (int) (h >>> 56);           // 桶号取最高 8 位
            int payload = (int) ((h >>> 8) & 0xFFFFFF); // 游程取次 24 位
            int rank = 1;
            while ((payload & 1) == 0 && rank < 24) {
                payload >>>= 1;
                rank++;
            }
            if (rank > regs[bucket]) {
                regs[bucket] = (byte) rank;
            }
        }
        double alpha = 0.7213 / (1 + 1.079 / m);
        double z = 0;
        for (int b = 0; b < m; b++) {
            z += Math.pow(2, -regs[b]);
        }
        long est = Math.round(alpha * m * (double) m / z);
        double theoryErr = 1.04 / Math.sqrt(m);
        System.out.println("  uniqExact=" + exact.size() + "，uniq(HLL256)=" + est
                + "，误差=" + String.format("%.2f%%（理论标准差 %.2f%%）",
                Math.abs(est - exact.size()) * 100.0 / exact.size(), theoryErr * 100));
        System.out.println("  口径规则：大屏用 uniq（快且稳），结算对账用 uniqExact（慢但准），脚注写明。");
    }
}''',
        exercises=[
            "实现两阶段聚合：先按块（8192 行）局部聚合出小表，再把各块小表合并成全局表；对比单阶段聚合在基数 10 万时的哈希表峰值条数与耗时。",
            "把 HLL 桶数改成 64/1024 各跑一遍，实测误差与 1.04/√m 理论线对照，并给出「大屏/结算/审计」三档分别该用多少桶的建议。",
            "思考题：为什么向量化对「表达式计算」收益最大、对「哈希表查找」收益有限？从分支预测与随机内存访问两个角度分析。",
        ],
    ),
    dict(
        cls="MaterializedView",
        title="物化视图与预聚合",
        points=[
            "**查时算 vs 写时算**：明细表每次聚合都全量扫描（快也是亿行）；物化视图在**插入时**顺手把聚合态写进目标表——查询打小表，快一到三个数量级；91-09 的预聚合表在这里升级成引擎内建机制。",
            "**AggregatingMergeTree 的状态语义**：目标表存的是「部分态」（sumState/countState/uniqState），查询用 sumMerge/countMerge/uniqMerge 合并出终值——**部分态可加性**是正确性的根：任意分片方式的态合并结果都等于全量直算。",
            "**可加 vs 非可加**：GMV/订单数可加（分天加总=全量）；**UV 不可加**——同一用户两天都出现，分天 distinct 相加会重复计数，必须用 uniqState 存布景态、uniqMerge 合并——这是预聚合最常见的口径事故。",
            "**明细表永远保留**：物化视图是加速层不是真相层；维度/口径定错要重建回填（63 章总线矩阵、91 章预聚合对平同纪律）——回填 = 存量明细重算写入 + 与明细对平。",
            "**写入放大**：一张表挂 N 个物化视图，一次 INSERT 变 N+1 份写入——物化视图要按「查询频率 × 明细扫描代价」排序，只给真高频指标建（94-10 导入统筹这笔账）。",
            "易错点：建了视图忘回填历史（新表只有增量，报表突然变少）；把 UV/中位数当可加指标直加；物化视图上再挂物化视图（链式放大写入，故障排查地狱）。",
        ],
        code=r'''import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public class MaterializedView {
    /** 明细行：day, userId, amount（已支付订单事件） */
    static int[] dDay, dUser, dAmount;
    static int rows;

    /** 日级聚合态：gmv/count 可加，uv 是 HLL 态（不可加指标的存法） */
    static class DayState {
        long gmv;
        long orders;
        final byte[] hll = new byte[256];
    }

    static Map<Integer, DayState> daily = new HashMap<>();

    static final int HLL_M = 256;

    static void hllAdd(byte[] regs, int v) {
        // Murmur3 finalizer 雪崩（91-05 同款修复）
        long h = v;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        int bucket = (int) (h >>> 56);
        int payload = (int) ((h >>> 8) & 0xFFFFFF);
        int rank = 1;
        while ((payload & 1) == 0 && rank < 24) {
            payload >>>= 1;
            rank++;
        }
        if (rank > regs[bucket]) {
            regs[bucket] = (byte) rank;
        }
    }

    static long hllEstimate(byte[] regs) {
        double z = 0;
        for (byte reg : regs) {
            z += Math.pow(2, -reg);
        }
        double alpha = 0.7213 / (1 + 1.079 / HLL_M);
        return Math.round(alpha * HLL_M * (double) HLL_M / z);
    }

    /** 模拟 INSERT 明细：物化视图同步聚合（写时算） */
    static void insert(int day, int user, int amount) {
        dDay[rows] = day;
        dUser[rows] = user;
        dAmount[rows] = amount;
        rows++;
        DayState st = daily.computeIfAbsent(day, k -> new DayState());
        st.gmv += amount;
        st.orders++;
        hllAdd(st.hll, user);
    }

    /** 查时算：明细全扫按天聚合 */
    static Map<Integer, DayState> aggregateFromDetail() {
        Map<Integer, DayState> agg = new HashMap<>();
        for (int i = 0; i < rows; i++) {
            DayState st = agg.computeIfAbsent(dDay[i], k -> new DayState());
            st.gmv += dAmount[i];
            st.orders++;
            hllAdd(st.hll, dUser[i]);
        }
        return agg;
    }

    public static void main(String[] args) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        int total = 100_000, users = 2000, days = 7;
        dDay = new int[total];
        dUser = new int[total];
        dAmount = new int[total];
        for (int i = 0; i < total; i++) {
            insert(rnd.nextInt(days), rnd.nextInt(users), 10 + rnd.nextInt(3000));
        }

        System.out.println("【两档查询：同一份「按天 GMV」】");
        long st = System.nanoTime();
        Map<Integer, DayState> fromDetail = aggregateFromDetail();
        long detailNs = System.nanoTime() - st;
        st = System.nanoTime();
        Map<Integer, DayState> fromMv = new HashMap<>();
        for (Map.Entry<Integer, DayState> e : daily.entrySet()) {
            DayState c = new DayState();
            c.gmv = e.getValue().gmv;
            c.orders = e.getValue().orders;
            fromMv.put(e.getKey(), c);
        }
        long mvNs = System.nanoTime() - st;
        System.out.println("  查时算（扫明细 " + rows + " 行）= " + detailNs / 1000 + " us");
        System.out.println("  写时算（读物化视图 " + daily.size() + " 个聚合态）= " + mvNs / 1000
                + " us，行数比 " + String.format("%.0f 倍", (double) rows / daily.size()));

        System.out.println("【对平校验：部分态合并 == 明细直算】");
        long mvSum = 0, dtSum = 0;
        long mvOrders = 0, dtOrders = 0;
        for (DayState s : daily.values()) {
            mvSum += s.gmv;
            mvOrders += s.orders;
        }
        for (DayState s : fromDetail.values()) {
            dtSum += s.gmv;
            dtOrders += s.orders;
        }
        System.out.println("  GMV 对平：" + mvSum + " == " + dtSum + " -> " + (mvSum == dtSum));
        System.out.println("  订单数对平：" + mvOrders + " == " + dtOrders + " -> " + (mvOrders == dtOrders));

        System.out.println("【非可加指标：UV 直加是错的】");
        long naiveUv = 0;
        for (DayState s : daily.values()) {
            naiveUv += hllEstimate(s.hll); // 分天 UV 直加（错误口径）
        }
        byte[] merged = new byte[HLL_M];
        for (DayState s : daily.values()) {
            for (int b = 0; b < HLL_M; b++) {
                merged[b] = (byte) Math.max(merged[b], s.hll[b]); // uniqMerge：态合并
            }
        }
        long mergedUv = hllEstimate(merged);
        Set<Integer> exact = new HashSet<>();
        for (int i = 0; i < rows; i++) {
            exact.add(dUser[i]);
        }
        System.out.println("  分天直加（错误口径）=" + naiveUv);
        System.out.println("  uniqMerge 态合并=" + mergedUv + "，uniqExact 全量=" + exact.size()
                + "，合并误差=" + String.format("%.2f%%",
                Math.abs(mergedUv - exact.size()) * 100.0 / exact.size()));
        System.out.println("  教训：GMV 可加、UV 不可加——同一张报表混两种口径必然打架。");
    }
}''',
        exercises=[
            "实现小时级物化视图与「历史回填」函数：把存量明细按小时重算写入并校验「小时态合并 == 日态合并 == 明细直算」三层对平。",
            "把 orders 指标改成「分渠道订单数」（channel 维度），回放一次「物化视图维度定错 → 重建 → 回填 → 对平」的完整流程，记录每一步的扫描量。",
            "思考题：给一张明细表建 5 个物化视图，导入吞吐会怎么变？按「查询频率 × 明细扫描代价」给一张「值得预聚合」的打分表，并决定哪两个不该建。",
        ],
    ),
    dict(
        cls="DimensionJoin",
        title="JOIN 与维度建模落地",
        points=[
            "**OLAP JOIN 与 OLTP 形状相反**：OLTP 是点查驱动的索引嵌套循环（77 章 CBO 选路）；OLAP 是「大事实表 × 小维表」——ClickHouse 默认 **hash join：右表整表进内存建哈希表，左表流式探测**，右表大小决定内存。",
            "**宽表优先，JOIN 兜底**：63 章星型模型落地到列存的现实做法——事实表直接冗余常用维度列（city/category 快照），高频查询零 JOIN；只有长尾属性（商品详情、用户档案）才 JOIN 维表——**能不 JOIN 就不 JOIN** 是社区第一建议。",
            "**大维表用字典表**：用户维 1 亿行进不了哈希表——把 JOIN 改写成 `dictGet('user_dict', 'name', user_id)` 逐行点查（本质是 92 章宽表带缓存的点查）；**选择率低（挑出几百行）时字典胜，选择率高（整表关联）时 hash join 胜**——按选择率选路。",
            "**先 WHERE 后 JOIN**：谓词下推把事实表先用 94-04 的裁剪筛小，再探测维表——JOIN 前扫描量差一个数量级，执行顺序就是性能。",
            "**数据倾斜**：热点 item 占一半行数，哈希表单键退化为链——按倾斜键拆查询再 UNION（62 章 Kafka 分区倾斜、59-08 数据倾斜加盐两阶段聚合同一处方）。",
            "易错点：把亿行维表当右表（构建阶段内存爆炸）；JOIN 完再 WHERE（扫描全做白工）；跨分片分布式 JOIN 把维表广播到每个分片（网络放大 N 倍，94-08 的广播账）。",
        ],
        code=r'''import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public class DimensionJoin {
    /** 商品维：1000 行小维表 */
    static int[] dimPrice;
    static String[] dimCategory;
    /** 事实：20 万条订单事件 */
    static int[] fItem, fAmount;
    static int factRows;
    static long SINK; // 基准结果消费口，防死代码消除（80-02）

    public static void main(String[] args) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        int dimRows = 1000;
        dimPrice = new int[dimRows];
        dimCategory = new String[dimRows];
        for (int i = 0; i < dimRows; i++) {
            dimPrice[i] = 10 + rnd.nextInt(3000);
            dimCategory[i] = "cat_" + (i % 20);
        }
        factRows = 200_000;
        fItem = new int[factRows];
        fAmount = new int[factRows];
        for (int i = 0; i < factRows; i++) {
            // 热点倾斜：item 42 占一半（与 94-07 知识点「占一半」一致，练习 2 再升到 90%）
            fItem[i] = rnd.nextInt(2) == 0 ? 42 : rnd.nextInt(dimRows);
            fAmount[i] = 1 + rnd.nextInt(5);
        }

        System.out.println("【负载 A：全量 JOIN（事实 20 万 x 维表 1000）】");
        long st = System.nanoTime();
        Map<Integer, Integer> build = new HashMap<>(); // 右表进内存
        for (int i = 0; i < dimRows; i++) {
            build.put(i, dimPrice[i]);
        }
        long buildCost = System.nanoTime() - st;
        st = System.nanoTime();
        long gmv = 0;
        int probes = 0;
        for (int i = 0; i < factRows; i++) {
            Integer price = build.get(fItem[i]); // 流式探测
            probes++;
            gmv += (long) price * fAmount[i];
        }
        long probeNs = System.nanoTime() - st;
        System.out.println("  hash join：右表构建 " + dimRows + " 条(" + buildCost / 1000
                + " us) + 探测 " + probes + " 次(" + probeNs / 1000 + " us)，GMV=" + gmv);
        System.out.println("  宽表对照：如果 item 价与类目已冗余进事实列，这 20 万次探测 = 0 次");

        System.out.println("【负载 B：2 个长尾商品关联类目（避开热点 item 42）】");
        Set<Integer> picked = Set.of(7, 900);
        // 写法 1：先 JOIN 后过滤 —— 每行都要探测维表哈希表
        for (int i = 0; i < 3; i++) { // 预热，防 JIT 偏差
            for (int j = 0; j < factRows; j++) {
                SINK += build.get(fItem[j]);
            }
        }
        st = System.nanoTime();
        int probesNaive = 0, hitNaive = 0;
        for (int i = 0; i < factRows; i++) {
            Integer price = build.get(fItem[i]); // 先 JOIN：20 万次哈希探测全做
            probesNaive++;
            if (picked.contains(fItem[i])) {
                hitNaive++;
                SINK += price;
            }
        }
        long naiveNs = System.nanoTime() - st;
        // 写法 2：谓词下推 —— 先按事实列筛出候选行，只对命中行探测
        boolean[] wanted = new boolean[dimRows];
        for (int p : picked) {
            wanted[p] = true;
        }
        st = System.nanoTime();
        int probePush = 0;
        for (int i = 0; i < factRows; i++) {
            if (wanted[fItem[i]]) { // 单列谓词，数组下标直查
                probePush++; // 只有命中行才需要维表属性
            }
        }
        long pushNs = System.nanoTime() - st;
        System.out.printf("  JOIN 后过滤：探测 %d 次，命中行 %d（选择率 %.2f%%），耗时 %,d us%n",
                probesNaive, hitNaive, 100.0 * hitNaive / factRows, naiveNs / 1000);
        System.out.printf("  谓词下推：扫描 20 万(单列) + 探测仅 %d 次，耗时 %,d us%n", probePush, pushNs / 1000);
        System.out.println("  探测次数差 " + String.format("%.0f 倍", (double) probesNaive / probePush)
                + "——执行顺序（先 WHERE 后 JOIN）直接决定探测量");

        System.out.println("【字典点查 vs hash join：按选择率选路】");
        System.out.println("  选择率 " + String.format("%.2f%%", 100.0 * hitNaive / factRows)
                + "：dictGet 式只需 2 个维表条目 + " + probePush
                + " 次点查；hash join 要全量构建 " + dimRows + " 条哈希表");
        System.out.println("  选择率 100%：hash join 构建一次 + " + probes + " 次探测；"
                + "字典式要 " + factRows + " 次随机点查（缓存不友好）");
        System.out.println("  结论：小维表整表关联用 hash join；低选择率点查用字典；都不如宽表冗余。");

        System.out.println("【快照口径：63 章的下单价冗余】");
        System.out.println("  事实表存「下单时价格」快照列：GMV 口径稳定；JOIN 商品维现价 = "
                + "改价后历史订单 GMV 集体漂移（83 章价格链路同款教训）");
        System.out.println("  SINK=" + SINK + "（结果已消费，防死代码消除）");
    }
}''',
        exercises=[
            "实现「分桶 JOIN」：把事实表与维表各按 item_id % 16 分桶，逐桶构建+探测，对比整表 JOIN 的哈希表峰值条数与总耗时，说明什么时候值得分桶。",
            "构造倾斜分布（一个 item 占 90%），分别用「整表 JOIN」与「热点键拆出单独算 + 长尾 UNION」两种方案跑，对比耗时并解释为什么热点键要让哈希表「单开一路」。",
            "思考题：为什么 ClickHouse 社区坚持「能宽表就不 JOIN」？从分布式广播、内存峰值、失败重试三个角度各写一条理由，并给「必须 JOIN」的场景保留清单。",
        ],
    ),
    dict(
        cls="ShardAndReplica",
        title="分片、副本与分布式表",
        points=[
            "**两层结构**：每台节点是**本地表**（MergeTree 真存数据）；集群层建 **Distributed 表**做路由与归并（本身不存数据）——查分布式表 = 分发到各分片 + 各自本地执行 + 结果归并（39 章分库分表中间件同思想）。",
            "**分片键三条件**（93 章 MongoDB 同款论证）：高基数（能散开）、低突变（不重搬）、查询常带（能点射）——行为事件按 `cityHash64(user_id)` 分片，同一用户钉在同一分片，用户级分析零广播；按 day 分片写入均匀但用户查询必广播。",
            "**广播代价账**：不带分片键的查询 = 每个分片全扫 + 结果归并——N 分片 × 全表行数就是网络与 CPU 的乘数；**点射**只动 1/N 的盘与内存。两个形态的代价表要算给业务听。",
            "**副本是异步的**：复制经 ZooKeeper 协调、异步回放（45 章 Raft/ZAB 呼应）——副本可查但**可能落后**；分工：导入走主、分析查询打副本，报表脚注写「延迟 ≤ N 秒」。",
            "**容量先算再分**：1 亿行 × 压缩后每行 ~20B ≈ 2GB——分片不是为快而分，是单机盘、内存、单次扫描时间到顶才分（39 章「单表数据量的代价」判断链）；分片数要让单片也能独立扛住典型查询。",
            "易错点：直接对 Distributed 表 INSERT（数据随机散落、丢掉分片键裁剪）；分片数拍脑袋（每片也要能独立扛全扫）；把异步副本当强一致（读到旧数据还报 bug）。",
        ],
        code=r'''import java.util.concurrent.ThreadLocalRandom;

public class ShardAndReplica {
    static final int SHARDS = 3;
    static int[] evDay, evUser;
    static int rows;

    /** cityHash64 思路的稳定哈希（固定乘子，无随机种子） */
    static int shardByUser(int user) {
        long h = (user * 0x9E3779B97F4A7C15L) >>> 40;
        return (int) (h % SHARDS);
    }

    static int shardByDay(int day) {
        return day % SHARDS;
    }

    /** 查询形态记账：触碰分片数、扫描行数、结果归并段数 */
    static void run(String name, boolean[] shardHit, int scanned) {
        int touched = 0;
        for (boolean b : shardHit) {
            if (b) {
                touched++;
            }
        }
        System.out.printf("  %-24s 触碰分片 %d/%d，扫描 %6d 行，结果归并 %d 段%n",
                name, touched, SHARDS, scanned, touched);
    }

    public static void main(String[] args) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        int total = 150_000, users = 3000, days = 7;
        evDay = new int[total];
        evUser = new int[total];
        for (int i = 0; i < total; i++) {
            evDay[i] = rnd.nextInt(days);
            evUser[i] = rnd.nextInt(users);
        }

        System.out.println("【分片键对照：查询「user=1234 全史」】");
        int scanUserShard = 0;
        boolean[] hitA = new boolean[SHARDS];
        int targetShard = shardByUser(1234);
        for (int i = 0; i < total; i++) {
            if (shardByUser(evUser[i]) == targetShard) {
                scanUserShard++;
            }
        }
        hitA[targetShard] = true;
        run("user_id 分片(点射)", hitA, scanUserShard);
        run("day 分片(广播)", new boolean[]{true, true, true}, total);

        System.out.println("【分片键对照：查询「day=3 全站 GMV」】");
        int scanDayShard = 0;
        boolean[] hitB = new boolean[SHARDS];
        int dayShard = 3 % SHARDS;
        for (int i = 0; i < total; i++) {
            if (evDay[i] % SHARDS == dayShard) {
                scanDayShard++;
            }
        }
        hitB[dayShard] = true;
        run("day 分片(同片含 3 天)", hitB, scanDayShard);
        run("user_id 分片(广播)", new boolean[]{true, true, true}, total);
        System.out.println("  注：day%3 分片粒度粗——查 day=3 必连带同片的 day=0/6，分片键粒度也是设计的一部分");
        System.out.println("  结论：两种键没有全赢——用户画像要 user 键点射，天级大屏靠物化视图兜住广播（94-06）。");

        System.out.println("【异步副本：读到旧数据不是 bug】");
        int[] primary = new int[users]; // 分片 0 本地表的用户事件计数
        int[] replica = new int[users];
        int batch = 10_000;
        int probe = -1, probeCnt = 0;
        for (int i = 0; i < batch; i++) {
            int u = evUser[i];
            primary[u]++; // 主表写入
            if (primary[u] > probeCnt) {
                probeCnt = primary[u];
                probe = u; // 取本批出现最多的用户做演示（鸽笼原理保证 >= 4 次）
            }
        }
        System.out.println("  本批 " + batch + " 条写入主表，user=" + probe + " 计数=" + primary[probe]
                + "，副本此刻读=" + replica[probe] + "（复制尚未回放）");
        System.arraycopy(primary, 0, replica, 0, users); // 异步复制回放
        System.out.println("  回放后副本=" + replica[probe] + " -> 最终一致，报表脚注须写「延迟 ≤ N 秒」");

        System.out.println("【容量账】1 亿行 x 压缩后 ~20B = 2GB：单片够就别分；");
        System.out.println("  分片是为了「单次扫描时间/单机内存」到顶后的水平扩展，不是默认选项。");
    }
}''',
        exercises=[
            "把取模分片换成一致性哈希环（39-06），模拟 3 分片扩到 4 分片的数据迁移量：取模法要搬多少行、一致性哈希只搬多少行，写成对照表。",
            "写一个「广播 vs 点射」代价估算函数：输入分片数 N、总行数 R、选择率 s，输出两种形态的扫描行数与归并字节；用 5 组参数验证并给出「何时值得加二级聚合」的判断。",
            "思考题：为什么实时大屏能接受 day 分片的广播、而画像圈选必须 user 分片点射？从查询频率 × 单次代价的乘积角度反推两种负载的分片键选择。",
        ],
    ),
]
