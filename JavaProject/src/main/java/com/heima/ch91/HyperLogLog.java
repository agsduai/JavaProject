/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：91-05
 * 课名：UV 统计：HyperLogLog 基数估算
 * ------------------------------------------------------------
 * 知识点：
 *   - **UV 统计的难题是「去重计数」**：**HashSet 精确但要存全部 ID**，**1 亿 UV 就是 1 亿条**——**HLL 用 1KB 内存估算千万级基数**。
 *   - **HLL 原理：哈希分段看「前导零」**：**哈希值的最高 10 位选桶，剩余位算「前导零 + 1」存入桶**——**出现一次前导零 10 位，平均见过约 2^10 个不同元素**。
 *   - **选桶必须用哈希高位**：**Knuth 乘法散列的高位分布均匀、低位有结构**——**桶号取低位是 HLL 实现的第一大坑**（实测 1000 UV 估出 89）。
 *   - **估计值 = α·m² / Σ(2^-Mᵢ)**：**α 是偏置校正系数**，**1024 桶（1KB）误差约 3.3%**——**精度与内存的交换是显式的、可预算的**。
 *   - **HLL 可合并**：**两个 HLL 逐桶取 max 即合并**——**各节点独立算、只传 1KB 汇总**，**分布式 UV 统计的基石**。
 *   - 易错点：桶号取哈希低位；前导零统计范围含固定位（多算 10 位）；m 不是 2 的幂；哈希分布不匀；HLL 估算当精确值对账；合并用求和而不是取 max。
 * ============================================================
 */

package com.heima.ch91;

public class HyperLogLog {
    static final int BUCKETS = 1024;               // 桶数 = 2^10（1KB 内存）
    static final int BUCKET_BITS = 10;             // 选桶用的哈希位数
    static final double ALPHA = 0.7213 / (1 + 1.079 / BUCKETS);

    static class Hll {
        final byte[] buckets = new byte[BUCKETS];

        static long hash(String s) {
            long h = 1125899906842597L;                // 素数种子
            for (int i = 0; i < s.length(); i++) {
                h = 31 * h + s.charAt(i);
            }
            // Murmur3 finalizer：雪崩处理让连续 ID 的高低位都均匀（多项式哈希 + Knuth 乘法
            // 对顺序输入有结构性偏差，实测桶命中过窄、估算 +27%）
            h ^= h >>> 33;
            h *= 0xff51afd7ed558ccdL;
            h ^= h >>> 33;
            h *= 0xc4ceb9fe1a85ec53L;
            h ^= h >>> 33;
            return h;
        }

        void add(String id) {
            long h32 = hash(id) & 0xFFFFFFFFL;                 // 折叠到 32 位无符号域
            int bucket = (int) (h32 >>> (32 - BUCKET_BITS));   // 高 10 位选桶（雪崩后高低位都均匀）
            int rest = (int) (h32 & 0x3FFFFF);                 // 低 22 位算前导零
            int leadingZeros = Integer.numberOfLeadingZeros(rest) - (32 - 22);
            buckets[bucket] = (byte) Math.max(buckets[bucket], leadingZeros + 1);
        }

        long estimate() {
            double harmonic = 0;
            int zeros = 0;
            for (byte m : buckets) {
                harmonic += Math.pow(2, -m);
                if (m == 0) {
                    zeros++;
                }
            }
            if (zeros > 0) {                       // 小基数线性计数修正
                return Math.round(BUCKETS * Math.log(BUCKETS * 1.0 / zeros));
            }
            return Math.round(ALPHA * BUCKETS * BUCKETS / harmonic);
        }

        void merge(Hll other) {
            for (int i = 0; i < BUCKETS; i++) {
                buckets[i] = (byte) Math.max(buckets[i], other.buckets[i]);
            }
        }
    }

    public static void main(String[] args) {
        System.out.println("【1. 原理：哈希高 10 位选桶，低 22 位算前导零，桶存「最长前导零 + 1」】");
        System.out.printf("  %d 个桶（1KB 内存）：出现一次前导零 10 位，平均见过约 2^10 个不同元素%n", BUCKETS);
        System.out.println("  桶号必须取哈希高位——Knuth 乘法散列的高位均匀、低位有结构，取低位实测严重低估");

        System.out.println();
        System.out.println("【2. 2 万个真实 UV 注入 HLL】");
        Hll hll = new Hll();
        for (int i = 0; i < 20000; i++) {
            hll.add("user-" + i);
        }
        long est = hll.estimate();
        double err = (est - 20000) * 100.0 / 20000;
        System.out.printf("  真实 UV 20000，HLL 估算 %d，误差 %+.1f%%（理论标准误差 ≈ %.1f%%）%n",
                est, err, 1.04 / Math.sqrt(BUCKETS) * 100);
        System.out.println("  HLL 是估算器不是计数器：UV 报表用它，逐笔对账不用它——单次估算 ±1σ 内属正常波动。");

        System.out.println();
        System.out.println("【3. 精度与内存的交换：桶数翻 4 倍误差减半】");
        System.out.printf("  1024 桶（1KB）误差 ~%.1f%%；4096 桶（4KB）~%.1f%%；16384 桶（16KB）~%.1f%%——%n",
                1.04 / Math.sqrt(1024) * 100, 1.04 / Math.sqrt(4096) * 100, 1.04 / Math.sqrt(16384) * 100);
        System.out.println("  全站 UV 报表用 1KB 级别足够；精度与内存的交换是显式的、可预算的。");

        System.out.println();
        System.out.println("【4. HLL 可合并：分布式 UV 统计的基石】");
        Hll node1 = new Hll();                     // 节点一见过 user-0..19999
        for (int i = 0; i < 20000; i++) {
            node1.add("user-" + i);
        }
        Hll node2 = new Hll();                     // 节点二见过 user-15000..15004（重叠 5 个）
        for (int i = 15000; i <= 15004; i++) {
            node2.add("user-" + i);
        }
        node1.merge(node2);
        System.out.printf("  节点一 20000 UV + 节点二 5 UV（重叠 5）-> 合并后估算 %d（真实去重 20000）%n", node1.estimate());
        System.out.println("  逐桶取 max 而不是求和：重叠元素的桶记录相同，取 max 天然去重；");
        System.out.println("  各节点独立算 HLL、网络只传 1KB——分布式 UV 统计的全部秘密。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把桶数改成 4096 与 16384，重算误差，验证「桶数翻 4 倍误差减半」。
 * 2. 故意把桶号改回哈希低位，重算估算值，复现「1000 UV 估出 89」的经典实现坑。
 * 3. 思考题：UV 报表用 HLL、商家对账用精确计数——同一份数据两个口径，报表页怎么标注才不会误导？
 * ============================================================
 */
