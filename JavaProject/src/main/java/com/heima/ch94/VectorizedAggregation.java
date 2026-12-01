/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：94-05
 * 课名：向量化执行与聚合
 * ------------------------------------------------------------
 * 知识点：
 *   - **两种执行方式**：逐行（一行一次接口调用 + 装箱拆箱 + 不可预测的分支）vs 向量化（一次一个 int[] 连续块、循环紧贴流水线）——传统 OLTP 引擎逐行，ClickHouse 全程向量化，94-02 的「块」在这里兑现。
 *   - **向量化为什么快**：类型齐整 → 无分支预测惩罚；连续内存 → 硬件预取生效；批量算子 → 函数调用开销摊薄几千倍（34 章动态数组摊还同思想）。
 *   - **哈希聚合三步**：分组键批量算哈希进表、值列批量累加、聚合表按分组基数收缩——**分组基数是聚合内存的第一变量**：基数 10 的表几百字节，基数 100 万的表几百 MB。
 *   - **COUNT/DISTINCT 代价分级**：`count()` 走元数据近零成本；`count(column)` 要解压列；`uniqExact` 精确去重要哈希全集，`uniq` 近似（HyperLogLog，91-05 用 1KB 估 2 万 UV）——**报表口径必须写清用了哪个**，混用就是口径漂移。
 *   - **度量要防死代码**：基准循环的结果必须「消费」掉（打印或写入 volatile），否则 JIT 判定无害直接消除——80-02 的教训在写基准时天天遇到。
 *   - 易错点：拿逐行接口的耗时冒充「列存快」（没做向量化就下结论）；GROUP BY 键挑了高基数列（聚合表爆炸）；uniq/uniqExact 混用导致同一报表两个 UV 口径。
 * ============================================================
 */

package com.heima.ch94;

// ==================== 示例代码 ====================

import java.util.ArrayList;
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
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 实现两阶段聚合：先按块（8192 行）局部聚合出小表，再把各块小表合并成全局表；对比单阶段聚合在基数 10 万时的哈希表峰值条数与耗时。
 * 2. 把 HLL 桶数改成 64/1024 各跑一遍，实测误差与 1.04/√m 理论线对照，并给出「大屏/结算/审计」三档分别该用多少桶的建议。
 * 3. 思考题：为什么向量化对「表达式计算」收益最大、对「哈希表查找」收益有限？从分支预测与随机内存访问两个角度分析。
 * ============================================================
 */

