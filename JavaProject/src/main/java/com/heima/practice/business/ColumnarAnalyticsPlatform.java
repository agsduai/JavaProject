/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 94-01
 * 课名：行为事件列存查询平台
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】为第 91 章行为事件（view/click/cart/order）设计列存落地：明细表分区与主键列序选择并推演「分区→主键→granule」三层裁剪；对 event_name、city、ts、user_id 四列选择编码并算压缩率；实现日级物化视图（区分可加/非可加指标）并与明细对平；实现 user_id 与日期两种分片路由并量化广播/点射；输出五库分工说明。
 *   - 【考核点】MergeTree 三层裁剪、编码按基数选择、物化视图可加性、分片键三条件论证
 *   - 【易错点】拿稀疏索引当点查索引（定位不到行）；UV 当可加指标直加（跨天重复计数）；逐条 INSERT 生成 part 风暴；副本异步滞后不写报表口径
 *   - 【提示】granule 缩小到 1024 行模拟；物化视图存「部分态」，查询用 merge 语义合并后与明细对平；分片对比输出「触碰分片 × 扫描行数 × 归并段数」三元组；导入按「万行批 + 每秒一批」算 part 生成率与合并率的账
 * ============================================================
 */

package com.heima.practice.business;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// 技术示范（非本题答案）：granule 稀疏索引裁剪 + 字典编码 + 物化视图对平的最小实现
public class ColumnarAnalyticsPlatform {
    /** granule：主键首行值 + 行号区间（排序数据的 min/max 即首尾行） */
    record Granule(int firstDay, int fromRow, int toRow) {
    }

    /** 稀疏主键索引：区间不命中整格跳过（不定位到行——点查别用它） */
    static int pruneByDay(List<Granule> gs, int qDay, int[] day) {
        int hit = 0;
        for (Granule g : gs) {
            int lastDay = day[g.toRow() - 1];
            if (g.firstDay() <= qDay && lastDay >= qDay) {
                hit++;
            }
        }
        return hit;
    }

    /** 字典编码：值表 + 紧凑 id，往返解码必须无损 */
    static Map<String, Integer> dict = new HashMap<>();

    static int[] dictEncode(String[] col) {
        int[] ids = new int[col.length];
        for (int i = 0; i < col.length; i++) {
            ids[i] = dict.computeIfAbsent(col[i], k -> dict.size());
        }
        return ids;
    }

    /** 物化视图「部分态」：可加指标 sum/count 直并；非可加 UV 必须按日保留 distinct 语义 */
    static Map<Integer, long[]> dailyMv = new HashMap<>();

    static void ingest(int day0, String event, int amount) {
        if (event.equals("order")) {
            long[] st = dailyMv.computeIfAbsent(day0, k -> new long[2]);
            st[0] += amount; // sumState
            st[1]++;         // countState
        }
    }

    public static void main(String[] args) {
        int[] day = new int[4096];
        String[] events = new String[4096];
        for (int i = 0; i < 4096; i++) {
            day[i] = i / 1024; // 每天一 granule 尺寸，已按 (day, user) 有序
            events[i] = i % 4 == 3 ? "order" : "view";
            ingest(day[i], events[i], 100);
        }
        List<Granule> gs = new ArrayList<>();
        for (int from = 0; from < 4096; from += 1024) {
            gs.add(new Granule(day[from], from, Math.min(4096, from + 1024)));
        }
        System.out.println("granule=" + gs.size() + "，查 day=1 命中格="
                + pruneByDay(gs, 1, day) + "/" + gs.size() + "（其余整格跳过）");

        int[] ids = dictEncode(new String[]{"view", "order", "view", "cart", "order"});
        System.out.println("字典编码=" + java.util.Arrays.toString(ids)
                + "，字典条目=" + dict.size() + "（低基数 8bit id；高基数列留原始）");

        long gmv = 0, orders = 0;
        for (long[] st : dailyMv.values()) {
            gmv += st[0];
            orders += st[1];
        }
        System.out.println("物化视图对平：GMV=" + gmv + "，订单数=" + orders
                + "（与明细直算一致才叫对平；UV 直加会翻倍，必须走 uniqState/Merge）");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 画出事件明细表的完整结构（分区键、主键列序、宽表冗余快照列），用「分区→主键→granule」三层裁剪推演「某用户全史」与「某天全站漏斗」各自的扫描量；再把主键列序反过来跑一遍，说明主键列序没有全赢、只有与查询匹配。
 * 2. 对四列分别实现字典/RLE/Delta 编码并输出压缩率与往返校验；估算 1 亿行落盘大小，说明高基数列为什么留原始，压缩账为什么必须同时记磁盘节省与解压 CPU。
 * 3. 挑战：画出 CDC → 攒批 → 幂等导入的端到端时序：Kafka 重放第 5~7 批时行数如何守恒、part 生成率与合并率的账怎么算、物化视图回填历史后如何与明细对平；标注每一段失败时的补偿手段与最大不一致窗口。
 * ============================================================
 */
