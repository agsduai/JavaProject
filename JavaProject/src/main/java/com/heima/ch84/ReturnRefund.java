/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：84-09
 * 课名：逆向退货与优惠扣回
 * ------------------------------------------------------------
 * 知识点：
 *   - **逆向退款的第一原则是「按行实付退」**：**退哪行退哪行的实付（原价 − 行分摊额）**，**分摊在下单时就定死**，**退款时绝不重新按比例算**——**这是第 83 章分摊守恒在逆向的延续**。
 *   - **部分退货可能把整单打下优惠门槛**：**退一件 150 元，剩下的 330 元不再满足「满 400 减 50」**，**剩余商品多享的优惠要追回**——**追回额 = 剩余原价 − 剩余实付，从退款里一次扣清**。
 *   - **门槛扣回有两种规则，差的是钱**：**「全额追平」把剩余商品按无优惠价重算**，**用户拿得少**；**「按比例保留」按剩余占比保留优惠**，**用户拿得多**——**规则必须在下单页公示，不能退款时才决定**。
 *   - **包邮订单退到不满足包邮门槛要追运费**：**追回逻辑与优惠扣回同构**——**剩余应付 < 门槛 → 追回运费，两张账都要能对上**。
 *   - **质检定级是逆向的定价权**：**A 级全退、B 级扣折损、C 级扣折损加运费自担**，**定级要能拍照片举证**——**定级争议是逆向客诉的最大来源**。
 *   - 易错点：退款按行原价退忘了行分摊（用户白赚整单优惠）；扣回按比例摊到剩余行（算不清还可能为负）；先退 A 再退 C 与一起退金额不一致；质检定级没有照片证据。
 * ============================================================
 */

package com.heima.ch84;

import java.util.ArrayList;
import java.util.List;

public class ReturnRefund {
    record Line(String sku, String name, long priceFen) {
    }

    static String yuan(long fen) {
        return String.format("%.2f", fen / 100.0);
    }

    static long subtotal(List<Line> lines) {
        long s = 0;
        for (Line l : lines) {
            s += l.priceFen();
        }
        return s;
    }

    // 最大余额法（行级）：把 discount 按行原价占比摊下去，摊完严格守恒
    static long[] allocate(long discount, List<Line> lines) {
        long total = subtotal(lines);
        long[] base = new long[lines.size()];
        long[] rem = new long[lines.size()];
        long given = 0;
        for (int i = 0; i < lines.size(); i++) {
            long num = discount * lines.get(i).priceFen();
            base[i] = num / total;
            rem[i] = num % total;
            given += base[i];
        }
        boolean[] bumped = new boolean[lines.size()];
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

    public static void main(String[] args) {
        List<Line> lines = new ArrayList<>();
        lines.add(new Line("A", "衬衫", 20000));
        lines.add(new Line("B", "牛仔裤", 15000));
        lines.add(new Line("C", "洗衣液", 13000));
        long original = subtotal(lines);
        long discount = 5000;                    // 满 400 减 50
        long payable = original - discount;
        long[] alloc = allocate(discount, lines);

        System.out.println("【1. 订单与行级分摊（下单时定死，退款只查不改）】");
        for (int i = 0; i < lines.size(); i++) {
            System.out.printf("  %s %-4s 原价 %9s  分摊 %7s  实付 %9s%n",
                    lines.get(i).sku(), lines.get(i).name(),
                    yuan(lines.get(i).priceFen()), yuan(alloc[i]),
                    yuan(lines.get(i).priceFen() - alloc[i]));
        }
        long allocSum = 0;
        for (long a : alloc) {
            allocSum += a;
        }
        System.out.printf("  原价 %s - 优惠 %s = 应付 %s；分摊合计 %s -> %s%n",
                yuan(original), yuan(discount), yuan(payable), yuan(allocSum),
                allocSum == discount ? "守恒" : "不守恒");

        System.out.println();
        System.out.println("【2. 退 B 行：门槛失效，两种扣回规则对比】");
        int bIdx = 1;
        long bPaid = lines.get(bIdx).priceFen() - alloc[bIdx];
        long remainingOriginal = original - lines.get(bIdx).priceFen();
        long remainingPaid = payable - bPaid;
        System.out.printf("  B 行实付 %s；退 B 后剩余原价 %s < 门槛 400.00，满减失效%n",
                yuan(bPaid), yuan(remainingOriginal));
        System.out.printf("  剩余两行实付 %s，比无优惠价 %s 多享优惠 %s -> 这部分要追回%n",
                yuan(remainingPaid), yuan(remainingOriginal), yuan(remainingOriginal - remainingPaid));

        System.out.println();
        System.out.println("  规则一「全额追平」：剩余商品按无优惠价重算");
        long refund1 = payable - remainingOriginal;          // = 行实付 - 追回额
        System.out.printf("    净退款 = 应付 %s - 剩余原价 %s = %s（内含追回 %s）%n",
                yuan(payable), yuan(remainingOriginal), yuan(refund1),
                yuan(bPaid - refund1));
        System.out.printf("    守恒校验：用户净付 %s == 剩余原价 %s -> %s%n",
                yuan(payable - refund1), yuan(remainingOriginal),
                payable - refund1 == remainingOriginal ? "对得上" : "对不上");

        System.out.println();
        System.out.println("  规则二「按比例保留」：剩余商品按占比保留优惠");
        long keep = discount * remainingOriginal / original; // 5000 * 33000 / 48000 = 3437.5 -> 3437
        System.out.printf("    剩余应保留优惠 %s（理论 3437.5 分，行级取整后实享 %s）%n",
                yuan(keep), yuan(remainingOriginal - remainingPaid));
        long refund2 = bPaid;
        System.out.printf("    实享 <= 应保留 -> 不追回，净退款 = B 行实付 %s%n", yuan(refund2));
        System.out.printf("    守恒校验：用户净付 %s == 剩余实付 %s -> %s%n",
                yuan(payable - refund2), yuan(remainingPaid),
                payable - refund2 == remainingPaid ? "对得上" : "对不上");
        System.out.printf("  两种规则净退款差 %s 元 —— 规则必须下单页公示，不能退款时才决定%n",
                yuan(refund2 - refund1));

        System.out.println();
        System.out.println("  错误做法：按行原价退（忘了行分摊）");
        long wrongRefund = lines.get(bIdx).priceFen();
        System.out.printf("    退原价 %s -> 用户净付 %s，却持有原价 %s 的货 -> 白赚 %s（整单优惠被退了两次）%n",
                yuan(wrongRefund), yuan(payable - wrongRefund), yuan(remainingOriginal),
                yuan(remainingOriginal - (payable - wrongRefund)));

        System.out.println();
        System.out.println("【3. 运费追回：包邮订单退到不满足包邮门槛】");
        long d2Original = 10000;                 // 100 元，无优惠
        long d2Returned = 6000;                  // 退 60 元的行
        long d2Freight = 800;                    // 满 99 包邮，实收运费 0
        boolean d2FreeAfter = d2Original - d2Returned < 9900;
        long d2Refund = d2Returned - (d2FreeAfter ? d2Freight : 0);
        System.out.printf("  订单 %s 元包邮；退 %s 元后剩余 %s < 99.00 -> 追回运费 %s%n",
                yuan(d2Original), yuan(d2Returned), yuan(d2Original - d2Returned), yuan(d2Freight));
        System.out.printf("  净退款 = %s - %s = %s；用户净付 %s = 剩余商品 %s + 运费 %s -> %s%n",
                yuan(d2Returned), yuan(d2Freight), yuan(d2Refund),
                yuan(d2Original - d2Refund), yuan(d2Original - d2Returned), yuan(d2Freight),
                d2Original - d2Refund == d2Original - d2Returned + d2Freight ? "守恒" : "不守恒");
        System.out.println("  追回逻辑与优惠扣回同构：门槛失效 -> 把「多享受的部分」从退款里一次扣清。");

        System.out.println();
        System.out.println("【4. 质检定级 × 扣回规则：退款额矩阵（对 B 行）】");
        long clawback = bPaid - refund1;
        String[] grades = {"A 级（不影响二次销售）", "B 级（轻微使用，扣 10%）", "C 级（影响二次销售，扣 30% + 逆向运费自担）"};
        int[] rates = {100, 90, 70};
        int[] returnFreight = {0, 0, 1600};
        long[] nets = new long[grades.length];
        for (int i = 0; i < grades.length; i++) {
            long goodsRefund = bPaid * rates[i] / 100;
            nets[i] = goodsRefund - clawback - returnFreight[i];
            System.out.printf("  %s：%s × %d%% - 扣回 %s%s = 净退 %s%n",
                    grades[i], yuan(bPaid), rates[i], yuan(clawback),
                    returnFreight[i] > 0 ? " - 运费 " + yuan(returnFreight[i]) : "",
                    yuan(nets[i]));
        }
        long gradeSpread = nets[0] - nets[nets.length - 1];
        System.out.printf("  定级标准要能拍照片举证：A 级与 C 级净退差 %s 元，定级争议是逆向客诉的最大来源。%n",
                yuan(gradeSpread));

        System.out.println();
        System.out.println("【5. 顺序无关性：先退 A 再退 C == 一起退 A+C】");
        long remainingAfterA = original - lines.get(0).priceFen();
        long afterA = payable - remainingAfterA;
        System.out.printf("  先退 A：剩余原价 %s，净退款 %s%n", yuan(remainingAfterA), yuan(afterA));
        long remainingAfterC = remainingAfterA - lines.get(2).priceFen();
        long afterC = remainingAfterA - remainingAfterC;
        System.out.printf("  再退 C：剩余原价 %s，净退款 %s%n", yuan(remainingAfterC), yuan(afterC));
        long seq = afterA + afterC;
        long once = payable - lines.get(1).priceFen();
        System.out.printf("  分两次合计 %s；一起退 %s -> %s%n", yuan(seq), yuan(once),
                seq == once ? "相等（每一步用户净付都等于剩余原价）" : "不等（有 bug）");
        System.out.println("  守恒的算法天然顺序无关：每退一笔，用户净付恰好等于剩余商品的无优惠价。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把门槛改成「满 300 减 40」（优惠 4000），重算分摊与退 A 行的净退款，验证两种规则下的守恒。
 * 2. 给 C 级质检加「缺配件再扣 500 分」，算出三档净退款，说明哪一档最容易引发申诉、申诉要查什么证据。
 * 3. 思考题：换货（不退钱）场景下，优惠扣回要不要重算？如果换的是更贵的型号，差价与门槛怎么算？
 * ============================================================
 */
