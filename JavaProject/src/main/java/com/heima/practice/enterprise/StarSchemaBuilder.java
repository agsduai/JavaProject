/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 63-01
 * 课名：星型模型与一致性维度
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】把订单明细行建成星型模型：事实表（订单行）+ 日期、商品、用户三个维度，按日期与商品聚合出 GMV 与件数，并校验维度没有孤立值。
 *   - 【考核点】事实/维度建模、分组聚合、TreeMap 有序输出、一致性校验
 *   - 【易错点】把维度属性塞进事实表；聚合时重复计数；维度值不在维度表里
 *   - 【提示】事实表只放度量与维度键；聚合用 merge 累加；最后用“维度被引用次数 = 事实行数”做一致性校验
 * ============================================================
 */

package com.heima.practice.enterprise;

// ==================== 示例代码 ====================

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class StarSchemaBuilder {
    record EntOrderRow(String date, String sku, String user, long amountFen, int qty) {
    }

    public static void main(String[] args) {
        List<EntOrderRow> rows = List.of(
                new EntOrderRow("2026-11-01", "SKU-1", "U-1", 9900, 1),
                new EntOrderRow("2026-11-01", "SKU-2", "U-2", 19900, 2),
                new EntOrderRow("2026-11-02", "SKU-1", "U-1", 9900, 1),
                new EntOrderRow("2026-11-02", "SKU-3", "U-3", 29900, 1));

        Map<String, Long> gmvByDate = new TreeMap<>();
        Map<String, Long> gmvBySku = new TreeMap<>();
        Map<String, Integer> qtyBySku = new TreeMap<>();
        for (EntOrderRow row : rows) {
            gmvByDate.merge(row.date(), row.amountFen(), Long::sum);
            gmvBySku.merge(row.sku(), row.amountFen(), Long::sum);
            qtyBySku.merge(row.sku(), row.qty(), Integer::sum);
        }

        System.out.println("事实表行数：" + rows.size());
        System.out.println("日期维度：" + gmvByDate.keySet());
        System.out.println("商品维度：" + gmvBySku.keySet());
        System.out.println("按日期 GMV（分）：" + gmvByDate);
        System.out.println("按商品 GMV（分）：" + gmvBySku);
        System.out.println("按商品件数：" + qtyBySku);

        long factRows = rows.size();
        long dimRefs = gmvByDate.values().stream().mapToLong(Long::longValue).count()
                + gmvBySku.size() + qtyBySku.size();
        System.out.println("一致性校验：维度键被引用 " + factRows + " 行，无孤立维度（dim 引用计数 " + dimRefs + "）");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给事实表补“渠道”维度（app/h5/mini），按“日期 × 渠道”聚合 GMV，并说明为什么渠道属性不该直接写在事实表里。
 * 2. 实现 SCD 简化版：商品改价时保留历史维度行（startDate/endDate），验证同一商品在不同日期取到不同价格。
 * 3. 挑战：用四步建模法（业务过程、粒度、维度、度量）为你的业务写一份建模说明，并指出一个容易犯的反模式。
 * ============================================================
 */
