/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：86-01
 * 课名：结算全景与四种钱
 * ------------------------------------------------------------
 * 知识点：
 *   - **电商的钱有两条清算方向**：**渠道 -> 平台（第 51 章的收单与清结算）**，**平台 -> 商家（本章的结算）**——**一笔用户实付要拆成四种钱**：**货款、佣金、服务费、补贴**。
 *   - **商家货款基数 = 原价 − 商家承担的优惠**：**商家承担的券不走资金池（商家少收即让利）**，**平台承担的券要从平台费收里补贴出去**——**「谁承担」决定了所有后续口径**。
 *   - **佣金与服务费按「商家货款基数」算**：**基数错一分，佣金错一分，商家对账就来找你**——**基数口径必须与优惠分摊（86-03）同源**。
 *   - **守恒式只有一条**：**用户实付 = 商家实收 + 平台净收（佣金 + 服务费 − 补贴）**，**任何口径下都成立**——**结算系统的每一行都能回溯到它**。
 *   - **补贴是平台的营销支出不是商家的**：**平台承担的券进营销预算账**，**不进商家结算单**——**混进结算单，商家的钱就被悄悄扣走**。
 *   - 易错点：佣金按原价算（把商家承担的优惠也算了费）；平台补贴进了商家结算单；服务费与佣金混在一个科目；四种钱没有各自独立的账，月底对不平。
 *   - 关联：承接第51章 支付、第45章 一致性、第58章 风控；为第90章 多币种、第89章 会员铺路。
 * ============================================================
 */

package com.heima.ch86;

public class SettlementOverview {
    static final int COMMISSION_RATE = 5;      // 佣金 5%（基点百分数）
    static final int SERVICE_RATE = 2;         // 技术服务费 2%

    record Split(long origin, long platformSubsidy, long merchantSubsidy,
                 long commission, long serviceFee, long merchantNet) {
        long loanBase() {
            return origin - merchantSubsidy;
        }

        long platformNet() {
            return commission + serviceFee - platformSubsidy;
        }
    }

    static Split split(long origin, long platformSubsidy, long merchantSubsidy) {
        long base = origin - merchantSubsidy;
        long commission = base * COMMISSION_RATE / 100;
        long fee = base * SERVICE_RATE / 100;
        return new Split(origin, platformSubsidy, merchantSubsidy, commission, fee,
                base - commission - fee);
    }

    static String yuan(long fen) {
        return String.format("%.2f", fen / 100.0);
    }

    public static void main(String[] args) {
        System.out.println("【1. 结算全景：两条清算方向、四种钱】");
        System.out.println("  渠道 -> 平台：用户付款进平台池（收单、对账、清结算，第 51 章已讲）");
        System.out.println("  平台 -> 商家：把池里属于商家的钱结出去（本章）");
        System.out.println("  一笔订单的池里装四种钱：货款（给商家）、佣金（平台）、服务费（平台）、补贴（平台出）");

        System.out.println();
        System.out.println("【2. 一笔订单拆钱：原价 99.00，联合券 10.00（平台 6.00 + 商家 4.00）】");
        Split s = split(9900, 600, 400);
        long paid = s.origin() - s.platformSubsidy() - s.merchantSubsidy();
        System.out.printf("  商品原价 %s，用户实付 %s（券 10.00：平台承担 %s、商家承担 %s）%n",
                yuan(s.origin()), yuan(paid), yuan(s.platformSubsidy()), yuan(s.merchantSubsidy()));
        System.out.printf("  商家货款基数 = %s - %s = %s%n", yuan(s.origin()),
                yuan(s.merchantSubsidy()), yuan(s.loanBase()));
        System.out.printf("  佣金 %d%% = %s；技术服务费 %d%% = %s%n",
                COMMISSION_RATE, yuan(s.commission()), SERVICE_RATE, yuan(s.serviceFee()));
        System.out.printf("  商家实收 = %s - %s - %s = %s%n", yuan(s.loanBase()),
                yuan(s.commission()), yuan(s.serviceFee()), yuan(s.merchantNet()));

        System.out.println();
        System.out.println("【3. 守恒式：用户实付 = 商家实收 + 平台净收】");
        System.out.printf("  %s = %s + (%s + %s - %s = %s) -> %s%n",
                yuan(paid), yuan(s.merchantNet()), yuan(s.commission()), yuan(s.serviceFee()),
                yuan(s.platformSubsidy()), yuan(s.platformNet()),
                paid == s.merchantNet() + s.platformNet() ? "守恒" : "不守恒");
        System.out.println("  池的视角：用户付 89.00 + 商家让利 4.00 = 95.00 资金池；商家拿走 88.35，");
        System.out.println("  平台费收 6.65，其中 6.00 补贴券成本已支出 -> 平台净收 0.65。");

        System.out.println();
        System.out.println("【4. 「券谁承担」改变一切：三种口径都守恒，但分配完全不同】");
        Split[] all = {
                split(9900, 600, 400),
                split(9900, 1000, 0),
                split(9900, 0, 1000)};
        String[] names = {"联合券（平台 6.00 / 商家 4.00）", "平台券（平台承担 10.00）", "商家券（商家承担 10.00）"};
        System.out.printf("  %-26s %8s %8s %8s %8s %10s%n", "口径", "货款基数", "佣金", "服务费", "商家实收", "平台净收");
        for (int i = 0; i < all.length; i++) {
            Split t = all[i];
        System.out.printf("  %-26s %8s %8s %8s %8s %10s%n",
                names[i], yuan(t.loanBase()), yuan(t.commission()), yuan(t.serviceFee()),
                yuan(t.merchantNet()), yuan(t.platformNet()));
        }
        System.out.println("  平台券让商家实收涨到 92.07、平台自己亏 3.07：补贴是平台拉 GMV 的成本，必须进营销预算账；");
        System.out.println("  商家券让商家实收降到 82.77：商家要算清「让利换流量」划不划算，而不是被默认承担。");

        System.out.println();
        System.out.println("【5. 四种钱各回各的账】");
        System.out.println("  货款 -> 商家结算单（86-05 聚合成账单）");
        System.out.println("  佣金、服务费 -> 平台收入账（按商家、按科目分开记）");
        System.out.println("  补贴 -> 营销预算账（83-09 的预算三段式在这里对账）");
        System.out.println("  任何一笔钱混账，月底三个账本必然互相打架——科目是结算的地基。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把佣金改成 4%、服务费改成 2.5%（写成基点），重算三种口径的商家实收与平台净收，验证守恒式仍然成立。
 * 2. 订单含运费 8.00（用户另付、平台代收代付给承运方），画出这笔钱的去向，说明运费为什么不能混进佣金基数。
 * 3. 思考题：商家主张「佣金应该按扣掉全部优惠后的用户实付算」，平台主张「按商家货款基数算」——两种口径各差多少？评判标准应该是什么？
 * ============================================================
 */
