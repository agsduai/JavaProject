/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：86-04
 * 课名：售后与结算冲抵
 * ------------------------------------------------------------
 * 知识点：
 *   - **售后不是「退款」一件事，是四个科目一起动**：**货款追回（商家）、佣金追回、服务费追回、补贴追回（营销预算）**——**只冲抵货款，佣金和补贴就成了漏出的钱**。
 *   - **整行退的冲抵金额是行「货款基数」**：**货款 + 佣金 + 服务费一起退回 = G**，**用户拿到的退款比它少的部分正是平台补贴（补贴不退，平台认损）**。
 *   - **补贴要追回进营销预算**：**券随订单退款失效**，**未消耗的补贴回到预算池**——**不追回，83-09 的预算账永远比实际多支**。
 *   - **行内分摊只取整一次**：**平台承担 = 行优惠 − 行商家承担（推导）**，**三项独立取整行内必差 1 分**——**取整次数越多，尾差越大**。
 *   - **部分退的比例追回会出「尾差」**：**半额追回四舍五入后与退款额差 1 分**，**尾差进平台「取整科目」**——**尾差科目是结算系统的标配，不是 bug 温床**。
 *   - 易错点：退款只冲货款不冲佣金补贴；补贴进了结算负项（把平台成本甩给商家）；换货也走冲抵（钱动两次）；退货率的结算影响没有人盯；尾差散落在各科目里对不上。
 * ============================================================
 */

package com.heima.ch86;

public class SettlementClawback {
    static final int COMMISSION_RATE = 5;
    static final int SERVICE_RATE = 2;

    // 一行的结算数据：分摊一次取整，平台承担由推导得出
    record Row(String sku, long origin, long discount, long merchantShare,
               long platformShare, long loanBase, long commission, long serviceFee,
               long merchantNet, long paidByUser) {
    }

    static Row buildRow(String sku, long origin, long discount, long merchantShare) {
        long platformShare = discount - merchantShare;      // 推导，不独立取整
        long loanBase = origin - merchantShare;
        long commission = loanBase * COMMISSION_RATE / 100;
        long fee = loanBase * SERVICE_RATE / 100;
        return new Row(sku, origin, discount, merchantShare, platformShare,
                loanBase, commission, fee, loanBase - commission - fee,
                origin - discount);
    }

    static String yuan(long fen) {
        return String.format("%.2f", fen / 100.0);
    }

    public static void main(String[] args) {
        // 两行订单：原价 60.00 + 39.00 = 99.00；联合券 10.00（平台 6.00 / 商家 4.00）
        // 行优惠分摊（最大余额法，83-04 同算法）：606 / 394；商家承担分摊：242 / 158
        Row r1 = buildRow("衬衫", 6000, 606, 242);
        Row r2 = buildRow("皮带", 3900, 394, 158);

        System.out.println("【1. 两行订单的结算数据（分摊一次取整，平台承担靠推导）】");
        System.out.printf("  %-6s %8s %8s %8s %8s %8s %8s%n",
                "行", "原价", "行优惠", "商家承担", "平台承担", "货款基数", "用户实付");
        for (Row r : new Row[]{r1, r2}) {
            System.out.printf("  %-6s %8s %8s %8s %8s %8s %8s%n",
                    r.sku(), yuan(r.origin()), yuan(r.discount()), yuan(r.merchantShare()),
                    yuan(r.platformShare()), yuan(r.loanBase()), yuan(r.paidByUser()));
        }
        System.out.printf("  校验：行优惠 %s = 商家承担 %s + 平台承担 %s -> %s%n",
                yuan(r1.discount() + r2.discount()), yuan(r1.merchantShare() + r2.merchantShare()),
                yuan(r1.platformShare() + r2.platformShare()),
                r1.discount() + r2.discount() == r1.merchantShare() + r2.merchantShare() + r1.platformShare() + r2.platformShare()
                        ? "对得上" : "对不上");
        System.out.println("  平台承担不独立取整：606-242=364、394-158=236，三项之和天然守恒。");

        System.out.println();
        System.out.println("【2. 逐行算佣金与服务费：逐行口径 vs 整单口径差 1 分】");
        for (Row r : new Row[]{r1, r2}) {
            System.out.printf("  %-6s 货款基数 %s -> 佣金 %s，服务费 %s，商家实收 %s%n",
                    r.sku(), yuan(r.loanBase()), yuan(r.commission()),
                    yuan(r.serviceFee()), yuan(r.merchantNet()));
        }
        long commissionRowWise = r1.commission() + r2.commission();
        long commissionOrderWise = (r1.loanBase() + r2.loanBase()) * COMMISSION_RATE / 100;
        System.out.printf("  佣金逐行合计 %s，整单合计 %s，差 %d 分 -> %s%n",
                yuan(commissionRowWise), yuan(commissionOrderWise),
                commissionOrderWise - commissionRowWise,
                "口径必须二选一并写死（本系统选逐行）");

        System.out.println();
        System.out.println("【3. 行级守恒：每一行都满足「用户实付 = 商家实收 + 平台净收」】");
        for (Row r : new Row[]{r1, r2}) {
            long platformNet = r.commission() + r.serviceFee() - r.platformShare();
            System.out.printf("  %-6s %s = %s + %s -> %s%n", r.sku(), yuan(r.paidByUser()),
                    yuan(r.merchantNet()), yuan(platformNet),
                    r.paidByUser() == r.merchantNet() + platformNet ? "守恒" : "不守恒");
        }

        System.out.println();
        System.out.println("【4. 整行退（退皮带）：四个科目一起冲抵】");
        long refund = r2.paidByUser();
        long clawMerchant = r2.merchantNet();
        long clawCommission = r2.commission();
        long clawFee = r2.serviceFee();
        long clawSubsidy = r2.platformShare();
        System.out.printf("  用户退款 %s = 商家追回 %s + 平台让利 %s%n",
                yuan(refund), yuan(clawMerchant), yuan(refund - clawMerchant));
        System.out.printf("  结算负项 = 货款 %s + 佣金 %s + 服务费 %s = %s（= 货款基数）%n",
                yuan(clawMerchant), yuan(clawCommission), yuan(clawFee),
                yuan(clawMerchant + clawCommission + clawFee));
        System.out.printf("  补贴追回 %s 回到营销预算账（券随退款失效，未消耗部分回收）%n", yuan(clawSubsidy));
        System.out.println("  只冲货款不冲佣金补贴：佣金白收了 1.87，补贴白花了 2.36——漏出的都是真金白银。");

        System.out.println();
        System.out.println("【5. 半行退（衬衫退一半）：比例追回与尾差科目】");
        double p = 0.5;
        long refundHalf = Math.round(r1.paidByUser() * p);
        long clawM = Math.round(r1.merchantNet() * p);
        long clawC = Math.round(r1.commission() * p);
        long clawF = Math.round(r1.serviceFee() * p);
        long clawS = Math.round(r1.platformShare() * p);
        long remainUser = r1.paidByUser() - refundHalf;
        long remainMerchant = r1.merchantNet() - clawM;
        long remainFee = (r1.commission() - clawC) + (r1.serviceFee() - clawF);
        long remainSubsidy = r1.platformShare() - clawS;
        long tailDiff = remainMerchant + remainFee - remainSubsidy - remainUser;
        System.out.printf("  退款 50%%：用户退 %s；追回货款 %s、佣金 %s、服务费 %s、补贴 %s%n",
                yuan(refundHalf), yuan(clawM), yuan(clawC), yuan(clawF), yuan(clawS));
        System.out.printf("  剩余校验：实收 %s + 费收 %s - 补贴 %s = %s，应等于剩余用户付 %s -> %s%n",
                yuan(remainMerchant), yuan(remainFee), yuan(remainSubsidy),
                yuan(remainMerchant + remainFee - remainSubsidy), yuan(remainUser),
                tailDiff == 0 ? "守恒" : "差 " + Math.abs(tailDiff) + " 分（尾差进平台取整科目）");
        System.out.println("  半额追回四舍五入的 1 分不是 bug：写死的「取整科目」吸收它，月底所有科目才能对平。");

        System.out.println();
        System.out.println("【6. 换货不动钱；退货率决定结算单的成色】");
        System.out.println("  换货：原单结算项不动 + 新发货单走正常结算 -> 钱只动一次，动两次必有冲抵 bug");
        double returnRate = 0.10;
        long monthlySales = 100_000;          // 商家月销 1000.00 元（分口径）
        long clawTotal = Math.round(monthlySales * returnRate);
        System.out.printf("  月销 %s 元、售后率 %.0f%% -> 结算单被冲抵 %s 元，正向收入缩水 %.0f%%%n",
                yuan(monthlySales), returnRate * 100, yuan(clawTotal), returnRate * 100);
        System.out.println("  售后率高的商家结算单成色差：这个指标要出现在商家经营分（86-10）里，不能只在财务报表里。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把补贴规则改成「补贴不追回、商家承担部分追回翻倍」，重算整行退的四个科目，验证行级守恒式还成立吗。
 * 2. 皮带换成「换货为更贵的型号（补差 10.00 元）」，设计这笔补差在结算单上怎么记，说明为什么它不能算新订单佣金。
 * 3. 思考题：尾差科目如果每月沉淀 1 分 x 100 万订单，一年就是 1 万多元——尾差该定期清零、捐赠还是滚入下期？各自的对账代价是什么？
 * ============================================================
 */
