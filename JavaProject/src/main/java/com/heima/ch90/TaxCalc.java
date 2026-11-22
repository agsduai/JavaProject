/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：90-03
 * 课名：跨境税费计算
 * ------------------------------------------------------------
 * 知识点：
 *   - **跨境电商零售进口有优惠税制**：**限额度内按「综合税」= 增值税 × 70%**，**普通商品 13% × 70% = 9.1%**——**税制随「是否在限额内」切换，是两套完全不同的算式**。
 *   - **化妆品含消费税**：**(增值税 13% + 消费税 15%) × 70% = 19.8%**——**税率按商品类目（HS 编码）查表**，**税率表进配置**。
 *   - **超限额按一般贸易全额计税**：**关税 + 全额增值税**，**没有 70% 折扣**——**限额是税制的分水岭**（90-04 联动）。
 *   - **完税价格 = 实际交易价格**：**含运费保费的完整价格才是税基**——**漏运费就是漏税**。
 *   - **税费独立于商品价展示**：**「商品价 + 税费」分列**，**用户看得清，申报对得上**——**税费混进商品价，海关对不上**。
 *   - 易错点：限额内超限额用一套算式；消费税漏算；税基漏运费；税率表写死代码；税费与商品价混记导致申报不符。
 * ============================================================
 */

package com.heima.ch90;

public class TaxCalc {
    static final double VAT = 0.13;                // 增值税
    static final double CONSUMPTION_COSMETIC = 0.15;   // 高档化妆品消费税
    static final double DISCOUNT = 0.70;           // 限额度内打 7 折
    static final double CUSTOMER_DUTY_GENERAL = 0.10;  // 一般贸易关税（示例类目）

    record Order(String goods, long priceFen, boolean cosmetic, boolean withinQuota) {
    }

    record Tax(long taxFen, String rule) {
    }

    static Tax calc(Order o) {
        if (o.withinQuota()) {
            double rate = o.cosmetic ? (VAT + CONSUMPTION_COSMETIC) * DISCOUNT : VAT * DISCOUNT;
            long tax = Math.round(o.priceFen() * rate);
            return new Tax(tax, String.format("综合税（%.1f%% = 增值税 13%%%s × 70%%）",
                    rate * 100, o.cosmetic ? " + 消费税 15%" : ""));
        }
        long duty = Math.round(o.priceFen() * CUSTOMER_DUTY_GENERAL);
        long vat = Math.round((o.priceFen() + duty) * VAT);
        return new Tax(duty + vat, String.format("一般贸易（关税 10%% %s + 全额增值税 %.0f 元）",
                yuan(duty), vat / 100.0));
    }

    static String yuan(long fen) {
        return String.format("%.2f", fen / 100.0);
    }

    public static void main(String[] args) {
        Order[] orders = {
                new Order("普通商品（限额内）", 100000, false, true),
                new Order("高档化妆品（限额内）", 100000, true, true),
                new Order("普通商品（超限额）", 1000000, false, false)};

        System.out.println("【1. 两套税制的算式】");
        System.out.println("  限额度内：综合税 = 增值税 × 70%（化妆品再加消费税 × 70%）");
        System.out.println("  超限额：一般贸易 = 关税 + （完税价格 + 关税）× 增值税，无 70% 折扣");

        System.out.println();
        System.out.println("【2. 三笔订单的税费计算】");
        for (Order o : orders) {
            Tax t = calc(o);
            System.out.printf("  %-14s 完税价格 %10s -> 税费 %9s  [%s]%n",
                    o.goods(), yuan(o.priceFen()), yuan(t.taxFen()), t.rule());
        }

        System.out.println();
        System.out.println("【3. 同一商品 1000 元：限额内 vs 超限的税负对比】");
        long normal = Math.round(100000 * VAT * DISCOUNT);
        long cosmetic = Math.round(100000 * (VAT + CONSUMPTION_COSMETIC) * DISCOUNT);
        long duty = Math.round(100000 * CUSTOMER_DUTY_GENERAL);
        long generalVat = Math.round((100000 + duty) * VAT);
        long generalTrade = duty + generalVat;
        System.out.printf("  限额内综合税 %s 元；超限额一般贸易 %s 元 -> %.1f 倍%n",
                yuan(normal), yuan(generalTrade), generalTrade * 1.0 / normal);
        System.out.printf("  化妆品 %s 元：类目识别（HS 编码）必须准确，类目错一格税差 %s 元%n",
                yuan(cosmetic), yuan(cosmetic - normal));
        System.out.println("  限额就是税负的分水岭——这也是 90-04 限额校验必须前置的原因。");

        System.out.println();
        System.out.println("【4. 展示口径：商品价与税费分列】");
        System.out.printf("  订单展示：商品 1000.00 + 税费 91.00 = 1091.00（税费单独申报给海关）%n");
        System.out.println("  税费混进商品价：用户多付没感知、海关对不上、退款算不清——三头都输。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 新增「高档手表」类目（消费税 20%），重算税费并对比化妆品，说明税率表为什么必须进配置。
 * 2. 把运费 20 元计入完税价格，重算限额内普通商品的税费，验证「税基含运费保费」。
 * 3. 思考题：税费由谁承担（商家/用户/平台分摊）？税费承担比例变化对跨境商品定价策略的影响是什么？
 * ============================================================
 */
