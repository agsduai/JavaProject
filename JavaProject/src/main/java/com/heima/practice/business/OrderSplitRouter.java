/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 84-01
 * 课名：订单拆单与运费计算
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】按多仓库存对订单拆单：优先整单满足，否则按可用量拆分，输出子单、仓库与运费；运费按首重 + 续重计算，并说明拆单对用户运费的影响。
 *   - 【考核点】寻仓与拆分、库存扣减顺序、运费公式、拆单后果说明
 *   - 【易错点】先拆后校验库存；同一 SKU 被拆到多仓导致重复运费；库存不足不提示
 *   - 【提示】按仓库逐个分配，分配完再生成子单；运费 = 首重价 + max(0, 件数 - 首重件数) × 续重价
 * ============================================================
 */

package com.heima.practice.business;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class OrderSplitRouter {
    record EntSku(String code, int qty) {
    }

    record EntWarehouse(String name, Map<String, Integer> stock) {
    }

    static long freight(int itemCount) {
        long firstWeightFee = 800;
        long extraPerItem = 200;
        return firstWeightFee + Math.max(0, itemCount - 3) * extraPerItem;
    }

    public static void main(String[] args) {
        List<EntSku> order = List.of(new EntSku("SKU-1", 3), new EntSku("SKU-2", 2), new EntSku("SKU-3", 1));
        List<EntWarehouse> warehouses = List.of(
                new EntWarehouse("WH-北京", Map.of("SKU-1", 2, "SKU-2", 2)),
                new EntWarehouse("WH-上海", Map.of("SKU-1", 2, "SKU-3", 1)));

        Map<String, Map<String, Integer>> split = new LinkedHashMap<>();
        Map<String, Integer> shortage = new LinkedHashMap<>();
        for (EntSku sku : order) {
            int remain = sku.qty();
            for (EntWarehouse warehouse : warehouses) {
                if (remain <= 0) {
                    break;
                }
                int available = warehouse.stock().getOrDefault(sku.code(), 0);
                int take = Math.min(available, remain);
                if (take > 0) {
                    split.computeIfAbsent(warehouse.name(), k -> new LinkedHashMap<>())
                            .merge(sku.code(), take, Integer::sum);
                    remain -= take;
                }
            }
            if (remain > 0) {
                shortage.put(sku.code(), remain);
            }
        }

        System.out.println("拆单结果：");
        long totalFreight = 0;
        for (Map.Entry<String, Map<String, Integer>> e : split.entrySet()) {
            int items = 0;
            for (int qty : e.getValue().values()) {
                items += qty;
            }
            long fee = freight(items);
            totalFreight += fee;
            System.out.println("  " + e.getKey() + " 商品 " + e.getValue() + "，件数 " + items + "，运费 " + fee + " 分");
        }
        System.out.println("缺货：" + shortage);
        System.out.println("总运费：" + totalFreight + " 分（拆成 2 单会重复收首重，用户运费变高）");
        System.out.println("优化：优先整单满足的仓库；拆单时合并运费或对用户补贴首重");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给寻仓加“优先整单满足”：先找能一单满足全部 SKU 的仓库，找不到再拆，统计拆单率的变化。
 * 2. 实现“运费合并”：同一订单拆成多单时只收一次首重，输出调整后的总运费与平台承担的成本。
 * 3. 挑战：加入“仓库优先级”（距离/成本/时效），比较按库存优先与按成本优先的拆单方案差异。
 * ============================================================
 */
