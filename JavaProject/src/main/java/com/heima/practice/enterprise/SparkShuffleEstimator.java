/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 59-01
 * 课名：Shuffle 数据量与分区估算
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】给定输入记录数、map 任务数、reduce 分区数、单条字节数与压缩比，估算 shuffle 落盘/网络量、单分区数据量，做倾斜检测，并给出分区数建议。
 *   - 【考核点】数据量换算、分区均值、倾斜识别、参数建议
 *   - 【易错点】只算原始数据不算压缩；把 map 数当分区数；忽略热点 key 导致的单分区膨胀
 *   - 【提示】shuffle 量 = 记录数 × 单条字节 × 压缩比；单分区 = shuffle 量 / 分区数；热点 key 按占比直接乘
 * ============================================================
 */

package com.heima.practice.enterprise;

// ==================== 示例代码 ====================

public class SparkShuffleEstimator {
    public static void main(String[] args) {
        long inputRecords = 500_000_000L;
        int mapTasks = 200;
        int reducePartitions = 400;
        int bytesPerRecord = 120;
        double compression = 0.35;

        double shuffleBytes = (double) inputRecords * bytesPerRecord;
        double compressed = shuffleBytes * compression;
        System.out.printf("原始数据量：%.1f GB%n", shuffleBytes / 1e9);
        System.out.printf("shuffle 量（压缩后）：%.1f GB（落盘与网络各一份）%n", compressed / 1e9);
        System.out.printf("单 map task 平均产出：%.1f MB%n", compressed / mapTasks / 1e6);
        System.out.printf("单 reduce partition 平均读：%.1f MB%n", compressed / reducePartitions / 1e6);

        double hotKeyShare = 0.4;
        System.out.printf("某 key 占 %.0f%%：单分区将读 %.1f GB（需加盐或两阶段聚合）%n",
                hotKeyShare * 100, compressed * hotKeyShare / 1e9);

        long suggested = (long) Math.ceil(compressed / (128.0 * 1e6));
        System.out.println("按 128MB/分区估算建议分区数：" + Math.max(suggested, 1));
        System.out.println("分区过少：单任务内存吃紧、GC 飙升；分区过多：小文件与调度开销上涨");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把分区数从 400 改成 200，重算单分区数据量与建议分区数，说明分区过少会带来什么风险。
 * 2. 实现倾斜检测：给定各 key 的记录数，输出超过均值 3 倍的热点 key 清单与占比。
 * 3. 挑战：估算“加盐两阶段聚合”（盐数 8）后的 shuffle 量变化，说明加盐的额外网络代价与适用边界。
 * ============================================================
 */
