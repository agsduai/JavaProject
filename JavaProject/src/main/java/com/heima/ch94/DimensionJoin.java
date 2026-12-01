/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：94-07
 * 课名：JOIN 与维度建模落地
 * ------------------------------------------------------------
 * 知识点：
 *   - **OLAP JOIN 与 OLTP 形状相反**：OLTP 是点查驱动的索引嵌套循环（77 章 CBO 选路）；OLAP 是「大事实表 × 小维表」——ClickHouse 默认 **hash join：右表整表进内存建哈希表，左表流式探测**，右表大小决定内存。
 *   - **宽表优先，JOIN 兜底**：63 章星型模型落地到列存的现实做法——事实表直接冗余常用维度列（city/category 快照），高频查询零 JOIN；只有长尾属性（商品详情、用户档案）才 JOIN 维表——**能不 JOIN 就不 JOIN** 是社区第一建议。
 *   - **大维表用字典表**：用户维 1 亿行进不了哈希表——把 JOIN 改写成 `dictGet('user_dict', 'name', user_id)` 逐行点查（本质是 92 章宽表带缓存的点查）；**选择率低（挑出几百行）时字典胜，选择率高（整表关联）时 hash join 胜**——按选择率选路。
 *   - **先 WHERE 后 JOIN**：谓词下推把事实表先用 94-04 的裁剪筛小，再探测维表——JOIN 前扫描量差一个数量级，执行顺序就是性能。
 *   - **数据倾斜**：热点 item 占一半行数，哈希表单键退化为链——按倾斜键拆查询再 UNION（62 章 Kafka 分区倾斜、59-08 数据倾斜加盐两阶段聚合同一处方）。
 *   - 易错点：把亿行维表当右表（构建阶段内存爆炸）；JOIN 完再 WHERE（扫描全做白工）；跨分片分布式 JOIN 把维表广播到每个分片（网络放大 N 倍，94-08 的广播账）。
 * ============================================================
 */

package com.heima.ch94;

// ==================== 示例代码 ====================

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public class DimensionJoin {
    /** 商品维：1000 行小维表 */
    static int[] dimPrice;
    static String[] dimCategory;
    /** 事实：20 万条订单事件 */
    static int[] fItem, fAmount;
    static int factRows;
    static long SINK; // 基准结果消费口，防死代码消除（80-02）

    public static void main(String[] args) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        int dimRows = 1000;
        dimPrice = new int[dimRows];
        dimCategory = new String[dimRows];
        for (int i = 0; i < dimRows; i++) {
            dimPrice[i] = 10 + rnd.nextInt(3000);
            dimCategory[i] = "cat_" + (i % 20);
        }
        factRows = 200_000;
        fItem = new int[factRows];
        fAmount = new int[factRows];
        for (int i = 0; i < factRows; i++) {
            // 热点倾斜：item 42 占一半（与 94-07 知识点「占一半」一致，练习 2 再升到 90%）
            fItem[i] = rnd.nextInt(2) == 0 ? 42 : rnd.nextInt(dimRows);
            fAmount[i] = 1 + rnd.nextInt(5);
        }

        System.out.println("【负载 A：全量 JOIN（事实 20 万 x 维表 1000）】");
        long st = System.nanoTime();
        Map<Integer, Integer> build = new HashMap<>(); // 右表进内存
        for (int i = 0; i < dimRows; i++) {
            build.put(i, dimPrice[i]);
        }
        long buildCost = System.nanoTime() - st;
        st = System.nanoTime();
        long gmv = 0;
        int probes = 0;
        for (int i = 0; i < factRows; i++) {
            Integer price = build.get(fItem[i]); // 流式探测
            probes++;
            gmv += (long) price * fAmount[i];
        }
        long probeNs = System.nanoTime() - st;
        System.out.println("  hash join：右表构建 " + dimRows + " 条(" + buildCost / 1000
                + " us) + 探测 " + probes + " 次(" + probeNs / 1000 + " us)，GMV=" + gmv);
        System.out.println("  宽表对照：如果 item 价与类目已冗余进事实列，这 20 万次探测 = 0 次");

        System.out.println("【负载 B：2 个长尾商品关联类目（避开热点 item 42）】");
        Set<Integer> picked = Set.of(7, 900);
        // 写法 1：先 JOIN 后过滤 —— 每行都要探测维表哈希表
        for (int i = 0; i < 3; i++) { // 预热，防 JIT 偏差
            for (int j = 0; j < factRows; j++) {
                SINK += build.get(fItem[j]);
            }
        }
        st = System.nanoTime();
        int probesNaive = 0, hitNaive = 0;
        for (int i = 0; i < factRows; i++) {
            Integer price = build.get(fItem[i]); // 先 JOIN：20 万次哈希探测全做
            probesNaive++;
            if (picked.contains(fItem[i])) {
                hitNaive++;
                SINK += price;
            }
        }
        long naiveNs = System.nanoTime() - st;
        // 写法 2：谓词下推 —— 先按事实列筛出候选行，只对命中行探测
        boolean[] wanted = new boolean[dimRows];
        for (int p : picked) {
            wanted[p] = true;
        }
        st = System.nanoTime();
        int probePush = 0;
        for (int i = 0; i < factRows; i++) {
            if (wanted[fItem[i]]) { // 单列谓词，数组下标直查
                probePush++; // 只有命中行才需要维表属性
            }
        }
        long pushNs = System.nanoTime() - st;
        System.out.printf("  JOIN 后过滤：探测 %d 次，命中行 %d（选择率 %.2f%%），耗时 %,d us%n",
                probesNaive, hitNaive, 100.0 * hitNaive / factRows, naiveNs / 1000);
        System.out.printf("  谓词下推：扫描 20 万(单列) + 探测仅 %d 次，耗时 %,d us%n", probePush, pushNs / 1000);
        System.out.println("  探测次数差 " + String.format("%.0f 倍", (double) probesNaive / probePush)
                + "——执行顺序（先 WHERE 后 JOIN）直接决定探测量");

        System.out.println("【字典点查 vs hash join：按选择率选路】");
        System.out.println("  选择率 " + String.format("%.2f%%", 100.0 * hitNaive / factRows)
                + "：dictGet 式只需 2 个维表条目 + " + probePush
                + " 次点查；hash join 要全量构建 " + dimRows + " 条哈希表");
        System.out.println("  选择率 100%：hash join 构建一次 + " + probes + " 次探测；"
                + "字典式要 " + factRows + " 次随机点查（缓存不友好）");
        System.out.println("  结论：小维表整表关联用 hash join；低选择率点查用字典；都不如宽表冗余。");

        System.out.println("【快照口径：63 章的下单价冗余】");
        System.out.println("  事实表存「下单时价格」快照列：GMV 口径稳定；JOIN 商品维现价 = "
                + "改价后历史订单 GMV 集体漂移（83 章价格链路同款教训）");
        System.out.println("  SINK=" + SINK + "（结果已消费，防死代码消除）");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 实现「分桶 JOIN」：把事实表与维表各按 item_id % 16 分桶，逐桶构建+探测，对比整表 JOIN 的哈希表峰值条数与总耗时，说明什么时候值得分桶。
 * 2. 构造倾斜分布（一个 item 占 90%），分别用「整表 JOIN」与「热点键拆出单独算 + 长尾 UNION」两种方案跑，对比耗时并解释为什么热点键要让哈希表「单开一路」。
 * 3. 思考题：为什么 ClickHouse 社区坚持「能宽表就不 JOIN」？从分布式广播、内存峰值、失败重试三个角度各写一条理由，并给「必须 JOIN」的场景保留清单。
 * ============================================================
 */

