/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：94-06
 * 课名：物化视图与预聚合
 * ------------------------------------------------------------
 * 知识点：
 *   - **查时算 vs 写时算**：明细表每次聚合都全量扫描（快也是亿行）；物化视图在**插入时**顺手把聚合态写进目标表——查询打小表，快一到三个数量级；91-09 的预聚合表在这里升级成引擎内建机制。
 *   - **AggregatingMergeTree 的状态语义**：目标表存的是「部分态」（sumState/countState/uniqState），查询用 sumMerge/countMerge/uniqMerge 合并出终值——**部分态可加性**是正确性的根：任意分片方式的态合并结果都等于全量直算。
 *   - **可加 vs 非可加**：GMV/订单数可加（分天加总=全量）；**UV 不可加**——同一用户两天都出现，分天 distinct 相加会重复计数，必须用 uniqState 存布景态、uniqMerge 合并——这是预聚合最常见的口径事故。
 *   - **明细表永远保留**：物化视图是加速层不是真相层；维度/口径定错要重建回填（63 章总线矩阵、91 章预聚合对平同纪律）——回填 = 存量明细重算写入 + 与明细对平。
 *   - **写入放大**：一张表挂 N 个物化视图，一次 INSERT 变 N+1 份写入——物化视图要按「查询频率 × 明细扫描代价」排序，只给真高频指标建（94-10 导入统筹这笔账）。
 *   - 易错点：建了视图忘回填历史（新表只有增量，报表突然变少）；把 UV/中位数当可加指标直加；物化视图上再挂物化视图（链式放大写入，故障排查地狱）。
 * ============================================================
 */

package com.heima.ch94;

// ==================== 示例代码 ====================

import java.util.HashMap;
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
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 实现小时级物化视图与「历史回填」函数：把存量明细按小时重算写入并校验「小时态合并 == 日态合并 == 明细直算」三层对平。
 * 2. 把 orders 指标改成「分渠道订单数」（channel 维度），回放一次「物化视图维度定错 → 重建 → 回填 → 对平」的完整流程，记录每一步的扫描量。
 * 3. 思考题：给一张明细表建 5 个物化视图，导入吞吐会怎么变？按「查询频率 × 明细扫描代价」给一张「值得预聚合」的打分表，并决定哪两个不该建。
 * ============================================================
 */

