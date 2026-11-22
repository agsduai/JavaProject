/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：92-10
 * 课名：位图与人群包压缩
 * ------------------------------------------------------------
 * 知识点：
 *   - **位图 = 用一位表示一个用户**：**第 i 位 = 1 表示用户 i 在集合里**——**百万用户只需 125 KB，比 Set 省几个数量级**。
 *   - **位图圈选 = 位运算**：**AND 交 = 按位与 &，OR 并 = 按位或 |，NOT 补 = 按位取反 ~**——**CPU 一条指令处理 64 个用户**。
 *   - **用户 ID 要映射成下标**：**uid -> 连续下标（0..N-1）**——**稀疏 uid 直接当位号会浪费海量内存，要先做字典映射**。
 *   - **压缩：RoaringBitmap 分块**：**稀疏块存数组，稠密块存位图**（与 91-05 HyperLogLog「分段估计」思路同源）——**纯位图在稀疏场景并不省**。
 *   - **人群包 = 位图 + 元信息**：**人群名、标签条件、人数、生成时间**——**运营拿去投放时要知道「这是谁、多少人、什么时候生成的」**。
 *   - 易错点：uid 直接当位号；稀疏数据用纯位图；忘记 NOT 依赖全集；人群包不带元信息；位运算优先级写错。
 * ============================================================
 */

package com.heima.ch92;

public class BitmapCrowd {
    // 8 个演示用户，用两个 long（每 64 位一个桶）存位图
    static long[] bitmap = new long[1]; // 演示 8 人 < 64 位

    public static void main(String[] args) {
        System.out.println("【1. 用户 ID -> 连续下标（先做字典映射）】");
        String[] ids = {"u1", "u2", "u3", "u4", "u5", "u6", "u7", "u8"};
        System.out.println("  uid 映射为 0..7 的连续下标，位图第 i 位表示下标 i 的用户是否在集合里。");

        System.out.println();
        System.out.println("【2. 设位与清位】");
        long women = 0;    // 性别=女
        long hangzhou = 0; // 城市=杭州
        women = set(women, 0); women = set(women, 2); women = set(women, 4);
        hangzhou = set(hangzhou, 0); hangzhou = set(hangzhou, 2); hangzhou = set(hangzhou, 6);
        System.out.println("  性别=女      -> " + bits(women));
        System.out.println("  城市=杭州    -> " + bits(hangzhou));

        System.out.println();
        System.out.println("【3. 位运算圈选：AND / OR / NOT】");
        long and = women & hangzhou;                    // 交
        long or = women | hangzhou;                     // 并
        long not = ~women & mask(8);                    // 补（& 全集掩码，限定 8 位）
        System.out.println("  女 AND 杭州   -> " + bits(and) + "（" + count(and) + " 人）");
        System.out.println("  女 OR  杭州   -> " + bits(or) + "（" + count(or) + " 人）");
        System.out.println("  NOT 女       -> " + bits(not) + "（" + count(not) + " 人，NOT 依赖全集边界）");

        System.out.println();
        System.out.println("【4. 内存对比：位图 vs Set】");
        int n = 1_000_000; // 百万用户
        System.out.printf("  纯位图：%,d 位 = %,d KB；Set<Integer> 存对象：约几十 MB——位图省几个数量级。%n",
                n, n / 8 / 1024);
        System.out.println("  稀疏人群用 RoaringBitmap 分块（稀疏存数组、稠密存位图），比纯位图更省。");
    }

    static long set(long b, int i) {
        return b | (1L << i);
    }

    static long mask(int bits) {
        return (1L << bits) - 1;
    }

    static int count(long b) {
        return Long.bitCount(b);
    }

    static String bits(long b) {
        StringBuilder sb = new StringBuilder();
        for (int i = 7; i >= 0; i--) {
            sb.append((b >> i) & 1);
        }
        return sb.toString();
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 实现「OR」并集后统计人数，并解释「女 OR 杭州」为什么比「女 AND 杭州」人数多。
 * 2. 把演示扩到 100 个用户（两个 long 桶），实现跨桶的 AND 运算与人数统计。
 * 3. 思考题：用户 ID 到连续下标的映射如果频繁增删，位图与下标映射如何保持一致？为什么 RoaringBitmap 要分块？
 * ============================================================
 */
