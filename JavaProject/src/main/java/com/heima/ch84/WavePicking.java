/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：84-03
 * 课名：波次生成与拣货路径
 * ------------------------------------------------------------
 * 知识点：
 *   - **波次 = 把一个时间窗内的一批订单聚成一张拣货单**：**一次进巷道把 N 单的货都拣出来**，**省的是「进巷道的次数」与「重复到位的次数」，不是「拣货的件数」**。
 *   - **仓库布局在拣货模型里是「一维走廊」**：**按库位走行位号排序遍历就是最优路径**，**一趟往返的距离只由最远的库位决定**——**排序比寻路算法重要**。
 *   - **合并拣货的收益来自「位次去重」**：**同一 SKU 被多个订单买，只在库位停一次**，**收益上限 = 重复到位的次数**。
 *   - **拣货车容量是硬约束**：**件数超了必须拆成多张拣货单，步行距离近似翻倍**；**容量大一倍波次大一倍，但错拣率也涨——容量是权衡出来的，不是越大越好**。
 *   - **波次不是纯优化**：**承运商截单时间先于一切**，**临截单的单进「紧急波」先拣先出，哪怕路径更长**。
 *   - 易错点：按订单创建时间而不是库位顺序生成拣货单；波次窗口定成固定 30 分钟不看截单时间；容量按「订单数」而不是「件数」算；合并拣货后忘了按订单拆分复核，错拣率飙升。
 * ============================================================
 */

package com.heima.ch84;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

public class WavePicking {
    // 库位：编码 + 沿主通道的走行位号（米）。位号由「区域-货架」决定，层号不影响走行
    record Slot(String code, int pos) {
    }

    record Order(String id, List<String> skus, String carrierCutoff) {
    }

    record PickingWave(String name, List<Order> orders, TreeSet<Integer> positions) {
        int distance() {
            // 一维走廊：一趟往返，距离只由最远的位号决定
            return positions.isEmpty() ? 0 : 2 * positions.last();
        }

        int units() {
            int n = 0;
            for (Order o : orders) {
                n += o.skus().size();
            }
            return n;
        }
    }

    public static void main(String[] args) {
        Map<String, Slot> slots = new LinkedHashMap<>();
        slots.put("SKU-01", new Slot("A-01-03", 2));
        slots.put("SKU-02", new Slot("A-02-01", 5));
        slots.put("SKU-03", new Slot("A-03-02", 8));
        slots.put("SKU-04", new Slot("B-01-01", 11));
        slots.put("SKU-05", new Slot("B-02-02", 14));
        slots.put("SKU-06", new Slot("B-03-01", 17));
        slots.put("SKU-07", new Slot("C-01-03", 20));

        List<Order> orders = new ArrayList<>();
        orders.add(new Order("O1", List.of("SKU-01", "SKU-03"), "18:00"));
        orders.add(new Order("O2", List.of("SKU-02"), "18:00"));
        orders.add(new Order("O3", List.of("SKU-03", "SKU-05"), "18:00"));
        orders.add(new Order("O4", List.of("SKU-04", "SKU-06"), "16:00"));
        orders.add(new Order("O5", List.of("SKU-07"), "18:00"));
        orders.add(new Order("O6", List.of("SKU-02", "SKU-05"), "18:00"));

        System.out.println("【1. 订单、SKU 与库位（走行位号沿主通道递增）】");
        for (Order o : orders) {
            StringBuilder sb = new StringBuilder();
            for (String sku : o.skus()) {
                if (sb.length() > 0) {
                    sb.append(", ");
                }
                Slot s = slots.get(sku);
                sb.append(sku).append("@").append(s.code()).append("(位").append(s.pos()).append(")");
            }
            System.out.printf("  %-3s %s  承运商截单 %s%n", o.id(), sb, o.carrierCutoff());
        }

        System.out.println();
        System.out.println("【2. 一单一拣：每张订单单独进走廊一个来回】");
        int totalDistance = 0;
        int totalVisits = 0;
        for (Order o : orders) {
            int maxPos = 0;
            for (String sku : o.skus()) {
                maxPos = Math.max(maxPos, slots.get(sku).pos());
            }
            int d = 2 * maxPos;
            totalDistance += d;
            totalVisits += o.skus().size();
            System.out.printf("  %-3s 最远位 %2d m -> 往返 %2d m%n", o.id(), maxPos, d);
        }
        System.out.printf("  合计步行 %d m，到位 %d 次（SKU-03/02/05 各被重复走进一次）%n",
                totalDistance, totalVisits);

        System.out.println();
        System.out.println("【3. 合并波次：六个订单一张拣货单走一趟】");
        TreeSet<Integer> union = new TreeSet<>();
        for (Order o : orders) {
            for (String sku : o.skus()) {
                union.add(slots.get(sku).pos());
            }
        }
        int waveDistance = 2 * union.last();
        System.out.println("  走行序列（按位号排序）：" + union);
        System.out.printf("  一趟往返 %d m（最远位 %d），到位 %d 次（位次去重后）%n",
                waveDistance, union.last(), union.size());
        System.out.printf("  节省步行 %d m（%.1f%%），到位从 %d 次降到 %d 次%n",
                totalDistance - waveDistance,
                (totalDistance - waveDistance) * 100.0 / totalDistance,
                totalVisits, union.size());
        System.out.println("  收益来自位次去重：SKU-03 被 O1/O3 各买一次，拣货员只在 A-03-02 停一次。");

        System.out.println();
        System.out.println("【4. 拣货车容量 12 格：加入 O7（全部 7 种 SKU 共 7 件）后必须拆波】");
        Order o7 = new Order("O7", List.of("SKU-01", "SKU-02", "SKU-03", "SKU-04",
                "SKU-05", "SKU-06", "SKU-07"), "18:00");
        List<Order> all = new ArrayList<>(orders);
        all.add(o7);
        int capacity = 12;
        List<PickingWave> waves = packWaves(all, slots, capacity);
        int packedDistance = 0;
        for (PickingWave w : waves) {
            System.out.printf("  %s：订单 %s，共 %d 件，走行 %d m%n",
                    w.name(), orderIds(w), w.units(), w.distance());
            packedDistance += w.distance();
        }
        System.out.printf("  17 件 > 12 格 -> 拆成 %d 张拣货单，合计步行 %d m（比单张 %d m 多 %.0f%%）%n",
                waves.size(), packedDistance, waveDistance,
                (packedDistance - waveDistance) * 100.0 / waveDistance);
        System.out.println("  容量是硬约束：想少走路就把车做大，但车大转弯慢、错拣率高——容量是权衡，不是越大越好。");

        System.out.println();
        System.out.println("【5. 截单优先于路径：16:00 截单的 O4 进紧急波】");
        System.out.println("  波次窗口 15:30 截波；O4 承运商 16:00 截单，剩下 30 分钟不够走常规波");
        List<Order> urgent = new ArrayList<>();
        List<Order> regular = new ArrayList<>();
        for (Order o : all) {
            if (o.carrierCutoff().compareTo("17:00") < 0) {
                urgent.add(o);
            } else {
                regular.add(o);
            }
        }
        int urgentPlus = 0;
        for (List<Order> group : List.of(urgent, regular)) {
            TreeSet<Integer> pos = new TreeSet<>();
            int units = 0;
            for (Order o : group) {
                for (String sku : o.skus()) {
                    pos.add(slots.get(sku).pos());
                    units++;
                }
            }
            String name = group == urgent ? "紧急波" : "常规波";
            PickingWave w = new PickingWave(name, group, pos);
            urgentPlus += w.distance();
            System.out.printf("  %s：%s，%d 件，走行 %d m -> %s%n",
                    name, orderIds(w), units, w.distance(),
                    group == urgent ? "先拣先出库" : "紧急波之后正常出");
        }
        System.out.printf("  拆紧急波的总步行 %d m，比合并一趟 %d m 贵 %d m；%n",
                urgentPlus, waveDistance, urgentPlus - waveDistance);
        System.out.println("  但错过 16:00 截单意味着这单要么违约赔付、要么改次日发——时效优先于步行优化。");
    }

    static String orderIds(PickingWave w) {
        StringBuilder sb = new StringBuilder();
        for (Order o : w.orders()) {
            if (sb.length() > 0) {
                sb.append("+");
            }
            sb.append(o.id());
        }
        return sb.toString();
    }

    // 装波：按订单累积件数，超过容量就开新波；波内路径按位号排序
    static List<PickingWave> packWaves(List<Order> orders, Map<String, Slot> slots, int capacity) {
        List<PickingWave> out = new ArrayList<>();
        List<Order> current = new ArrayList<>();
        TreeSet<Integer> currentPos = new TreeSet<>();
        int units = 0;
        for (Order o : orders) {
            if (units + o.skus().size() > capacity && !current.isEmpty()) {
                out.add(new PickingWave("波次-" + (out.size() + 1), current, currentPos));
                current = new ArrayList<>();
                currentPos = new TreeSet<>();
                units = 0;
            }
            current.add(o);
            for (String sku : o.skus()) {
                currentPos.add(slots.get(sku).pos());
            }
            units += o.skus().size();
        }
        if (!current.isEmpty()) {
            out.add(new PickingWave("波次-" + (out.size() + 1), current, currentPos));
        }
        return out;
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把拣货车容量改成 8，验证 17 件要拆 3 张拣货单，并算出三张单的合计步行距离。
 * 2. 新增 SKU-08 库位 C-02-01（位 23），重算合并波次的走行序列，说明为什么「新增库位只会加长不会打乱」。
 * 3. 思考题：波次窗口越大拣货越省步，但出库越晚；窗口长度和承运商截单时间是什么关系？怎么定一个不迟到的窗口？
 * ============================================================
 */
