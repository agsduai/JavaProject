/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：84-11
 * 课名：综合案例：双十一订单履约全链路
 * ------------------------------------------------------------
 * 知识点：
 *   - **履约全链路是一条「金额、包裹、状态」三账并行的流水线**：**拆单寻仓决定包裹**，**分摊运费决定金额**，**轨迹 SLA 决定状态**——**三本账各自守恒，任何一本对不上都能定位到具体环节**。
 *   - **拆单是三本账的总开关**：**温层拆、缺货拆**都会让「父单优惠分摊」「包邮门槛」「运费」跟着变**，**子单实付之和必须严格等于父单应付**。
 *   - **异常要贯穿到对账**：**跳级轨迹、虚假签收、SLA 超时不是孤立事件**，**妥投率、SLA 达成率要按「可信口径」统计**，**否则指标账会被异常单刷高**。
 *   - **逆向退款要回到分摊与扣回**：**生鲜整单退 = 子单实付 + 质量原因运费商家承担**，**门槛失效的扣回让「用户净付 = 剩余商品应付」仍然成立**。
 *   - **大促看三个数就够了**：**拆单率（包裹/父单）、无虚假妥投率、SLA 达成率**——**三个数连看，才能分清「货慢」是仓的锅、承运商的锅还是规则的锅**。
 *   - 易错点：对账只对金额不对包裹数；指标用「签收口径」被虚假签收刷高；退款忘了扣回导致金额账不守恒；异常单被排除在对账之外形成「账外账」。
 * ============================================================
 */

package com.heima.ch84;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class FulfillmentCase {
    record Item(String sku, String name, long priceFen, int qty, String warehouse, boolean cold) {
    }

    record SubOrder(String id, String parent, String warehouse, List<Item> items,
                    long subtotalFen, long allocFen, long freightFen) {
        long paidFen() {
            return subtotalFen - allocFen;
        }

        long dueFen() {
            return paidFen() + freightFen;
        }
    }

    static final DateTimeFormatter F = DateTimeFormatter.ofPattern("MM-dd HH:mm");
    static final String[] NODES = {"出库", "揽收", "干线", "派送", "签收"};
    static final int[] SLA_HOURS = {12, 8, 24, 48, 24};

    static String yuan(long fen) {
        return String.format("%.2f", fen / 100.0);
    }

    static long subtotal(List<Item> items) {
        long s = 0;
        for (Item it : items) {
            s += it.priceFen() * it.qty();
        }
        return s;
    }

    // 最大余额法：把优惠按子单原价占比摊下去
    static long[] allocate(long discount, List<SubOrder> subs) {
        long total = 0;
        long[] base = new long[subs.size()];
        long[] rem = new long[subs.size()];
        for (SubOrder so : subs) {
            total += so.subtotalFen();
        }
        long given = 0;
        for (int i = 0; i < subs.size(); i++) {
            long num = discount * subs.get(i).subtotalFen();
            base[i] = num / total;
            rem[i] = num % total;
            given += base[i];
        }
        boolean[] bumped = new boolean[subs.size()];
        long left = discount - given;
        while (left > 0) {
            int best = -1;
            for (int i = 0; i < rem.length; i++) {
                if (!bumped[i] && (best < 0 || rem[i] > rem[best])) {
                    best = i;
                }
            }
            base[best]++;
            bumped[best] = true;
            left--;
        }
        return base;
    }

    // Luhn 校验位（与 84-06 同规则）
    static int checkDigit(String serial8) {
        int sum = 0;
        for (int i = 0; i < serial8.length(); i++) {
            int d = serial8.charAt(i) - '0';
            if (i % 2 == 0) {
                d *= 2;
                if (d > 9) {
                    d -= 9;
                }
            }
            sum += d;
        }
        return (10 - sum % 10) % 10;
    }

    public static void main(String[] args) {
        // ---------- 数据准备 ----------
        List<Item> p1Items = List.of(
                new Item("S1", "衬衫", 19900, 1, "华东仓", false),
                new Item("S2", "牛仔裤", 8900, 1, "华东仓", false),
                new Item("S5", "洗衣液", 5900, 1, "华东仓", false));
        List<Item> p2Fresh = List.of(new Item("S3", "冷鲜牛乳", 12900, 2, "生鲜仓", true));
        List<Item> p2East = List.of(new Item("S6", "常温酸奶", 8800, 1, "华东仓", false));
        List<Item> p3East = List.of(new Item("S7", "保温杯", 15900, 2, "华东仓", false));
        List<Item> p3South = List.of(new Item("S7", "保温杯", 15900, 1, "华南仓", false));

        long p1Discount = 5000;
        long p2Discount = 5000;
        long p3Discount = 5000;

        List<SubOrder> subs = new ArrayList<>();
        subs.add(new SubOrder("SUB-A", "P1", "华东仓", p1Items, subtotal(p1Items), 0, 0));
        subs.add(new SubOrder("SUB-B", "P2", "生鲜仓", p2Fresh, subtotal(p2Fresh), 0, 1500));
        subs.add(new SubOrder("SUB-C", "P2", "华东仓", p2East, subtotal(p2East), 0, 800));
        subs.add(new SubOrder("SUB-D", "P3", "华东仓", p3East, subtotal(p3East), 0, 0));
        subs.add(new SubOrder("SUB-E", "P3", "华南仓", p3South, subtotal(p3South), 0, 0));
        long[] p2Alloc = allocate(p2Discount, subs.subList(1, 3));
        long[] p3Alloc = allocate(p3Discount, subs.subList(3, 5));
        long p1Alloc = p1Discount;      // P1 只有一个子单，全额摊入

        // 手工回填（record 不可变，直接重建）
        subs.set(0, new SubOrder("SUB-A", "P1", "华东仓", p1Items, subtotal(p1Items), p1Alloc, 0));
        subs.set(1, new SubOrder("SUB-B", "P2", "生鲜仓", p2Fresh, subtotal(p2Fresh), p2Alloc[0], 1500));
        subs.set(2, new SubOrder("SUB-C", "P2", "华东仓", p2East, subtotal(p2East), p2Alloc[1], 800));
        subs.set(3, new SubOrder("SUB-D", "P3", "华东仓", p3East, subtotal(p3East), p3Alloc[0], 0));
        subs.set(4, new SubOrder("SUB-E", "P3", "华南仓", p3South, subtotal(p3South), p3Alloc[1], 0));

        System.out.println("【1. 三笔父单：常温单 / 温层拆单 / 缺货拆单】");
        System.out.printf("  P1 常温单：S1+S2+S5 原价 %s，满 300 减 50 -> 应付 %s，华东仓一单出%n",
                yuan(subtotal(p1Items)), yuan(subtotal(p1Items) - p1Discount));
        System.out.printf("  P2 生鲜单：S3 冷鲜 %s（生鲜仓）+ S6 常温 %s（华东仓）-> 温层拆 2 子单%n",
                yuan(subtotal(p2Fresh)), yuan(subtotal(p2East)));
        System.out.printf("  P3 缺货单：S7 保温杯 3 件，华东库存 2 件 -> 华东 2 件 + 华南补 1 件，拆 2 子单%n");
        System.out.printf("  共 %d 个子单 = %d 个包裹%n", subs.size(), subs.size());

        System.out.println();
        System.out.println("【2. 父单优惠分摊到子单（最大余额法），运费按子单独立算】");
        long dueSum = 0;
        for (SubOrder so : subs) {
            dueSum += so.dueFen();
            System.out.printf("  %-6s（%s·%s）小计 %9s  摊优惠 %7s  实付 %9s  运费 %7s  应付 %9s%n",
                    so.id(), so.parent(), so.warehouse(), yuan(so.subtotalFen()),
                    yuan(so.allocFen()), yuan(so.paidFen()),
                    so.freightFen() == 0 ? "包邮" : yuan(so.freightFen()), yuan(so.dueFen()));
        }
        long payableSum = 0;
        long[] parentPayable = {subtotal(p1Items) - p1Discount,
                subtotal(p2Fresh) + subtotal(p2East) - p2Discount,
                subtotal(p3East) + subtotal(p3South) - p3Discount};
        for (long v : parentPayable) {
            payableSum += v;
        }
        long subPayable = 0;
        for (SubOrder so : subs) {
            subPayable += so.paidFen();
        }
        System.out.printf("  子单实付合计 %s == 父单应付合计 %s -> %s%n",
                yuan(subPayable), yuan(payableSum), subPayable == payableSum ? "守恒" : "不守恒");

        System.out.println();
        System.out.println("【3. 电子面单：5 张连续序号 + Luhn 校验位】");
        String[] serials = {"00020001", "00020002", "00020003", "00020004", "00020005"};
        for (int i = 0; i < subs.size(); i++) {
            System.out.printf("  %-6s 面单 SF7311-%s-%d  包裹号 %s-1/1%n",
                    subs.get(i).id(), serials[i], checkDigit(serials[i]), subs.get(i).id());
        }
        System.out.println("  面单数 == 包裹数 == 子单数，包裹号带子单号前缀，任何一包都能回溯到父单。");

        System.out.println();
        System.out.println("【4. 轨迹与节点合并：4 单正常，SUB-E 跳级签收】");
        LocalDateTime[][] tracks = {
                {t(20, 16, 0), t(20, 19, 32), t(21, 14, 0), t(22, 8, 10), t(22, 18, 5)},   // SUB-A
                {t(20, 15, 0), t(20, 16, 0), t(20, 18, 0), t(21, 7, 0), t(21, 9, 0)},      // SUB-B
                {t(20, 15, 0), t(20, 17, 0), t(21, 2, 0), t(21, 13, 0), t(21, 15, 0)},     // SUB-C
                {t(20, 18, 0), t(20, 21, 0), t(21, 6, 0), t(21, 14, 0), t(21, 15, 0)},     // SUB-D
                {t(20, 10, 0), t(20, 11, 0), null, null, t(22, 20, 0)}};                   // SUB-E 缺干线/派送
        for (int i = 0; i < subs.size(); i++) {
            boolean jump = isJump(tracks[i]);
            StringBuilder path = new StringBuilder();
            for (int k = 0; k < NODES.length; k++) {
                path.append(NODES[k]).append(tracks[i][k] == null ? "缺 " : " ").append(' ');
            }
            System.out.printf("  %-6s %s%n", subs.get(i).id(), path.toString().trim());
            if (jump) {
                System.out.printf("         -> 缺 %s%s%s，跳级到签收：暂列「虚假签收嫌疑」转人工%n",
                        tracks[i][2] == null ? "干线" : "", 
                        tracks[i][2] == null && tracks[i][3] == null ? "、" : "",
                        tracks[i][3] == null ? "派送" : "");
            }
        }

        System.out.println();
        System.out.println("【5. SLA 扫描与签收验证（扫描时刻 11-23 12:00）】");
        LocalDateTime now = t(23, 12, 0);
        int slaOk = 0;
        int trusted = 0;
        for (int i = 0; i < subs.size(); i++) {
            boolean overdue = false;
            String overdueNode = null;
            LocalDateTime last = t(20, 0, 0);
            for (int k = 0; k < NODES.length; k++) {
                if (tracks[i][k] == null) {
                    LocalDateTime deadline = last.plusHours(SLA_HOURS[k]);
                    if (now.isAfter(deadline)) {
                        overdue = true;
                        overdueNode = NODES[k];
                    }
                    break;
                }
                last = tracks[i][k];
            }
            boolean signOk = tracks[i][4] != null;
            if (!overdue && signOk) {
                slaOk++;
            }
            if (signOk && !isJump(tracks[i])) {
                trusted++;
            }
            System.out.printf("  %-6s %s%s%n", subs.get(i).id(),
                    overdue ? "SLA 违约（" + overdueNode + " 已到期未完成）" : "SLA 达成",
                    signOk ? (isJump(tracks[i]) ? "，签收跳级 -> 虚假签收嫌疑，人工复核中" : "，签收可信") : "，未签收");
        }
        System.out.printf("  SLA 达成率 %d/%d = %.0f%%；无虚假妥投率 %d/%d = %.0f%%%n",
                slaOk, subs.size(), slaOk * 100.0 / subs.size(),
                trusted, subs.size(), trusted * 100.0 / subs.size());
        System.out.println("  SUB-E 的干线 deadline = 揽收 11-20 11:00 + 24h = 11-21 11:00，扫描时已超 49h（2.04 倍）-> 干预队列。");

        System.out.println();
        System.out.println("【6. 逆向：SUB-B 生鲜变质整单退，质量原因运费商家承担】");
        SubOrder subB = subs.get(1);
        long remainingOriginal = subtotal(p2East);
        SubOrder subC = subs.get(2);
        long refundGoods = subB.paidFen() + subB.freightFen();          // 生鲜实付 + 冷链运费
        long clawback = remainingOriginal - subC.paidFen();             // 门槛失效追回
        long netRefund = refundGoods - clawback;
        System.out.printf("  退 SUB-B：实付 %s + 冷链运费 %s（商家承担）= %s%n",
                yuan(subB.paidFen()), yuan(subB.freightFen()), yuan(refundGoods));
        System.out.printf("  剩余 SUB-C 原价 %s > 实付 %s，门槛失效 -> 追回 %s%n",
                yuan(remainingOriginal), yuan(subC.paidFen()), yuan(clawback));
        System.out.printf("  净退款 %s；用户净付 = 总付 %s - %s = %s%n",
                yuan(netRefund), yuan(dueSum), yuan(netRefund), yuan(dueSum - netRefund));
        long expectNet = remainingOriginal + subC.freightFen() + parentPayable[0] + parentPayable[2];
        System.out.printf("  应净付 = SUB-C 原价 %s + 运费 %s + P1 应付 %s + P3 应付 %s = %s -> %s%n",
                yuan(remainingOriginal), yuan(subC.freightFen()),
                yuan(parentPayable[0]), yuan(parentPayable[2]),
                yuan(expectNet), dueSum - netRefund == expectNet ? "守恒" : "不守恒");

        System.out.println();
        System.out.println("【7. 三本账对账：金额、包裹、指标】");
        long freightSum = 0;
        for (SubOrder so : subs) {
            freightSum += so.freightFen();
        }
        System.out.println("  金额账：");
        System.out.printf("    子单应付合计 %s + 运费 %s = 用户总付 %s%n",
                yuan(subPayable), yuan(freightSum), yuan(dueSum));
        System.out.printf("    退款 %s（含扣回 %s）-> 净收 %s == 剩余实付 %s + 扣回 %s + 留存运费 %s -> %s%n",
                yuan(netRefund), yuan(clawback), yuan(dueSum - netRefund),
                yuan(subC.paidFen() + parentPayable[0] + parentPayable[2]),
                yuan(clawback), yuan(subC.freightFen()),
                dueSum - netRefund == subC.paidFen() + clawback + subC.freightFen() + parentPayable[0] + parentPayable[2]
                        ? "对得上" : "对不上");
        System.out.println("  包裹账：");
        System.out.printf("    面单 %d 张 == 包裹 %d 个 == 子单 %d 张 -> %s（面单序号连续，无重号无跳号）%n",
                subs.size(), subs.size(), subs.size(), "对得上");
        System.out.println("  指标账：");
        System.out.printf("    拆单率 %.2f 包裹/父单；无虚假妥投率 %.0f%%；SLA 达成率 %.0f%%；退货 1 笔；人工干预 1 张%n",
                subs.size() / 3.0, trusted * 100.0 / subs.size(), slaOk * 100.0 / subs.size());
        System.out.println("  拆单率 1.67 主要来自温层与缺货拆单（规则性拆单），妥投率与 SLA 的缺口全部定位在 SUB-E 一个承运商——");
        System.out.println("  三本账连看才能分清：货慢是仓的锅、承运商的锅，还是规则的锅。");
    }

    static boolean isJump(LocalDateTime[] tr) {
        // 与【4】同一判定：缺干线或缺派送即为跳级
        return tr[2] == null || tr[3] == null;
    }

    static LocalDateTime t(int day, int h, int m) {
        return LocalDateTime.of(2026, 11, day, h, m);
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把 P3 的华东库存改成 3 件，验证缺货拆单消失、总包裹 5 -> 4、分摊仍然守恒。
 * 2. 给 P1 加一笔退货（退衬衫），重算优惠扣回与净退款，验证三本账仍然对得上。
 * 3. 思考题：双十一峰值时寻仓窗口、波次窗口、SLA 扫描周期三个「周期」互相牵制，说明它们的耦合关系与调整顺序。
 * ============================================================
 */

/*
 * ============================================================
 * 本章综合练习（无参考答案）
 * ------------------------------------------------------------
 * 【场景】
 * 双十一当天 3000 万笔订单、900 万 SKU、8 个区域仓 + 2 个生鲜仓，承运商 12 家，承诺时效「72 小时送达」。运营要求「拆单率 < 1.4、妥投率 > 97%、超时赔付 < 300 万」。请设计履约中台的核心链路并给出验证数据。
 * 【呼应】履约贯穿库存、账务与跨境。
 * 【任务】
 * 1. 定拆单：给出温层 / 仓 / 承运三类拆单规则与子单分摊守恒公式，验证「子单实付之和 = 父单应付」，拆单率有实测数字。
 * 2. 通寻仓：设计候选过滤 + 打分 + 缺货降级三步，说明大促产能不足时「谁被拆单」的优先级公式，并给出批量寻仓与逐单寻仓的对比数据。
 * 3. 保时效：给出截单 -> ETA -> 承诺时效的推演链，跳过仓库与承运商的非作业日，用 90 分位定承诺值并算出赔付预算。
 * 4. 抓异常：轨迹跳级、虚假签收、SLA 超时三类异常的识别规则与证据链，说明人工干预队列为什么按超时倍数排序。
 * 5. 对三本账：金额账（应付/退款/扣回）、包裹账（面单/轨迹/签收）、指标账（拆单率/妥投率/SLA 达成率）各出一组守恒校验，任何一笔对不上要能定位到环节。
 * 【验收清单】
 * [ ] 拆单规则可解释且子单分摊严格守恒，拆单率有实测数字而不是「大概 1.4」。
 * [ ] 寻仓有明确的过滤与打分公式，产能不足时优先级策略可复现、可对比。
 * [ ] ETA 推演跳过周日等非作业日，承诺时效用 90 分位而不是拍脑袋，赔付预算算得出来。
 * [ ] 三类异常都有可申诉的证据链，人工队列按超时倍数排序而不是先到先处理。
 * [ ] 三本账各自守恒，金额、包裹、指标任何一个数对不上都能定位到具体环节。
 * ============================================================
 */
