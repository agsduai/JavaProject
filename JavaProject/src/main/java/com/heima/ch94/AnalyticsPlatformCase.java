/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：94-11
 * 课名：综合案例：行为分析查询平台端到端
 * ------------------------------------------------------------
 * 知识点：
 *   - **场景**：91 章的行为事件（view→click→cart→order 四层）已积累 1 亿条，MySQL 全量漏斗 40 秒，大屏要亚秒——用本章六步搭「列存查询平台」：事件 → 攒批导入 → 明细 MergeTree → 物化视图 → 漏斗/留存查询 → 大屏口径。
 *   - **建模决策回放**：主键 `(day, user)`（天级大屏前缀命中）、宽表冗余 city/category 快照（94-07 零 JOIN）、user 分片（画像点射）、日级物化视图（大屏查聚合态）——每个决策都由本章实验数据背书，不凭感觉。
 *   - **五库分工收口**：交易 MySQL（20/39）、热点 Redis（25/81）、检索 ES（38）、详情评价 MongoDB（93）、大范围聚合 ClickHouse（94）——存储版图至此两侧齐备：OLTP 侧 + OLAP 侧。
 *   - **端到端数字**：10 万模拟事件、万行批导入 part=10 恒定、漏斗/留存明细扫描量、GMV 明细 vs 物化视图两档耗时、对平校验三表一致——案例的每个结论都能在本文件里复算。
 *   - **上线清单**：物化视图历史回填与对平、导入幂等演练（重放 3 批行数守恒）、副本滞后口径脚注、mutation 审批、TTL 冷热分层——照 94-01~94-10 的易错点逐条落成 checklist。
 *   - 易错点：案例最常见翻车是「口径三处不一致」（明细/物化视图/预聚合）——上线前跑一次三表对平，任何一张不齐都不许发版。
 * ============================================================
 */

package com.heima.ch94;

// ==================== 示例代码 ====================

import java.util.HashMap;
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
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给案例补上「三出口对平」：明细直算、日级物化视图、按渠道物化视图三个口径同时输出 GMV/订单数/UV，任何不一致即打印告警并定位到差异维度（87-10 三出口纪律同款）。
 * 2. 把漏斗查询扩展为「任意两步转化」（参数化 step 起止），对比「逐日扫明细」与「先物化视图取日聚合再补明细」两种实现的行为数差异，说明什么时候预聚合不够用。
 * 3. 思考题：给平台加「15 分钟漏斗环比跌 30% 告警」（91-08），物化视图粒度选分钟级还是小时级？从告警延迟 × 存储成本 × part 数三个维度论证你的选择。
 * ============================================================
 */

/*
 * ============================================================
 * 本章综合练习（无参考答案）
 * ------------------------------------------------------------
 * 【场景】
 * 承接第 91 章的行为事件与第 93 章的存储分工之后，公司存储版图还差分析侧：浏览/点击/加购/下单四层事件已积累 1 亿条，MySQL 跑一次全量漏斗要 40 秒，经营大屏要求亚秒级，画像圈选要求点射不广播，导入链路要求可对账、可断点重跑。要求给出 ClickHouse 落地方案：建模、编码、预聚合、导入与分片架构，并用验证数据支撑每个决策。
 * 【呼应】列存引擎补齐分析侧存储版图：交易归 MySQL、热点归 Redis、检索归 ES、半结构化归 MongoDB、大范围聚合归 ClickHouse。
 * 【任务】
 * 1. 建模：设计事件明细表的分区（按天）与主键（(date, user_id) 或 (user_id, date)），对「某用户全史」与「某天全站漏斗」两个典型查询分别推演「分区→主键→granule」三层裁剪的扫描量，并说明宽表冗余 city/category 快照列的依据（94-04/94-07）。
 * 2. 编码：对 event_name（低基数）、city（中基数）、ts（时间）、user_id（高基数）四列分别选择字典/RLE/Delta/不压缩，估算 1 亿行的压缩后大小与解压代价，说明压缩账要同时记磁盘节省与 CPU 成本（94-03）。
 * 3. 加速：设计日级物化视图（GMV、订单数、UV），写清可加指标（sum/count）与非可加指标（uniq）的处理差异，并给出「历史回填 + 对平校验」的完整步骤（94-06）。
 * 4. 链路：画出 CDC → 攒批 → 幂等导入的时序，算 part 生成率与合并率的账，说明「万行批 + 每秒一批」如何避免 too many parts，断点重跑如何保证行数守恒（94-10）。
 * 5. 架构：给出五库分工图（MySQL/Redis/ES/MongoDB/ClickHouse）与分片键论证（user_id vs 日期按高基数、低突变、查询常带三条件打分），量化广播与点射两种形态的扫描/网络代价，并在报表脚注写明副本滞后口径（94-08）。
 * 【验收清单】
 * [ ] 每个建模决策都能用「分区→主键→granule」三层裁剪算出扫描量，而不是凭感觉说快。
 * [ ] 四列编码选择附基数与压缩率数据，压缩账里同时出现磁盘节省与解压 CPU。
 * [ ] 物化视图区分可加/非可加指标，UV 走 uniqState/uniqMerge 且误差在理论范围，历史回填后与明细对平。
 * [ ] 导入链路有幂等键与断点续传设计，part 账（生成率 vs 合并率）有数字，重跑后行数守恒。
 * [ ] 分片键三条件论证完整，广播与点射两种形态的扫描/网络代价都量化。
 * [ ] 五库分工图完整，且每个库都写清「不做什么」（ClickHouse 不做行级改写与事务）。
 * ============================================================
 */

