/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：85-09
 * 课名：调拨与库存平衡
 * ------------------------------------------------------------
 * 知识点：
 *   - **调拨是仓间的「库存再平衡」**：**A 仓缺货时，先看兄弟仓有没有富余**，**调拨比采购快 5 天，比断货便宜一个量级**。
 *   - **可调量 = 实物 − 安全库存**：**调出仓自己的安全库存不能被掏空**，**掏空了 A 补上了 B 又断**——**调拨是把缺口搬家，不是消灭缺口**。
 *   - **单仓够就不拼单**：**两个仓各调一半意味着两段在途、两次收货、两份运费**，**除非单仓可调量不足，否则选单仓**。
 *   - **调拨在途占用调出仓账本**：**B 出库那一刻实物 −115**，**A 要等收货才 +115**——**在途的 115 件不进任何一仓的可售，85-01 的恒等式靠「调拨在途」这个格子守恒**。
 *   - **调拨与采购是互补不是替代**：**调拨解决「今天缺」**，**采购解决「长期不够」**；**连续多期靠调拨续命，说明采购计划（85-05）算错了**。
 *   - 易错点：调出量不看调出仓安全库存；调拨在途不计入任何账（两头都对不上）；拼单调拨不看收货成本；调拨价与采购价混为一谈（调拨是内部转移不是采购）。
 * ============================================================
 */

package com.heima.ch85;

import java.util.List;

public class StockTransfer {
    record Warehouse(String id, String name, long physical, long reserved, long safety) {
        long available() {
            return physical - reserved;
        }

        long giveable() {
            return physical - safety;
        }
    }

    public static void main(String[] args) {
        Warehouse a = new Warehouse("A", "北京仓", 17, 12, 60);
        Warehouse b = new Warehouse("B", "上海仓", 200, 0, 60);
        Warehouse c = new Warehouse("C", "广州仓", 80, 0, 50);
        long target = 120;                            // A 仓目标水位
        long gap = target - a.available();

        System.out.println("【1. 三仓现状：A 仓已经缺货】");
        for (Warehouse w : List.of(a, b, c)) {
            System.out.printf("  %s %-5s 实物 %4d  预占 %2d  可售 %4d  安全库存 %3d  可调出 %4d%n",
                    w.id(), w.name(), w.physical(), w.reserved(), w.available(),
                    w.safety(), w.giveable());
        }
        System.out.printf("  A 仓目标水位 %d 件，可售只有 %d 件 -> 缺口 %d 件%n",
                target, a.available(), gap);

        System.out.println();
        System.out.println("【2. 候选调出仓：可调量必须守住调出仓自己的安全库存】");
        System.out.printf("  B 仓可调 %d 件（200 - 60），%s%n", b.giveable(),
                b.giveable() >= gap ? "单仓够补缺口" : "不够");
        System.out.printf("  C 仓可调 %d 件（80 - 50），%s%n", c.giveable(),
                c.giveable() >= gap ? "单仓够补缺口" : "单仓不够，拼单要多一段在途与一次收货");
        System.out.println("  决策：选 B 单仓调拨——单仓够就不拼单，两段在途两份运费得不偿失。");

        System.out.println();
        System.out.println("【3. 调拨决策与校验】");
        long move = Math.min(gap, b.giveable());
        long bAfter = b.physical() - move;
        System.out.printf("  调拨量 = min(缺口 %d, B 可调 %d) = %d 件，B -> A%n", gap, b.giveable(), move);
        System.out.printf("  校验：B 调后 %d 件 >= 安全库存 %d -> %s%n", bAfter, b.safety(),
                bAfter >= b.safety() ? "通过（B 不会因此断货）" : "不通过，缺口只是搬了家");
        System.out.printf("  调拨单 TR-20261123-01：%d 件，运费 %d × 3.00 = %.2f 元，预计 2 天到%n",
                move, move, move * 3.0);

        System.out.println();
        System.out.println("【4. 两仓账本联动：在途的货不属于任何一仓的可售】");
        System.out.printf("  B 仓出库：实物 %d -> %d，可售 %d -> %d（出库即扣）%n",
                b.physical(), bAfter, b.available(), bAfter);
        System.out.printf("  A 仓收货前：实物仍 %d，可售仍 %d，调拨在途 + %d 件（在途占用，不可卖）%n",
                a.physical(), a.available(), move);
        long aAfter = a.physical() + move;
        long aAvailAfter = aAfter - a.reserved();
        System.out.printf("  A 仓收货后：实物 %d -> %d，可售 %d -> %d（达到水位 %d？%s）%n",
                a.physical(), aAfter, a.available(), aAvailAfter, target,
                aAvailAfter == target ? "正好" : "差 " + (target - aAvailAfter) + " 件");
        System.out.println("  全程 115 件在「B 实物 -> 调拨在途 -> A 实物」三个格子里流动，总量守恒。");

        System.out.println();
        System.out.println("【5. 调拨 vs 采购：时效与钱的对比】");
        long daily = 40;
        long grossPerUnit = 5;
        long transferDays = 2;
        long purchaseDays = 7;
        long lostWithout = (purchaseDays - transferDays) * daily - a.available();
        System.out.printf("  调拨：%d 天到货，运费 %.2f 元%n", transferDays, move * 3.0);
        System.out.printf("  采购：%d 天到货，且 MOQ 500 件起步（会把 A 压成库存）%n", purchaseDays);
        System.out.printf("  若只等采购：第 3~7 天缺口 %d 件 × 毛利 %d 元 = %d 元销售损失，外加客诉%n",
                lostWithout, grossPerUnit, lostWithout * grossPerUnit);
        System.out.printf("  对比：调拨 %.2f 元 vs 缺货损失 %d 元 -> 调拨划算 %.1f 倍%n",
                move * 3.0, lostWithout * grossPerUnit, lostWithout * grossPerUnit / (move * 3.0));
        System.out.println("  但调拨治标：如果 A 仓连续三期都要靠调拨续命，说明 85-05 的采购计划对该仓的分配错了。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把 B 仓实物改成 140，重算可调量与决策，验证 B 单仓不够时会落到「B+C 拼单」，并算出拼单比单仓多花多少运费。
 * 2. 给 A 仓加「预占 40 件」，重算缺口与收货后可售，说明预占为什么必须先从可售里扣。
 * 3. 思考题：调拨运费 3 元/件 vs 采购 MOQ 折扣省 0.5 元/件——什么时候宁可采购不调拨？给出你的判断公式。
 * ============================================================
 */
