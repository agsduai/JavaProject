/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：85-01
 * 课名：供应链全景与两本库存账
 * ------------------------------------------------------------
 * 知识点：
 *   - **库存有两本账，职责不同**：**实物账（WMS）记「仓库里真实有多少」**，**销售账（库存中心）记「还能卖多少」**——**可售 = 实物 − 预占 − 出库在途占用**，**混用任何一本都会出错**。
 *   - **预占是「已卖未发」**：**下单即预占、发货转出库、超时释放**，**预占不占实物但占可售**——**不扣可售就是超卖，扣了实物就是账实错位**。
 *   - **出库在途占用常被漏掉**：**调拨出库 / 退供出库的货已经离开可售池但还没离开仓库**，**只减预占不减占用，可售会虚高**。
 *   - **盘点差异必须有差异单**：**账面 100、盘点 97，差的 3 件要走「差异单 → 审批 → 报损/报溢」**，**直接改数会让两本账永远对不上**。
 *   - **供应链补货是库存的「进」**：**预测 → 安全库存 → 补货点 → 采购 → 在途 → 收货 → 调拨**，**这一章按这条链讲**，**与第 84 章「货怎么出去」正好互补**。
 *   - 易错点：把可售直接当实物卖（超卖）；预占扣了可售又扣了实物（双重扣减）；调拨在途不占可售；盘点差异直接改账不走过账；两本账没有定期对账。
 *   - 关联：承接第84章 履约、第34章 数据结构进阶、第59章 离线计算；为第86章 账务、第90章 多币种铺路。
 * ============================================================
 */

package com.heima.ch85;

import java.util.ArrayList;
import java.util.List;

public class InventoryLedger {
    // 一条 SKU 的两本账：实物账来自 WMS，预占/占用来自交易侧
    record Stock(String sku, String name, long physical, long reserved, long outboundHold) {
        long available() {
            return physical - reserved - outboundHold;
        }
    }

    static String delta(long v) {
        return v >= 0 ? "+" + v : String.valueOf(v);
    }

    public static void main(String[] args) {
        System.out.println("【1. 供应链全景：库存中心的「可售」是怎么算出来的】");
        System.out.println("  补货链路：需求预测 -> 安全库存 -> 补货点 -> 采购单 -> 在途 -> 收货质检 -> 上架");
        System.out.println("  履约链路：下单预占 -> 寻仓 -> 波次拣货 -> 出库 -> 干线 -> 派送签收（第 84 章）");
        System.out.println("  本章讲「货怎么补进来」，第 84 章讲「货怎么出去」，两条链在同一套库存账上交汇。");

        Stock milk = new Stock("D01", "冷鲜牛乳", 100, 12, 5);
        System.out.println();
        System.out.println("【2. 可售 = 实物 - 预占 - 出库在途占用（SKU-D01 冷鲜牛乳）】");
        System.out.printf("  WMS 实物账 %d 件%n", milk.physical());
        System.out.printf("  交易预占（已卖未发）%d 件%n", milk.reserved());
        System.out.printf("  出库在途占用（调拨已出库未收货）%d 件%n", milk.outboundHold());
        System.out.printf("  可售 = %d - %d - %d = %d 件%n",
                milk.physical(), milk.reserved(), milk.outboundHold(), milk.available());

        System.out.println();
        System.out.println("【3. 接单与发货：两本账怎么联动】");
        System.out.printf("  再接 %d 件新订单：预占 %d -> %d，可售 %d -> %d，实物不变 %d%n",
                milk.available(), milk.reserved(),
                milk.reserved() + milk.available(), milk.available(), 0, milk.physical());
        long reservedAfter = milk.reserved() + milk.available();
        System.out.printf("  仓内发货 %d 件：实物 %d -> %d，预占 %d -> %d（预占转出库，实物才动）%n",
                reservedAfter, milk.physical(), milk.physical() - reservedAfter,
                reservedAfter, 0L);
        System.out.println("  接单只动「预占」，发货才动「实物」——两本账各动各的，任何一步跨账就是错。");

        System.out.println();
        System.out.println("【4. 错误口径复现：用错账本就是超卖】");
        System.out.printf("  口径一（拿实物当可售）：实物 %d 件全卖 -> 已预占的 %d 件被二次卖出，超卖 %d 件%n",
                milk.physical(), milk.reserved(), milk.reserved());
        System.out.printf("  口径二（只减预占忘了占用）：%d - %d = %d 件可售 -> 调拨在途的 %d 件被再次卖出，超卖 %d 件%n",
                milk.physical(), milk.reserved(), milk.physical() - milk.reserved(),
                milk.outboundHold(), milk.outboundHold());
        System.out.printf("  正确口径：%d 件 -> 多算的 %d + %d = %d 件全部堵住%n",
                milk.available(),
                milk.physical() - milk.available() - milk.outboundHold(),
                milk.outboundHold(), milk.physical() - milk.available());

        System.out.println();
        System.out.println("【5. 盘点差异：必须有差异单，不能直接改数】");
        long counted = 97;
        long diff = counted - milk.physical();
        System.out.printf("  账面实物 %d 件，盘点 %d 件，差异 %s 件（盘亏）%n",
                milk.physical(), counted, delta(diff));
        System.out.println("  流程：差异单 -> 审批 -> 报损入账 -> 实物账修正 -> 可售联动");
        Stock afterCount = new Stock(milk.sku(), milk.name(), counted,
                milk.reserved(), milk.outboundHold());
        System.out.printf("  修正后：实物 %d，可售 %d - %d - %d = %d 件（比修正前少了 %d 件可售）%n",
                afterCount.physical(), afterCount.physical(), afterCount.reserved(),
                afterCount.outboundHold(), afterCount.available(),
                milk.available() - afterCount.available());
        System.out.println("  直接把可售改掉而不走差异单，月底实物账与销售账永远对不平。");

        System.out.println();
        System.out.println("【6. 多 SKU 汇总对账：可售合计 = 实物合计 - 预占合计 - 占用合计】");
        List<Stock> stocks = List.of(
                new Stock("D01", "冷鲜牛乳", counted, 12, 5),
                new Stock("D02", "常温酸奶", 240, 30, 0),
                new Stock("D03", "保温杯", 58, 20, 12));
        long sumPhysical = 0;
        long sumReserved = 0;
        long sumHold = 0;
        long sumAvailable = 0;
        for (Stock s : stocks) {
            sumPhysical += s.physical();
            sumReserved += s.reserved();
            sumHold += s.outboundHold();
            sumAvailable += s.available();
            System.out.printf("  %-4s %-6s 实物 %4d  预占 %3d  占用 %2d  可售 %4d%n",
                    s.sku(), s.name(), s.physical(), s.reserved(), s.outboundHold(), s.available());
        }
        System.out.printf("  合计  实物 %d  预占 %d  占用 %d  可售 %d%n",
                sumPhysical, sumReserved, sumHold, sumAvailable);
        System.out.printf("  校验：%d - %d - %d = %d -> %s%n", sumPhysical, sumReserved, sumHold,
                sumPhysical - sumReserved - sumHold,
                sumAvailable == sumPhysical - sumReserved - sumHold ? "守恒" : "不守恒");
        System.out.println("  这条恒等式就是库存中心每天的「开场对账」：任何一行对不上，先查差异单再查同步。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给 D03 保温杯补一笔「退供出库」占用 8 件，重算可售与合计校验，说明退供占用和调拨占用为什么记在同一格。
 * 2. 把盘点差异改成盘盈 +5（账面 100、盘点 105），走一遍差异单流程，说明报溢与报损在审批链上的区别。
 * 3. 思考题：预占 12 件里有 2 件是「超时未支付」该释放的单，释放时两本账各怎么动？如果不释放会占住什么？
 * ============================================================
 */
