/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：84-02
 * 课名：寻仓路由与库存分配
 * ------------------------------------------------------------
 * 知识点：
 *   - **寻仓 = 给每个 SKU 选一个发货仓**：**约束是库存、温层、可达区域**，**目标是时效快 + 拆单少**，**两个目标常常打架，必须有明确的打分公式**。
 *   - **候选过滤先于打分**：**温层不符、区域不可达、一件都出不了的仓先剔除**，**剩下的才进入打分**——**过滤错了，打分再准也白搭**。
 *   - **大促的真正瓶颈是仓的「日产能」而不是库存**：**库存够、出库件数不够，一样要拆单外放**；**产能是「件数」口径，与库存分开记账**。
 *   - **逐单实时寻仓是「先到先得」**：**先来的单占满产能，后来的单被迫拆单**，**谁被拆看运气**；**改成短窗口批量寻仓 + 优先级（会员、临近超时单优先），拆单才拆得公平**。
 *   - **缺货要降级而不是报错**：**拆单补货、等齐整发、预售、跨仓调拨是四档降级**，**每档的时效与运费都要能算给用户看**。
 *   - 易错点：打分公式把时效权重调太高导致处处拆单；产能按「库存件数」而不是「出库件数」计量；缺货直接把订单挂起没人管；候选过滤漏了温层把生鲜发成常温。
 * ============================================================
 */

package com.heima.ch84;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class WarehouseRouting {
    record Warehouse(String id, String name, int slaHours, int dailyCapacity,
                     Set<String> tempZones, Map<String, Integer> stock) {
    }

    record Item(String sku, int qty) {
    }

    record Po(String id, String level, List<Item> items) {
        int units() {
            int n = 0;
            for (Item it : items) {
                n += it.qty();
            }
            return n;
        }
    }

    // 分配结果：哪个 SKU 从哪个仓出几件
    record Assign(String sku, int qty, String warehouseId, int slaHours) {
    }

    static final String NORMAL = "常温";

    public static void main(String[] args) {
        Map<String, Integer> eastStock = new LinkedHashMap<>();
        eastStock.put("X", 8);
        eastStock.put("Y", 6);
        eastStock.put("Z", 8);
        Map<String, Integer> southStock = new LinkedHashMap<>();
        southStock.put("X", 8);
        southStock.put("Y", 0);
        southStock.put("Z", 8);
        Map<String, Integer> northStock = new LinkedHashMap<>();
        northStock.put("X", 0);
        northStock.put("Y", 8);
        northStock.put("Z", 0);
        Map<String, Integer> coldStock = new LinkedHashMap<>();
        coldStock.put("F", 5);

        List<Warehouse> warehouses = new ArrayList<>();
        warehouses.add(new Warehouse("E", "华东仓", 24, 6, Set.of(NORMAL), eastStock));
        warehouses.add(new Warehouse("S", "华南仓", 48, 8, Set.of(NORMAL), southStock));
        warehouses.add(new Warehouse("N", "华北仓", 36, 8, Set.of(NORMAL), northStock));
        warehouses.add(new Warehouse("C", "上海冷链仓", 24, 4, Set.of("冷链"), coldStock));

        Po o1 = new Po("O1", "普通会员", List.of(new Item("X", 4), new Item("Y", 2)));
        Po o2 = new Po("O2", "金牌会员", List.of(new Item("X", 2), new Item("Y", 3)));

        System.out.println("【1. 仓网络：时效 / 日产能 / 温层 / 库存】");
        for (Warehouse w : warehouses) {
            StringBuilder stock = new StringBuilder();
            for (Map.Entry<String, Integer> e : w.stock().entrySet()) {
                if (stock.length() > 0) {
                    stock.append(", ");
                }
                stock.append(e.getKey()).append(":").append(e.getValue());
            }
            System.out.printf("  %-7s %-6s 时效 %2dh  产能 %d 件/天  温层 %-4s  库存 %s%n",
                    w.id(), w.name(), w.slaHours(), w.dailyCapacity(),
                    String.join("/", w.tempZones()), stock);
        }
        System.out.printf("  订单 O1（%s）：X 4 + Y 2 = %d 件；订单 O2（%s）：X 2 + Y 3 = %d 件%n",
                o1.level(), o1.units(), o2.level(), o2.units());

        System.out.println();
        System.out.println("【2. 候选过滤（对 O1）】");
        for (Warehouse w : warehouses) {
            if (!w.tempZones().contains(NORMAL)) {
                System.out.printf("  %-7s 剔除：温层不符（%s），常温件不能走冷链仓%n",
                        w.id(), String.join("/", w.tempZones()));
                continue;
            }
            boolean any = false;
            boolean full = true;
            for (Item it : o1.items()) {
                int have = w.stock().getOrDefault(it.sku(), 0);
                any |= have > 0;
                full &= have >= it.qty();
            }
            if (!any) {
                System.out.printf("  %-7s 剔除：一件都出不了（缺 %s）%n", w.id(), skuNames(o1));
            } else if (full) {
                System.out.printf("  %-7s 入选：可全量满足，时效 %dh%n", w.id(), w.slaHours());
            } else {
                System.out.printf("  %-7s 入选：只能拆单满足，时效 %dh%n", w.id(), w.slaHours());
            }
        }

        System.out.println();
        System.out.println("【3. 打分选仓：score = 100 - 时效 +（全量满足 +30）】");
        for (Warehouse w : warehouses) {
            if (!w.tempZones().contains(NORMAL)) {
                continue;
            }
            boolean full = true;
            int cap = w.dailyCapacity();
            for (Item it : o1.items()) {
                full &= w.stock().getOrDefault(it.sku(), 0) >= it.qty();
                cap -= it.qty();
            }
            boolean capOk = cap >= 0;
            int score = 100 - w.slaHours() + (full && capOk ? 30 : 0);
            System.out.printf("  %-7s 时效分 %3d  全量满足 %s  产能足够 %s  ->  得分 %3d%n",
                    w.id(), 100 - w.slaHours(),
                    full ? "是" : "否", capOk ? "是" : "否", score);
        }
        System.out.println("  华东仓得分最高：单仓出全量、时效最短——这是没有竞争时的正确答案。");

        System.out.println();
        System.out.println("【4. 产能竞争：华东仓日产能只有 6 件，两个订单谁先寻仓谁占满】");
        Map<String, List<Assign>> planA = allocateSequential(List.of(o1, o2), warehouses);
        System.out.println("  顺序 A：O1 先寻仓");
        printPlan(planA, o1, o2);
        Map<String, List<Assign>> planB = allocateSequential(List.of(o2, o1), warehouses);
        System.out.println("  顺序 B：O2 先寻仓");
        printPlan(planB, o1, o2);
        System.out.println("  同样两个订单，仅仅换寻仓顺序，「金牌会员 O2」从 1 包变 2 包（或反过来）；");
        System.out.println("  逐单实时寻仓的先到先得让谁被拆看运气——真实系统用短窗口批量寻仓 + 会员/临超时单优先。");

        System.out.println();
        System.out.println("【5. 缺货降级：用户要 Z 12 件，华东 8 + 华南 8】");
        System.out.println("  方案一（拆单即时发）：华东出 8 件（24h），华南出 4 件（48h）");
        System.out.println("    -> 用户分两个包裹收，最慢的件 48h 到，运费多出一单");
        System.out.println("  方案二（等补货整单发）：等华东 3 天后补货，再一包 24h 发出");
        System.out.println("    -> 用户等 72h + 24h = 96h 才收齐，但只付一次运费");
        System.out.println("  缺货永远有代价：要么拆单多付运费，要么整单多等三天——降级档位必须能算给用户看，不能默默挂单。");
    }

    static String skuNames(Po o) {
        StringBuilder sb = new StringBuilder();
        for (Item it : o.items()) {
            if (sb.length() > 0) {
                sb.append("+");
            }
            sb.append(it.sku());
        }
        return sb.toString();
    }

    static void printPlan(Map<String, List<Assign>> plan, Po o1, Po o2) {
        for (Po o : List.of(o1, o2)) {
            List<Assign> assigns = plan.get(o.id());
            StringBuilder sb = new StringBuilder();
            int packs = 0;
            String lastWh = null;
            int worstSla = 0;
            for (Assign a : assigns) {
                if (sb.length() > 0) {
                    sb.append(" + ");
                }
                sb.append(a.sku()).append("x").append(a.qty()).append("@").append(a.warehouseId());
                if (!a.warehouseId().equals(lastWh)) {
                    packs++;
                    lastWh = a.warehouseId();
                }
                worstSla = Math.max(worstSla, a.slaHours());
            }
            System.out.printf("    %s（%s）：%s  -> %d 个包裹，最慢时效 %dh%n",
                    o.id(), o.level(), sb, packs, worstSla);
        }
    }

    // 逐单寻仓：先试「单仓全量」，不行就按 SKU 整行分配到最优仓
    // 产能（dailyCapacity）按出库件数扣减，与库存分开记账
    static Map<String, List<Assign>> allocateSequential(List<Po> orders, List<Warehouse> warehouses) {
        Map<String, Integer> capacityLeft = new LinkedHashMap<>();
        Map<String, Map<String, Integer>> stockLeft = new LinkedHashMap<>();
        for (Warehouse w : warehouses) {
            capacityLeft.put(w.id(), w.dailyCapacity());
            stockLeft.put(w.id(), new LinkedHashMap<>(w.stock()));
        }
        Map<String, List<Assign>> result = new LinkedHashMap<>();
        for (Po o : orders) {
            List<Assign> plan = new ArrayList<>();
            // 先找「能单仓全量」的仓里得分最高的
            String bestFull = null;
            int bestScore = Integer.MIN_VALUE;
            for (Warehouse w : warehouses) {
                if (!w.tempZones().contains(NORMAL)) {
                    continue;
                }
                boolean full = true;
                for (Item it : o.items()) {
                    full &= stockLeft.get(w.id()).getOrDefault(it.sku(), 0) >= it.qty();
                }
                if (!full || capacityLeft.get(w.id()) < o.units()) {
                    continue;
                }
                int score = 100 - w.slaHours() + 30;
                if (score > bestScore) {
                    bestScore = score;
                    bestFull = w.id();
                }
            }
            if (bestFull != null) {
                for (Item it : o.items()) {
                    plan.add(new Assign(it.sku(), it.qty(), bestFull, slaOf(warehouses, bestFull)));
                    stockLeft.get(bestFull).merge(it.sku(), -it.qty(), Integer::sum);
                }
                capacityLeft.merge(bestFull, -o.units(), Integer::sum);
            } else {
                // 拆单：每个 SKU 整行分配到「有货且有产能」的最优仓
                for (Item it : o.items()) {
                    String pick = null;
                    int score = Integer.MIN_VALUE;
                    for (Warehouse w : warehouses) {
                        if (!w.tempZones().contains(NORMAL)) {
                            continue;
                        }
                        if (stockLeft.get(w.id()).getOrDefault(it.sku(), 0) < it.qty()
                                || capacityLeft.get(w.id()) < it.qty()) {
                            continue;
                        }
                        int s = 100 - w.slaHours();
                        if (s > score) {
                            score = s;
                            pick = w.id();
                        }
                    }
                    if (pick != null) {
                        plan.add(new Assign(it.sku(), it.qty(), pick, slaOf(warehouses, pick)));
                        stockLeft.get(pick).merge(it.sku(), -it.qty(), Integer::sum);
                        capacityLeft.merge(pick, -it.qty(), Integer::sum);
                    }
                }
            }
            result.put(o.id(), plan);
        }
        return result;
    }

    static int slaOf(List<Warehouse> warehouses, String id) {
        for (Warehouse w : warehouses) {
            if (w.id().equals(id)) {
                return w.slaHours();
            }
        }
        return Integer.MAX_VALUE;
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把华东仓日产能从 6 改成 10，验证两个订单都能华东单仓出，总包裹从 4 变 2。
 * 2. 给打分加「调拨成本」维度：跨仓调一件加 3 元成本，说明在什么库存分布下「拆单+就近」会输给「调拨+整单」。
 * 3. 思考题：寻仓窗口 100ms 聚合了一批订单一起算，窗口内的分配顺序还要不要看支付时间？写出你的优先级公式并说明权重怎么定。
 * ============================================================
 */
