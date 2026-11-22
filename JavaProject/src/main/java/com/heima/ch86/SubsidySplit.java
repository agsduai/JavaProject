/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：86-03
 * 课名：优惠成本分摊
 * ------------------------------------------------------------
 * 知识点：
 *   - **优惠券的钱要分清「谁承担」**：**平台券平台 100% 承担**、**商家券商家 100% 承担**、**联合券按约定比例（如平台 60% / 商家 40%）**——**承担比例是招商合同条款，不是算法拍出来的**。
 *   - **多商家订单的「商家承担部分」要分摊到子单**：**按子单原价占比用最大余额法摊**，**摊完严格守恒**——**与 83-04 价格分摊是同一个算法，摊的是优惠成本而不是优惠金额**。
 *   - **佣金基数必须与分摊同源**：**佣金按「商家货款基数」（原价 − 商家承担分摊）算**，**按原价算会把商家让利部分也收一遍费**——**两个模块各算各的，商家对账必炸**。
 *   - **平台承担部分进营销预算账**：**它不是结算科目，是营销成本**，**83-09 的预算预扣在这里核销**——**混进结算单等于让商家替平台出钱**。
 *   - **分摊结果要能解释**：**输出每个商家分摊多少、按什么比例、为什么**，**招商小二要拿它跟商家对账**——**只给一个总额等于没分**。
 *   - 易错点：平台承担部分摊给了商家；分摊按子单数量均摊不按金额比例；佣金基数与分摊用了两套口径；分摊用浮点累加差 1 分；联合券比例写死在代码里不进合同配置。
 * ============================================================
 */

package com.heima.ch86;

import java.util.ArrayList;
import java.util.List;

public class SubsidySplit {
    // 多商家订单：每个商家一张子单（84-01 拆单的产物）
    record MerchantOrder(String merchant, String category, long originFen) {
    }

    record Alloc(String merchant, long originFen, long shareFen) {
    }

    static final int COMMISSION_RATE = 5;     // 佣金 5%
    static final int SERVICE_RATE = 2;        // 服务费 2%
    static final int PLATFORM_SHARE = 60;     // 联合券平台承担 60%

    static String yuan(long fen) {
        return String.format("%.2f", fen / 100.0);
    }

    // 最大余额法：把 merchantSubsidy 按子单原价占比摊到各商家
    static long[] allocate(long merchantSubsidy, List<MerchantOrder> orders) {
        long total = 0;
        long[] base = new long[orders.size()];
        long[] rem = new long[orders.size()];
        for (MerchantOrder m : orders) {
            total += m.originFen();
        }
        long given = 0;
        for (int i = 0; i < orders.size(); i++) {
            long num = merchantSubsidy * orders.get(i).originFen();
            base[i] = num / total;
            rem[i] = num % total;
            given += base[i];
        }
        boolean[] bumped = new boolean[orders.size()];
        long left = merchantSubsidy - given;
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
        List<MerchantOrder> orders = List.of(
                new MerchantOrder("甲（服饰）", "服饰", 20000),
                new MerchantOrder("乙（食品）", "食品", 15000),
                new MerchantOrder("丙（图书）", "图书", 13000));
        long originTotal = 0;
        for (MerchantOrder m : orders) {
            originTotal += m.originFen();
        }
        long coupon = 5000;                       // 联合券 50 元
        long platformPart = coupon * PLATFORM_SHARE / 100;
        long merchantPart = coupon - platformPart;

        System.out.println("【1. 三种券的承担规则（比例来自招商合同，不是算法）】");
        System.out.println("  平台券：平台 100% 承担 -> 全进营销预算账，商家无感");
        System.out.println("  商家券：商家 100% 承担 -> 全摊到商家货款");
        System.out.printf("  联合券：平台 %d%% / 商家 %d%%（本例券 %s = 平台 %s + 商家 %s）%n",
                PLATFORM_SHARE, 100 - PLATFORM_SHARE, yuan(coupon), yuan(platformPart), yuan(merchantPart));

        System.out.println();
        System.out.printf("【2. 订单三个商家（原价合计 %s），商家承担 %s 按子单原价占比分摊】%n",
                yuan(originTotal), yuan(merchantPart));
        long[] shares = allocate(merchantPart, orders);
        long shareSum = 0;
        for (int i = 0; i < orders.size(); i++) {
            shareSum += shares[i];
            System.out.printf("  %-9s 原价 %9s  占比 %5.2f%%  摊得商家承担 %7s%n",
                    orders.get(i).merchant(), yuan(orders.get(i).originFen()),
                    orders.get(i).originFen() * 100.0 / originTotal, yuan(shares[i]));
        }
        System.out.printf("  分摊合计 %s -> %s（与商家承担额差 %d 分）%n", yuan(shareSum),
                shareSum == merchantPart ? "严格守恒" : "不守恒", shareSum - merchantPart);
        System.out.println("  与 83-04 同一个最大余额法：这里摊的是「商家让利成本」，摊完佣金基数才有依据。");

        System.out.println();
        System.out.println("【3. 佣金基数联动：按「商家货款基数」算，不按原价算】");
        System.out.printf("  %-9s %10s %10s %10s %10s %10s%n", "商家", "原价", "商家承担", "货款基数", "佣金(按基数)", "佣金(按原价)");
        long commissionByBase = 0;
        long commissionByOrigin = 0;
        for (int i = 0; i < orders.size(); i++) {
            long loanBase = orders.get(i).originFen() - shares[i];
            long cBase = loanBase * COMMISSION_RATE / 100;
            long cOrigin = orders.get(i).originFen() * COMMISSION_RATE / 100;
            commissionByBase += cBase;
            commissionByOrigin += cOrigin;
            System.out.printf("  %-9s %10s %10s %10s %10s %10s%n",
                    orders.get(i).merchant(), yuan(orders.get(i).originFen()),
                    yuan(shares[i]), yuan(loanBase), yuan(cBase), yuan(cOrigin));
        }
        System.out.printf("  两口径佣金差 %s 元：按原价算等于把商家让利部分也收了一遍费，商家对账必炸%n",
                yuan(commissionByOrigin - commissionByBase));

        System.out.println();
        System.out.println("【4. 平台承担部分进营销预算账，不进结算单】");
        System.out.printf("  平台承担 %s：83-09 预扣的营销预算在这里核销，科目「联合券补贴」%n", yuan(platformPart));
        System.out.println("  结算单上只出现「商家承担」的影子（货款基数变少），平台承担的部分商家根本看不到。");

        System.out.println();
        System.out.println("【5. 三方守恒：用户实付 = 商家实收合计 + 平台净收】");
        long paid = originTotal - coupon;
        long loanBaseSum = 0;
        long commissionSum = 0;
        long feeSum = 0;
        for (int i = 0; i < orders.size(); i++) {
            long loanBase = orders.get(i).originFen() - shares[i];
            loanBaseSum += loanBase;
            commissionSum += loanBase * COMMISSION_RATE / 100;
            feeSum += loanBase * SERVICE_RATE / 100;
        }
        long merchantNet = loanBaseSum - commissionSum - feeSum;
        long platformNet = commissionSum + feeSum - platformPart;
        System.out.printf("  货款基数合计 %s - 佣金 %s - 服务费 %s = 商家实收 %s%n",
                yuan(loanBaseSum), yuan(commissionSum), yuan(feeSum), yuan(merchantNet));
        System.out.printf("  用户实付 %s = 商家实收 %s + 平台净收 %s -> %s%n",
                yuan(paid), yuan(merchantNet), yuan(platformNet),
                paid == merchantNet + platformNet ? "守恒" : "不守恒");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把联合券比例改成平台 30% / 商家 70%，重算分摊与三方守恒，说明比例变化最先冲击哪个商家的货款。
 * 2. 乙商家中途退出活动（券对其子单不生效），重算商家承担的分摊，验证守恒式是否仍然成立。
 * 3. 思考题：平台承担部分按下单时点核销还是按确认收货时点核销？两个时点的营销预算账会差在哪？
 * ============================================================
 */
