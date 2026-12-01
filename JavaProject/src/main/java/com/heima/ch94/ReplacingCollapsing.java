/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：94-09
 * 课名：变更与删除：Replacing/Collapsing 合并树
 * ------------------------------------------------------------
 * 知识点：
 *   - **列存不做行级改写**：UPDATE/DELETE 是 **mutation**——后台把受影响的 part 整体重写、异步生效；一次改 1 行 = 重写一段 10 万行的列文件（77 章 B+ 树原地改页对比强烈）——设计上要**用追加 + 合并树语义替代改写**。
 *   - **ReplacingMergeTree**：同主键多版本并存（version 列决胜负），后台合并时只留最大版本；但合并是异步的——**查询时可能读到多版本**，必须查询层按 (key, max(version)) 去重（或 FINAL，读时合并）——「最终一致读」的兜底要自己写。
 *   - **GMV 翻倍事故**：订单改价 5 次留 5 个版本，忘去重的 sum 把同一笔订单算 5 遍——这是 ReplacingMergeTree 最经典的线上事故，去重必须落在查询模板里而不是「记得的时候」。
 *   - **CollapsingMergeTree**：带 Sign 列（+1 建 / −1 撤），合并时正负对消——状态类数据（库存/余额/在线状态）的经典解；查询 `SUM(sign * value)` 取净值，对消前的中间态也要能算对。
 *   - **两本账守恒**：写入流水账（+1/−1 逐笔）与状态账（净值）必须对平：`count(+1) - count(-1) == 状态行数` 且每笔 −1 都能找到来源 +1——84/85/86 章三本账纪律在列存里的同款实现，对账函数是兜底闸门。
 *   - **删除的正确姿势**：按分区 DROP 是元数据操作（O(1)）；行级 DELETE 走 mutation 重写——**删除量大先想分区设计**（94-04 的分区在这里二次兑现）。
 *   - 易错点：ReplacingMergeTree 查询忘去重（GMV 翻倍）；Collapsing 的 −1 无来源 +1（对账挂起、状态为负）；mutation 当常规手段天天跑（写放大 + 合并风暴）。
 * ============================================================
 */

package com.heima.ch94;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ReplacingCollapsing {
    /** ReplacingMergeTree：同主键多版本 */
    record OrderVer(String orderId, int version, int amount) {
    }

    /** CollapsingMergeTree：Sign 流水 */
    record SignRow(String key, int sign, int value) {
    }

    public static void main(String[] args) {
        System.out.println("【ReplacingMergeTree：订单 o1 改价 5 次】");
        List<OrderVer> part = new ArrayList<>();
        String[] states = {"下单 100", "改价 90", "改价 80", "优惠 75", "改价 68"};
        int[] amounts = {100, 90, 80, 75, 68};
        for (int v = 1; v <= 5; v++) {
            part.add(new OrderVer("o1", v, amounts[v - 1]));
        }
        System.out.println("  原始查询（未去重）：" + part.size() + " 行 -> ");
        int badGmv = 0;
        for (OrderVer o : part) {
            badGmv += o.amount();
            System.out.println("    v" + o.version() + " amount=" + o.amount() + "（" + states[o.version() - 1] + "）");
        }
        System.out.println("  事故口径 sum(amount)=" + badGmv + " —— 同一笔订单算了 " + part.size() + " 遍（GMV 翻倍事故）");

        Map<String, OrderVer> dedup = new HashMap<>();
        for (OrderVer o : part) {
            OrderVer cur = dedup.get(o.orderId());
            if (cur == null || o.version() > cur.version()) {
                dedup.put(o.orderId(), o); // 查询层按 (key, max(version)) 去重
            }
        }
        OrderVer finalRow = dedup.get("o1");
        System.out.println("  正确口径（key, max(version) 去重）=" + dedup.size() + " 行，amount="
                + finalRow.amount() + "（FINAL 语义等价：读时合并）");

        System.out.println("【CollapsingMergeTree：库存流水】");
        List<SignRow> ledger = new ArrayList<>();
        ledger.add(new SignRow("sku1", 1, 100)); // 入库 100
        ledger.add(new SignRow("sku1", 1, 50));  // 入库 50
        ledger.add(new SignRow("sku1", -1, 100)); // 退货冲正 100
        ledger.add(new SignRow("sku2", -1, 80)); // 异常：无来源的 -1（漏撤）
        Map<String, long[]> net = new HashMap<>(); // key -> [sumSign, sumSignValue]
        for (SignRow r : ledger) {
            long[] st = net.computeIfAbsent(r.key(), k -> new long[2]);
            st[0] += r.sign();
            st[1] += r.sign() * r.value();
        }
        for (Map.Entry<String, long[]> e : net.entrySet()) {
            long stateRows = e.getValue()[0];
            long stateValue = e.getValue()[1];
            boolean ok = stateRows > 0; // 对账：count(+1) - count(-1) 必须 >= 0
            System.out.println("  " + e.getKey() + "：状态行=" + stateRows + "，净值=" + stateValue
                    + (ok ? "（对账通过）" : "（对账失败：count(+)-count(-)<0，存在漏撤或重放！）"));
        }
        System.out.println("  sku1 净值 = 100 + 50 - 100 = 50，流水账与状态账守恒；sku2 被 -1 打穿被对账函数抓住。");

        System.out.println("【mutation 的写放大】");
        int partRows = 10_000;
        int[] columnData = new int[partRows];
        for (int i = 0; i < partRows; i++) {
            columnData[i] = i;
        }
        // 改 1 行：列存 mutation 重写整个 part
        int rewritten = 0;
        int[] copy = new int[partRows];
        for (int i = 0; i < partRows; i++) {
            copy[i] = (i == 5000) ? -1 : columnData[i];
            rewritten++;
        }
        int btreeRows = 100; // B+ 树原地改 1 页（16KB 约 100 行）
        System.out.println("  改 1 行：列存重写 " + rewritten + " 行（整个 part），B+ 树原地改 ~" + btreeRows
                + " 行（1 页）——写放大 " + (rewritten / btreeRows) + " 倍");
        System.out.println("  工程结论：状态流转用 Sign/Version 追加， mutation 留给低频运维并走审批。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 实现「FINAL 读时合并」与「后台合并完成后再查」两条路径，对 5 版本订单各算一次 GMV，对比两条路径的扫描行数，并写一条「什么时候必须 FINAL」的规则。
 * 2. 用 CollapsingMergeTree 实现库存流水：入库/出库/盘点冲正全部成对写入；故意丢一笔 −1 让对账函数报错，再实现「从流水重建状态账」的修复程序（85 章盘点差异单同思路）。
 * 3. 思考题：为什么改一行会毁掉整段压缩（改 1 行 → 解压整块 → 重压整块）？从字典与游程编码的块内依赖角度说明，并推导「mutation 频率上限」该怎么估。
 * ============================================================
 */

