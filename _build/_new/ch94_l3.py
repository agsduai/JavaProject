# -*- coding: utf-8 -*-
LESSONS = [
    dict(
        cls="ReplacingCollapsing",
        title="变更与删除：Replacing/Collapsing 合并树",
        points=[
            "**列存不做行级改写**：UPDATE/DELETE 是 **mutation**——后台把受影响的 part 整体重写、异步生效；一次改 1 行 = 重写一段 10 万行的列文件（77 章 B+ 树原地改页对比强烈）——设计上要**用追加 + 合并树语义替代改写**。",
            "**ReplacingMergeTree**：同主键多版本并存（version 列决胜负），后台合并时只留最大版本；但合并是异步的——**查询时可能读到多版本**，必须查询层按 (key, max(version)) 去重（或 FINAL，读时合并）——「最终一致读」的兜底要自己写。",
            "**GMV 翻倍事故**：订单改价 5 次留 5 个版本，忘去重的 sum 把同一笔订单算 5 遍——这是 ReplacingMergeTree 最经典的线上事故，去重必须落在查询模板里而不是「记得的时候」。",
            "**CollapsingMergeTree**：带 Sign 列（+1 建 / −1 撤），合并时正负对消——状态类数据（库存/余额/在线状态）的经典解；查询 `SUM(sign * value)` 取净值，对消前的中间态也要能算对。",
            "**两本账守恒**：写入流水账（+1/−1 逐笔）与状态账（净值）必须对平：`count(+1) - count(-1) == 状态行数` 且每笔 −1 都能找到来源 +1——84/85/86 章三本账纪律在列存里的同款实现，对账函数是兜底闸门。",
            "**删除的正确姿势**：按分区 DROP 是元数据操作（O(1)）；行级 DELETE 走 mutation 重写——**删除量大先想分区设计**（94-04 的分区在这里二次兑现）。",
            "易错点：ReplacingMergeTree 查询忘去重（GMV 翻倍）；Collapsing 的 −1 无来源 +1（对账挂起、状态为负）；mutation 当常规手段天天跑（写放大 + 合并风暴）。",
        ],
        code=r'''import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ReplacingCollapsing {
    /** ReplacingMergeTree：同主键多版本 */
    record OrderVer(String orderId, int version, int amount) {
    }

    /** CollapsingMergeTree：Sign 流水 */
    record SignRow(String key, int sign, int value) {
    }

    public static void main(String[] args) {
        System.out.println("【ReplacingMergeTree：订单 o1 改价 5 次】");
        List<OrderVer> part = new ArrayList<>();
        String[] states = {"下单 100", "改价 90", "改价 80", "优惠 75", "改价 68"};
        int[] amounts = {100, 90, 80, 75, 68};
        for (int v = 1; v <= 5; v++) {
            part.add(new OrderVer("o1", v, amounts[v - 1]));
        }
        System.out.println("  原始查询（未去重）：" + part.size() + " 行 -> ");
        int badGmv = 0;
        for (OrderVer o : part) {
            badGmv += o.amount();
            System.out.println("    v" + o.version() + " amount=" + o.amount() + "（" + states[o.version() - 1] + "）");
        }
        System.out.println("  事故口径 sum(amount)=" + badGmv + " —— 同一笔订单算了 " + part.size() + " 遍（GMV 翻倍事故）");

        Map<String, OrderVer> dedup = new HashMap<>();
        for (OrderVer o : part) {
            OrderVer cur = dedup.get(o.orderId());
            if (cur == null || o.version() > cur.version()) {
                dedup.put(o.orderId(), o); // 查询层按 (key, max(version)) 去重
            }
        }
        OrderVer finalRow = dedup.get("o1");
        System.out.println("  正确口径（key, max(version) 去重）=" + dedup.size() + " 行，amount="
                + finalRow.amount() + "（FINAL 语义等价：读时合并）");

        System.out.println("【CollapsingMergeTree：库存流水】");
        List<SignRow> ledger = new ArrayList<>();
        ledger.add(new SignRow("sku1", 1, 100)); // 入库 100
        ledger.add(new SignRow("sku1", 1, 50));  // 入库 50
        ledger.add(new SignRow("sku1", -1, 100)); // 退货冲正 100
        ledger.add(new SignRow("sku2", -1, 80)); // 异常：无来源的 -1（漏撤）
        Map<String, long[]> net = new HashMap<>(); // key -> [sumSign, sumSignValue]
        for (SignRow r : ledger) {
            long[] st = net.computeIfAbsent(r.key(), k -> new long[2]);
            st[0] += r.sign();
            st[1] += r.sign() * r.value();
        }
        for (Map.Entry<String, long[]> e : net.entrySet()) {
            long stateRows = e.getValue()[0];
            long stateValue = e.getValue()[1];
            boolean ok = stateRows > 0; // 对账：count(+1) - count(-1) 必须 >= 0
            System.out.println("  " + e.getKey() + "：状态行=" + stateRows + "，净值=" + stateValue
                    + (ok ? "（对账通过）" : "（对账失败：count(+)-count(-)<0，存在漏撤或重放！）"));
        }
        System.out.println("  sku1 净值 = 100 + 50 - 100 = 50，流水账与状态账守恒；sku2 被 -1 打穿被对账函数抓住。");

        System.out.println("【mutation 的写放大】");
        int partRows = 10_000;
        int[] columnData = new int[partRows];
        for (int i = 0; i < partRows; i++) {
            columnData[i] = i;
        }
        // 改 1 行：列存 mutation 重写整个 part
        int rewritten = 0;
        int[] copy = new int[partRows];
        for (int i = 0; i < partRows; i++) {
            copy[i] = (i == 5000) ? -1 : columnData[i];
            rewritten++;
        }
        int btreeRows = 100; // B+ 树原地改 1 页（16KB 约 100 行）
        System.out.println("  改 1 行：列存重写 " + rewritten + " 行（整个 part），B+ 树原地改 ~" + btreeRows
                + " 行（1 页）——写放大 " + (rewritten / btreeRows) + " 倍");
        System.out.println("  工程结论：状态流转用 Sign/Version 追加， mutation 留给低频运维并走审批。");
    }
}''',
        exercises=[
            "实现「FINAL 读时合并」与「后台合并完成后再查」两条路径，对 5 版本订单各算一次 GMV，对比两条路径的扫描行数，并写一条「什么时候必须 FINAL」的规则。",
            "用 CollapsingMergeTree 实现库存流水：入库/出库/盘点冲正全部成对写入；故意丢一笔 −1 让对账函数报错，再实现「从流水重建状态账」的修复程序（85 章盘点差异单同思路）。",
            "思考题：为什么改一行会毁掉整段压缩（改 1 行 → 解压整块 → 重压整块）？从字典与游程编码的块内依赖角度说明，并推导「mutation 频率上限」该怎么估。",
        ],
    ),
    dict(
        cls="IngestionBatching",
        title="批量导入与 CDC 数据链路",
        points=[
            "**ClickHouse 害怕小 INSERT**：每次 INSERT 生成一个 part，后台合并追不上就抛 too many parts 拒写——**每秒 ≤1 次、每批 ≥1 万行**是官方推荐；攒批把 10 万次单条 INSERT 变 10 次万行批。",
            "**part 账是导入的生死账**：part 生成率 vs 合并率——单条 ×1 万/s ≫ 合并上限，必炸；万行批 ×10/s = 10 part/s，四路合并一路就压得住。**导入吞吐的上限由 part 数决定，不是网卡**。",
            "**CDC 链路四步**：业务库 binlog（28 章 MQ / 78 章事件驱动）→ Kafka 分区缓冲 → 消费端按 (表, 分区) 攒批 → 万行批 INSERT；**逐条转发是反模式**：上游 10 万 TPS 直接打死列存。",
            "**幂等重跑**：同批次带批次号，Replacing 语义或「已导入集合」去重——Kafka 的 at-least-once（62 章 Offset 三语义）必然重放，导入必须当幂等流水设计；重放后行数守恒、聚合对平，才算导入成功。",
            "**导入校验三步**：行数守恒（源 N = 去重后 N）、对平校验（导入后聚合 vs 源库聚合，91 章预聚合对平同款）、抽样核对字段——**导入是可对账的流水，不是跑完就完**。",
            "**冷热分层与 TTL**：热数据（7 天）SSD、冷数据落 HDD/对象存储，TTL 到期整 part 淘汰几乎零成本（46 章数据分层呼应）；分区按天设计让 TTL 与 DROP 都落在整目录上。",
            "易错点：微服务逐条 INSERT（part 风暴）；CDC 单条转发；重试不带幂等键（数据翻倍）；分区过细 + 小批次 = part 数爆炸的乘法效应。",
        ],
        code=r'''import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public class IngestionBatching {
    static final int TOO_MANY_PARTS = 300;   // 合并上限
    static final int MERGE_RATE = 100;       // 后台每秒可消化 part 数

    public static void main(String[] args) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        int messages = 30_000;

        System.out.println("【模式 A：逐条 INSERT】");
        // 1 万条/秒的单条写入：part 生成率 10000/s，合并率 100/s
        int parts = 0, rejected = 0, accepted = 0;
        for (int sec = 0; sec < 3; sec++) {
            for (int i = 0; i < 10_000; i++) {
                parts++; // 每条一个 part
            }
            if (parts > TOO_MANY_PARTS) {
                rejected += parts - TOO_MANY_PARTS;
                accepted += TOO_MANY_PARTS;
                parts = TOO_MANY_PARTS;
            } else {
                accepted += parts;
            }
            parts = Math.max(0, parts - MERGE_RATE);
            System.out.println("  第 " + (sec + 1) + " 秒末：part 数=" + parts
                    + "（生成 10000/s vs 合并 " + MERGE_RATE + "/s）");
        }
        System.out.println("  结果：接受 " + accepted + " 条，拒绝 " + rejected
                + " 条 —— too many parts，导入吞吐被 part 数锁死");

        System.out.println("【模式 B：万行批 + 每秒一批】");
        parts = 0;
        accepted = 0;
        rejected = 0;
        for (int sec = 0; sec < 3; sec++) {
            parts++;               // 一批 = 1 个 part
            accepted += 10_000;    // 1 万行
            parts = Math.max(0, parts - MERGE_RATE);
            System.out.println("  第 " + (sec + 1) + " 秒末：part 数=" + parts
                    + "（生成 1/s，合并随时消化）");
        }
        System.out.println("  结果：接受 " + accepted + " 条，拒绝 " + rejected
                + " 条 —— 同样 1 万行/秒，part 账从崩盘变闲庭信步");

        System.out.println("【幂等重跑：批次重放不翻倍】");
        int batches = 10, rowsPerBatch = 3_000;
        Set<Long> imported = new HashSet<>(); // 已导入集合（Replacing 语义模拟）
        int srcSum = 0, loadedRows = 0, loadedSum = 0;
        for (int b = 0; b < batches; b++) {
            for (int r = 0; r < rowsPerBatch; r++) {
                int amount = rnd.nextInt(1000);
                srcSum += amount;
                imported.add((long) b << 32 | r);
            }
        }
        // 断点重放：第 5~7 批重复投递（Kafka at-least-once 必然发生）
        int replayRows = 0;
        for (int b = 5; b <= 7; b++) {
            for (int r = 0; r < rowsPerBatch; r++) {
                replayRows++;
                long key = (long) b << 32 | r;
                if (imported.contains(key)) {
                    continue; // 幂等：已导入跳过
                }
                imported.add(key);
            }
        }
        loadedRows = imported.size();
        System.out.println("  源头 " + batches + " 批 x " + rowsPerBatch + " 行 = "
                + batches * rowsPerBatch + " 行，重放 3 批共 " + replayRows + " 条重复投递");
        System.out.println("  无幂等会变成 " + (batches * rowsPerBatch + replayRows)
                + " 行（数据翻倍事故），带「已导入集合」后 = " + loadedRows + " 行，守恒="
                + (loadedRows == batches * rowsPerBatch));

        System.out.println("【导入校验】行数守恒=" + (loadedRows == batches * rowsPerBatch)
                + "；聚合对平用「导入后 sum == 源库 sum」在真实链路里再走一遍（91-09 同款）。");
    }
}''',
        exercises=[
            "实现「异步攒批缓冲区」：容量与时间双阈值（满 1 万行或满 1 秒 flush），灌 5 万条模拟消息，统计两种阈值各触发几次、每批实际行数分布。",
            "设计导入断点续传：批次号递增 + 「已导入批次」持久化，模拟第 7 批失败后进程重启重跑，验证最终行数守恒且源 sum 与载入 sum 对平。",
            "思考题：为什么 Kafka 允许逐条写而 ClickHouse 要求万行批？从「段文件追加成本」与「part 合并成本」的差异推演，并给一条「什么数据适合先落 Kafka 再攒批入列存」的判断。",
        ],
    ),
    dict(
        cls="AnalyticsPlatformCase",
        title="综合案例：行为分析查询平台端到端",
        points=[
            "**场景**：91 章的行为事件（view→click→cart→order 四层）已积累 1 亿条，MySQL 全量漏斗 40 秒，大屏要亚秒——用本章六步搭「列存查询平台」：事件 → 攒批导入 → 明细 MergeTree → 物化视图 → 漏斗/留存查询 → 大屏口径。",
            "**建模决策回放**：主键 `(day, user)`（天级大屏前缀命中）、宽表冗余 city/category 快照（94-07 零 JOIN）、user 分片（画像点射）、日级物化视图（大屏查聚合态）——每个决策都由本章实验数据背书，不凭感觉。",
            "**五库分工收口**：交易 MySQL（20/39）、热点 Redis（25/81）、检索 ES（38）、详情评价 MongoDB（93）、大范围聚合 ClickHouse（94）——存储版图至此两侧齐备：OLTP 侧 + OLAP 侧。",
            "**端到端数字**：10 万模拟事件、万行批导入 part=10 恒定、漏斗/留存明细扫描量、GMV 明细 vs 物化视图两档耗时、对平校验三表一致——案例的每个结论都能在本文件里复算。",
            "**上线清单**：物化视图历史回填与对平、导入幂等演练（重放 3 批行数守恒）、副本滞后口径脚注、mutation 审批、TTL 冷热分层——照 94-01~94-10 的易错点逐条落成 checklist。",
            "易错点：案例最常见翻车是「口径三处不一致」（明细/物化视图/预聚合）——上线前跑一次三表对平，任何一张不齐都不许发版。",
        ],
        code=r'''import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public class AnalyticsPlatformCase {
    static final int DAYS = 7, USERS = 5000, EVENTS = 100_000;
    static int[] day, user, step, amount, cityId;
    static Map<Integer, long[]> dailyMv = new HashMap<>(); // 日级物化视图: [gmv, orders]
    static long SINK;

    /** 事件权重递减：view 50% / click 25% / cart 15% / order 10%，产出真实形状的漏斗 */
    static int weightedStep(ThreadLocalRandom rnd) {
        double w = rnd.nextDouble();
        return w < 0.5 ? 0 : w < 0.75 ? 1 : w < 0.9 ? 2 : 3;
    }

    public static void main(String[] args) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();

        // 1) 事件生成（91-01 schema 通过后的合法事件），按天写入模拟主键 (day,user) 排序；
        //    每个用户有随机粘性 s∈[0.75,1.0]，第 d 天活跃概率 ≈ s×0.9^d（自然流失，留出真实留存曲线）
        day = new int[EVENTS];
        user = new int[EVENTS];
        step = new int[EVENTS];
        amount = new int[EVENTS];
        cityId = new int[EVENTS];
        java.util.List<java.util.Set<Integer>> active = new java.util.ArrayList<>();
        for (int d = 0; d < DAYS; d++) {
            java.util.Set<Integer> set = new HashSet<>();
            for (int u = 0; u < USERS; u++) {
                double stick = 0.75 + rnd.nextDouble() * 0.25;
                if (rnd.nextDouble() < stick * Math.pow(0.9, d)) {
                    set.add(u);
                }
            }
            active.add(set);
        }
        int idx = 0;
        for (int d = 0; d < DAYS; d++) {
            java.util.List<Integer> pool = new java.util.ArrayList<>(active.get(d));
            for (int k = 0; k < EVENTS / DAYS && idx < EVENTS && !pool.isEmpty(); k++, idx++) {
                day[idx] = d;
                user[idx] = pool.get(rnd.nextInt(pool.size()));
                step[idx] = weightedStep(rnd); // 0 view 1 click 2 cart 3 order（权重递减）
                amount[idx] = step[idx] == 3 ? 10 + rnd.nextInt(2000) : 0;
                cityId[idx] = rnd.nextInt(30);
            }
        }
        while (idx < EVENTS) { // 余量归入最后一天
            day[idx] = DAYS - 1;
            user[idx] = rnd.nextInt(USERS);
            step[idx] = weightedStep(rnd);
            amount[idx] = step[idx] == 3 ? 10 + rnd.nextInt(2000) : 0;
            cityId[idx] = rnd.nextInt(30);
            idx++;
        }

        // 2) 万行批导入 + 物化视图同步聚合（写时算）
        int batches = EVENTS / 10_000;
        int parts = batches; // 每批 1 个 part
        for (int i = 0; i < EVENTS; i++) {
            if (step[i] == 3) {
                long[] st = dailyMv.computeIfAbsent(day[i], k -> new long[2]);
                st[0] += amount[i];
                st[1]++;
            }
        }
        System.out.println("【导入账】" + EVENTS + " 条分 " + batches + " 批（1 万行/批），part 数=" + parts
                + "（恒定不涨，94-10 的账）");

        // 3) 漏斗查询：明细只扫 day=6 一个分区（分区裁剪）
        int from = -1, to = -1;
        for (int i = 0; i < EVENTS; i++) {
            if (day[i] == 6) {
                if (from < 0) {
                    from = i;
                }
                to = i;
            }
        }
        long st = System.nanoTime();
        Map<Integer, Integer> maxStep = new HashMap<>();
        int scanned = to - from + 1;
        for (int i = from; i <= to; i++) {
            maxStep.merge(user[i], step[i], Math::max);
        }
        int[] funnel = new int[4];
        for (int ms : maxStep.values()) {
            for (int k = 0; k <= ms; k++) {
                funnel[k]++;
            }
        }
        long funnelNs = System.nanoTime() - st;
        System.out.println("【漏斗（day=6）】扫 " + scanned + "/" + EVENTS + " 行（分区裁剪 "
                + String.format("%.0f%%", 100.0 * scanned / EVENTS) + "），耗时 " + funnelNs / 1000 + " us");
        System.out.println("  view=" + funnel[0] + " click=" + funnel[1] + " cart=" + funnel[2]
                + " order=" + funnel[3] + "，转化率 view->order="
                + String.format("%.1f%%", 100.0 * funnel[3] / funnel[0]));

        // 4) GMV 两档：明细查时算 vs 物化视图写时算
        st = System.nanoTime();
        long gmvDetail = 0, ordersDetail = 0;
        for (int i = 0; i < EVENTS; i++) {
            if (step[i] == 3) {
                gmvDetail += amount[i];
                ordersDetail++;
            }
        }
        long detailNs = System.nanoTime() - st;
        st = System.nanoTime();
        long gmvMv = 0, ordersMv = 0;
        for (long[] s : dailyMv.values()) {
            gmvMv += s[0];
            ordersMv += s[1];
        }
        long mvNs = System.nanoTime() - st;
        System.out.println("【GMV 两档】明细全扫 " + EVENTS + " 行 " + detailNs / 1000 + " us | "
                + "物化视图 " + dailyMv.size() + " 行聚合态 " + mvNs / 1000 + " us");
        System.out.println("  对平：GMV " + gmvMv + "==" + gmvDetail + " -> " + (gmvMv == gmvDetail)
                + "；订单数 " + ordersMv + "==" + ordersDetail + " -> " + (ordersMv == ordersDetail));

        // 5) 留存 cohort（91-04 口径）：首访日在 day0 的用户后续 6 天活跃
        int[] firstDay = new int[USERS];
        java.util.Arrays.fill(firstDay, -1);
        for (int i = 0; i < EVENTS; i++) {
            if (firstDay[user[i]] < 0 || day[i] < firstDay[user[i]]) {
                firstDay[user[i]] = day[i];
            }
        }
        Set<Integer> cohort = new HashSet<>();
        for (int u = 0; u < USERS; u++) {
            if (firstDay[u] == 0) {
                cohort.add(u);
            }
        }
        boolean[][] seen = new boolean[DAYS][USERS];
        for (int i = 0; i < EVENTS; i++) {
            seen[day[i]][user[i]] = true;
        }
        StringBuilder retLine = new StringBuilder();
        for (int d = 0; d < DAYS; d++) {
            int act = 0;
            for (int u : cohort) {
                if (seen[d][u]) {
                    act++;
                }
            }
            SINK += act;
            retLine.append("D").append(d).append("=")
                    .append(String.format("%.0f%%", 100.0 * act / cohort.size())).append(" ");
        }
        System.out.println("【留存】cohort(day0)=" + cohort.size() + " 人：" + retLine);

        // 6) 用户点查：user 分片路由（94-08 结论复用）
        int targetShard = (int) (((1234 * 0x9E3779B97F4A7C15L) >>> 40) % 3);
        int shardRows = 0;
        for (int i = 0; i < EVENTS; i++) {
            if ((int) (((user[i] * 0x9E3779B97F4A7C15L) >>> 40) % 3) == targetShard) {
                shardRows++;
            }
        }
        System.out.println("【画像点查】user=1234：user 分片点射 1/3 分片（扫 " + shardRows
                + " 行）vs day 分片广播 3/3（扫 " + EVENTS + " 行）");

        // 7) 一页纸决策表
        System.out.println("【决策表】");
        System.out.println("  主键 (day,user)  -> 天级查询裁剪到 1/7 分区，漏斗扫 " + scanned + " 行");
        System.out.println("  宽表冗余快照列   -> 漏斗/GMV/留存全程 0 次 JOIN");
        System.out.println("  日级物化视图     -> 大屏 GMV 查 " + dailyMv.size() + " 行聚合态，对平通过");
        System.out.println("  user_id 分片     -> 画像查询点射，扫描量 " + shardRows + " 行");
        System.out.println("  万行批导入       -> part=" + parts + " 恒定，重放幂等（94-10）");
        System.out.println("  五库分工         -> 交易 MySQL | 热点 Redis | 检索 ES | 半结构化 MongoDB | 分析 ClickHouse");
        System.out.println("  SINK=" + SINK + "（结果已消费，防死代码消除）");
    }
}''',
        exercises=[
            "给案例补上「三出口对平」：明细直算、日级物化视图、按渠道物化视图三个口径同时输出 GMV/订单数/UV，任何不一致即打印告警并定位到差异维度（87-10 三出口纪律同款）。",
            "把漏斗查询扩展为「任意两步转化」（参数化 step 起止），对比「逐日扫明细」与「先物化视图取日聚合再补明细」两种实现的行为数差异，说明什么时候预聚合不够用。",
            "思考题：给平台加「15 分钟漏斗环比跌 30% 告警」（91-08），物化视图粒度选分钟级还是小时级？从告警延迟 × 存储成本 × part 数三个维度论证你的选择。",
        ],
    ),
]
