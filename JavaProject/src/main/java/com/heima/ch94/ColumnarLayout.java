/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：94-02
 * 课名：列式布局、列裁剪与块遍历
 * ------------------------------------------------------------
 * 知识点：
 *   - **布局即性能**：一行数据按列切开后，每列是一个紧密数组——没有对象头、没有指针跳转、类型齐整；行存则是 `Object[] row` 的引用交错（94-01 的记账已经证明两者差一个数量级）。
 *   - **列裁剪（column pruning）**：执行器只打开 SELECT/GROUP BY/WHERE 里出现的列文件——**少写一列就少读一段 IO**；`SELECT *` 在列存里是把「列裁剪」这个免费优化亲手关掉（77 章 SELECT * 污染 buffer pool 同款教训）。
 *   - **块（block/granule）是处理单位**：列存不是一行一行喂给算子，而是一次吐一批连续数组（真实引擎常见 8192 行/块）——for 循环贴着缓存跑，这是 94-05 向量化的地基。
 *   - **块级统计（min/max/行数）**：每块的统计写在元数据里，查询前先看统计：值域不匹配的块**整块跳过**，连解压都省掉——与 46 章 Parquet row group 裁剪、92 章位图圈选「先算交集再取行」同一思想。
 *   - **内存账**：1 亿行 × 8 字节 int 列 = 800MB 连续数组，顺序读即满带宽；同样的数据在行存里散落成亿个小对象，GC 扫描与指针追踪全来了（30 章对象布局与逃逸分析呼应）。
 *   - 易错点：以为列存「天生快」——快的前提是查询模式匹配（少列 × 大范围）；宽表几十列习惯性 SELECT *；不看统计就断言「这块肯定要读」。
 * ============================================================
 */

package com.heima.ch94;

// ==================== 示例代码 ====================

import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;

public class ColumnarLayout {
    static final int ROWS = 100_000;
    static final int BLOCK = 8192; // 真实引擎常见块大小，此处同款

    static int[] price;   // 列 1：价格
    static int[] cityId;  // 列 2：城市 id
    static long[] ts;     // 列 3：时间戳
    static String[] addr; // 列 4：长文本（模拟宽表里的地址列）

    /** 块级统计：每块记 min/max，查询前先裁剪 */
    static int[] blockMin, blockMax;

    static void buildStats(int[] col) {
        int blocks = (ROWS + BLOCK - 1) / BLOCK;
        blockMin = new int[blocks];
        blockMax = new int[blocks];
        for (int b = 0; b < blocks; b++) {
            int lo = b * BLOCK;
            int hi = Math.min(ROWS, lo + BLOCK);
            int mn = Integer.MAX_VALUE, mx = Integer.MIN_VALUE;
            for (int i = lo; i < hi; i++) {
                mn = Math.min(mn, col[i]);
                mx = Math.max(mx, col[i]);
            }
            blockMin[b] = mn;
            blockMax[b] = mx;
        }
    }

    /** 带「块裁剪」的区间求和：统计不命中的块整块跳过 */
    static long sumInRangePruned(int lo, int hi) {
        long sum = 0;
        int readRows = 0;
        for (int b = 0; b < blockMin.length; b++) {
            if (blockMax[b] < lo || blockMin[b] > hi) {
                continue; // 值域不相交，整块跳过（不解压）
            }
            int from = b * BLOCK;
            int to = Math.min(ROWS, from + BLOCK);
            for (int i = from; i < to; i++) {
                int v = price[i];
                if (v >= lo && v <= hi) {
                    sum += v;
                }
            }
            readRows += to - from;
        }
        System.out.println("  区间[" + lo + "," + hi + "]：总块 " + blockMin.length
                + "，命中块 " + readRows / BLOCK + "，实读行数 " + readRows + "/" + ROWS);
        return sum;
    }

    /** 无裁剪的对照版：每块都要读 */
    static long sumInRangeFull(int lo, int hi) {
        long sum = 0;
        for (int i = 0; i < ROWS; i++) {
            int v = price[i];
            if (v >= lo && v <= hi) {
                sum += v;
            }
        }
        return sum;
    }

    public static void main(String[] args) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        price = new int[ROWS];
        cityId = new int[ROWS];
        ts = new long[ROWS];
        addr = new String[ROWS];
        for (int i = 0; i < ROWS; i++) {
            // price 按趋势递增：模拟「按价格排序写入后」的局部聚集，块统计才有裁剪价值
            price[i] = 10 + i * 4990 / ROWS + rnd.nextInt(-20, 21);
            cityId[i] = rnd.nextInt(30);
            ts[i] = 1_700_000_000_000L + i * 1000L;
            addr[i] = "某省某市某区某街道" + i + "号"; // 长文本列
        }
        buildStats(price);

        System.out.println("【列裁剪：同一查询要打开几列】");
        System.out.println("  SELECT sum(price) FROM events        -> 打开 1 列（price）");
        System.out.println("  SELECT city, sum(price) ... GROUP BY -> 打开 2 列（cityId, price）");
        System.out.println("  SELECT * FROM events                 -> 打开 4 列（含长文本 addr）");
        long bytesSum = (long) ROWS * 4;
        long bytesAll = bytesSum + (long) ROWS * 4 + (long) ROWS * 8;
        for (int i = 0; i < ROWS; i += 1000) {
            bytesAll += addr[i].length() * 3L * 1000; // 长文本按 UTF-8 近似
        }
        System.out.println("  读取量账：只算 price≈" + bytesSum / 1024 + "KB，SELECT *≈"
                + bytesAll / 1024 + "KB —— 宽表越长，SELECT * 越亏");

        System.out.println("【块裁剪：price 按块统计后区间查询】");
        long prunedSum = sumInRangePruned(10, 50);
        long fullSum = sumInRangeFull(10, 50);
        System.out.println("  结果校验：裁剪版=" + prunedSum + "，全扫版=" + fullSum
                + "，一致=" + (prunedSum == fullSum));

        System.out.println("【块遍历：8192 行一批的顺序访问】");
        int blocks = (ROWS + BLOCK - 1) / BLOCK;
        long blkSum = 0;
        for (int b = 0; b < blocks; b++) {
            int[] chunk = Arrays.copyOfRange(price, b * BLOCK,
                    Math.min(ROWS, (b + 1) * BLOCK));
            for (int v : chunk) {
                blkSum += v;
            }
        }
        long directSum = 0;
        for (int v : price) {
            directSum += v;
        }
        System.out.println("  块数=" + blocks + "，块遍历 sum=" + blkSum
                + "，直接 sum=" + directSum + "，一致=" + (blkSum == directSum));
        System.out.println("  结论：处理单位是块不是行；统计先行能整块跳过，连解压都省。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给 cityId 列也建块统计并实现「等值裁剪」：查询 cityId=7 时统计跳过的块数，对比把城市列与价格列的统计一起用后的叠加效果。
 * 2. 把 BLOCK 从 8192 改成 1024/65536 重跑区间查询，统计「命中块数 × 块统计条数 × 内存占用」，说明块大小对裁剪粒度与统计开销的权衡。
 * 3. 思考题：为什么块统计在「数据按值排序或局部聚集」时裁剪效果好、在完全随机数据上失效？用什么手段让数据局部聚集起来？（提示：94-04 排序）
 * ============================================================
 */

