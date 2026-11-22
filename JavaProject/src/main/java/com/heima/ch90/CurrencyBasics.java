/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：90-01
 * 课名：出海全景与多币种基础
 * ------------------------------------------------------------
 * 知识点：
 *   - **出海的第一课是币种精度**：**CNY/USD 两位小数、JPY 零位、KWD 三位**——**最小单位不同**，**用「最小单位整数」存钱（分/钱/费尔），绝不用浮点**。
 *   - **汇率用「万分之一整数」存**：**1 CNY = 0.1400 USD 存成 1400**——**汇率也是钱，浮点汇率让 199 元商品在 1000 单后差出一杯咖啡**。
 *   - **换算方向永远显式**：**「乘」还是「除」必须写清汇率的方向语义**，**同一汇率正反用结果差 4%**——**换算函数带方向参数或拆成两个函数**。
 *   - **心理定价按目标市场档位**：**美国 .99 档、日本含税整数价**——**换算出的价格要「取整到档位」而不是直接展示**，**取整方向就是定价策略**。
 *   - **价格展示与结算价分离**：**页面展示币种可以四舍五入到档位**，**结算价必须用换算原值**——**展示价当结算价，量大必亏**。
 *   - 易错点：JPY 按两位小数存；汇率浮点累加；换算方向写反；心理定价取整方向错误（向上取整变涨价）；展示价与结算价混用。
 *   - 关联：承接第70章 国际化、第51章 支付、第86章 账务；为第92章 画像铺路。
 * ============================================================
 */

package com.heima.ch90;

public class CurrencyBasics {
    record Currency(String code, int minorUnits, String name) {
    }

    static final Currency CNY = new Currency("CNY", 2, "人民币（分）");
    static final Currency USD = new Currency("USD", 2, "美元（美分）");
    static final Currency JPY = new Currency("JPY", 0, "日元（元）");
    static final Currency KWD = new Currency("KWD", 3, "科威特第纳尔（费尔）");

    static final int RATE_CNY_TO_USD = 1400;       // 1 CNY = 0.1400 USD（万分之一整数）
    static final int RATE_CNY_TO_JPY = 2050;       // 1 CNY = 20.50 JPY（两位整数 = 20.50）

    static String yuan(long fen) {
        return String.format("%.2f", fen / 100.0);
    }

    // CNY 分 -> USD 美分：f转f = fen × rate / 10000
    static long cnyFenToUsdCents(long cnyFen) {
        return cnyFen * RATE_CNY_TO_USD / 10000;
    }

    // CNY 分 -> JPY 元（零小数）：fen × rate / 100
    static long cnyFenToJpy(long cnyFen) {
        return cnyFen * RATE_CNY_TO_JPY / 100;
    }

    // 心理定价：向上取整到 .99 档（$27.86 -> $27.99）
    static long toNinetyNine(long usdCents) {
        long whole = usdCents / 100;
        long cents99 = whole * 100 + 99;
        return Math.max(cents99, usdCents);        // 不低于换算原值
    }

    public static void main(String[] args) {
        System.out.println("【1. 币种精度表：最小单位不同，存储方式不同】");
        for (Currency c : new Currency[]{CNY, USD, JPY, KWD}) {
            System.out.printf("  %-4s %d 位小数  %s%n", c.code(), c.minorUnits(), c.name());
        }
        System.out.println("  铁律：全部用最小单位整数（long）存——JPY 用 2 位小数存，每一单都差 100 倍。");

        System.out.println();
        System.out.println("【2. 换算：CNY 199.00 -> USD / JPY（显式方向）】");
        long cnyFen = 19900;
        long usdCents = cnyFenToUsdCents(cnyFen);
        long jpy = cnyFenToJpy(cnyFen);
        System.out.printf("  %s 元 × 0.1400 = %d 美分 = $%.2f%n", yuan(cnyFen), usdCents, usdCents / 100.0);
        System.out.printf("  %s 元 × 20.50 = %d 日元（零小数，直接整数）%n", yuan(cnyFen), jpy);
        System.out.println("  换算方向写进函数名：cnyFenToUsdCents——同一汇率反着除一次，结果差 4%。");

        System.out.println();
        System.out.println("【3. 心理定价：向上取整到 .99 档】");
        System.out.printf("  换算原值 $%.2f -> 档位价 $%.2f（差 $%.2f 由定价策略吸收）%n",
                usdCents / 100.0, toNinetyNine(usdCents) / 100.0,
                (toNinetyNine(usdCents) - usdCents) / 100.0);
        System.out.println("  展示价用档位价，结算价用换算原值——把档位价当结算价，每单多收 0.13 美元。");

        System.out.println();
        System.out.println("【4. 出海全景：本章链路】");
        System.out.println("  多币种定价（本课）-> 汇率机制（90-02）-> 跨境税费（90-03）-> 限额与三单（90-04）");
        System.out.println("  -> 申报状态机（90-05）-> 国际物流（90-06）-> 多币种结算（90-07）-> 跨境退货（90-08）");
        System.out.println("  -> 合规校验（90-09）-> 多币种报表（90-10）-> 全链路案例（90-11）");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 新增 KWD 换算函数（三位小数，1 CNY = 0.043 KWD），验证 199.00 元换算后的小数位处理。
 * 2. 把心理定价档位改成「向下取整到 .95」（商家让利），对比两种档位的价差并说明适用场景。
 * 3. 思考题：JPY 零小数币种的「心理定价档位」是什么？990 日元与 1000 日元的消费心理学差异怎么验证？
 * ============================================================
 */
