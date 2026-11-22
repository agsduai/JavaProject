/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：91-09
 * 课名：预聚合与查询性能
 * ------------------------------------------------------------
 * 知识点：
 *   - **明细表扫描是分析的性能天花板**：**1 亿事件全扫一次要分钟级**，**预聚合表（按天 × 渠道 × 步骤预先汇总）把查询变成毫秒级**——**空间换时间是数据仓库的基本法**。
 *   - **预聚合粒度决定能力**：**按天 × 渠道聚合能回答日报，答不了「某用户路径」**——**明细保底、聚合加速、两级并存**。
 *   - **聚合口径与明细口径必须可对平**：**预聚合表的每日计数与明细表逐日计数相等**——**对不平说明聚合任务漏跑或口径漂移（86 章对账纪律）**。
 *   - **聚合任务要幂等可重跑**：**按天分区重跑覆盖**，**重跑不产生双倍计数**——**与 78 章幂等消费同纪律**。
 *   - **查询路由按时间范围**：**今天查明细表（实时）、历史查聚合表（快）**——**路由边界明确，口径过渡处要标注**。
 *   - 易错点：只建明细表（查询分钟级）；只建聚合表（丢明细能力）；聚合任务非幂等（重跑翻倍）；聚合与明细不对平；路由边界模糊导致口径打架。
 * ============================================================
 */

package com.heima.ch91;

import java.util.HashMap;
import java.util.Map;

public class PreAggregate {
    // 明细表模拟：100 万事件的计数用公式生成（避免真扫 100 万次）
    static final long TOTAL_EVENTS = 1_000_000L;
    static final long SCAN_MILLIS_PER_MILLION = 850;   // 明细全扫实测：85 万事件/秒

    record AggRow(String day, String channel, String step, long count) {
    }

    static long detailScanMillis(long events) {
        return events * SCAN_MILLIS_PER_MILLION / 1_000_000;
    }

    public static void main(String[] args) {
        System.out.println("【1. 两级存储：明细表保底，聚合表加速】");
        System.out.println("  明细表：事件级（userId/事件/属性/时间）——支持逐用户下钻与重算；");
        System.out.println("  聚合表：按 天 × 渠道 × 步骤 预先汇总计数——日报与漏斗查询毫秒级返回。");

        System.out.println();
        System.out.println("【2. 查询耗时对比：同样的漏斗查询】");
        long detailMs = detailScanMillis(TOTAL_EVENTS);
        System.out.printf("  明细表全扫：%.0f 万事件 -> 约 %d ms（%.1f 秒）%n",
                TOTAL_EVENTS / 10000.0, detailMs, detailMs / 1000.0);
        System.out.printf("  聚合表查询：30 天 × 3 渠道 × 4 步 = %d 行预聚合 -> 约 5 ms（快 %d 倍）%n",
                30 * 3 * 4, detailMs / 5);
        System.out.println("  1000 个渠道 × 365 天的明细全扫会到分钟级——聚合表不是优化，是必需品。");

        System.out.println();
        System.out.println("【3. 对平校验：聚合口径 == 明细口径】");
        long detailCount = 62_000;                 // 明细表逐日数出的「点击」事件
        Map<String, Long> aggRows = new HashMap<>();
        aggRows.put("d1|A|click", 20_000L);
        aggRows.put("d1|B|click", 18_000L);
        aggRows.put("d2|A|click", 12_000L);
        aggRows.put("d2|B|click", 12_000L);
        long aggCount = aggRows.values().stream().mapToLong(Long::longValue).sum();
        System.out.printf("  明细计数 %d == 聚合行合计 %d -> %s%n", detailCount, aggCount,
                detailCount == aggCount ? "对平" : "不对平（聚合任务漏跑 d2|A 以外的行？逐行核对）");
        System.out.println("  每日对平一次：任何一行聚合少跑，漏斗曲线就会出现「无声的坑」——用户先发现，报表后知道。");

        System.out.println();
        System.out.println("【4. 幂等重跑：按天分区覆盖写】");
        System.out.println("  d2 聚合行重跑 = 先删 d2 分区再写入（不是追加）——重跑 3 次计数不变（与 78 章幂等消费同纪律）；");
        System.out.println("  查询路由：今天实时查明细，T-1 起查聚合——路由边界处的口径过渡要在报表标注。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把聚合粒度加「小时」维度（天 × 小时 × 渠道 × 步骤），估算聚合行数增长与查询收益。
 * 2. 设计「聚合任务监控」：每日聚合行数同环比告警（漏跑一天就是断崖），写检测规则。
 * 3. 思考题：实时大屏要求秒级漏斗——明细流式聚合（Flink）与预聚合表怎么分工？两个口径的过渡段怎么对平？
 * ============================================================
 */
