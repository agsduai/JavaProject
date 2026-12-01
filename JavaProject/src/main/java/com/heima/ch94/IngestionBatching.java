/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：94-10
 * 课名：批量导入与 CDC 数据链路
 * ------------------------------------------------------------
 * 知识点：
 *   - **ClickHouse 害怕小 INSERT**：每次 INSERT 生成一个 part，后台合并追不上就抛 too many parts 拒写——**每秒 ≤1 次、每批 ≥1 万行**是官方推荐；攒批把 10 万次单条 INSERT 变 10 次万行批。
 *   - **part 账是导入的生死账**：part 生成率 vs 合并率——单条 ×1 万/s ≫ 合并上限，必炸；万行批 ×10/s = 10 part/s，四路合并一路就压得住。**导入吞吐的上限由 part 数决定，不是网卡**。
 *   - **CDC 链路四步**：业务库 binlog（28 章 MQ / 78 章事件驱动）→ Kafka 分区缓冲 → 消费端按 (表, 分区) 攒批 → 万行批 INSERT；**逐条转发是反模式**：上游 10 万 TPS 直接打死列存。
 *   - **幂等重跑**：同批次带批次号，Replacing 语义或「已导入集合」去重——Kafka 的 at-least-once（62 章 Offset 三语义）必然重放，导入必须当幂等流水设计；重放后行数守恒、聚合对平，才算导入成功。
 *   - **导入校验三步**：行数守恒（源 N = 去重后 N）、对平校验（导入后聚合 vs 源库聚合，91 章预聚合对平同款）、抽样核对字段——**导入是可对账的流水，不是跑完就完**。
 *   - **冷热分层与 TTL**：热数据（7 天）SSD、冷数据落 HDD/对象存储，TTL 到期整 part 淘汰几乎零成本（46 章数据分层呼应）；分区按天设计让 TTL 与 DROP 都落在整目录上。
 *   - 易错点：微服务逐条 INSERT（part 风暴）；CDC 单条转发；重试不带幂等键（数据翻倍）；分区过细 + 小批次 = part 数爆炸的乘法效应。
 * ============================================================
 */

package com.heima.ch94;

// ==================== 示例代码 ====================

import java.util.HashSet;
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
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 实现「异步攒批缓冲区」：容量与时间双阈值（满 1 万行或满 1 秒 flush），灌 5 万条模拟消息，统计两种阈值各触发几次、每批实际行数分布。
 * 2. 设计导入断点续传：批次号递增 + 「已导入批次」持久化，模拟第 7 批失败后进程重启重跑，验证最终行数守恒且源 sum 与载入 sum 对平。
 * 3. 思考题：为什么 Kafka 允许逐条写而 ClickHouse 要求万行批？从「段文件追加成本」与「part 合并成本」的差异推演，并给一条「什么数据适合先落 Kafka 再攒批入列存」的判断。
 * ============================================================
 */

