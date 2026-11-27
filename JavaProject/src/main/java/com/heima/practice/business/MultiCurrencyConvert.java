/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 90-01
 * 课名：多币种换算与精度
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】按币种小数位（CNY/USD 2 位、JPY 0 位、KWD 3 位）做金额换算与舍入，计算往返换算误差与点差收入，说明为什么不能统一用 2 位小数。
 *   - 【考核点】BigDecimal、按币种 setScale、往返误差、点差计算
 *   - 【易错点】全币种统一 2 位；用 double 做金额；round 用 HALF_EVEN 与业务约定不一致
 *   - 【提示】每个币种单独取小数位；往返误差来自两次舍入，链越长误差越大；点差 = 金额 × 点差率
 * ============================================================
 */

package com.heima.practice.business;

// ==================== 示例代码 ====================

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

public class MultiCurrencyConvert {
    static final Map<String, Integer> DECIMAL_PLACES = Map.of(
            "CNY", 2,
            "USD", 2,
            "JPY", 0,
            "KWD", 3);

    static BigDecimal round(String currency, BigDecimal value) {
        return value.setScale(DECIMAL_PLACES.get(currency), RoundingMode.HALF_UP);
    }

    public static void main(String[] args) {
        BigDecimal cny = new BigDecimal("199.00");
        BigDecimal rate = new BigDecimal("0.043");
        BigDecimal kwd = round("KWD", cny.multiply(rate));
        System.out.println("199.00 CNY × 0.043 = " + kwd + " KWD（3 位小数）");

        BigDecimal back = round("CNY", kwd.divide(rate, 10, RoundingMode.HALF_UP));
        BigDecimal loss = cny.subtract(back);
        System.out.println("再换回 CNY：" + back + "，往返误差 " + loss + " 元（来自两次舍入）");

        BigDecimal jpy = round("JPY", new BigDecimal("1234.56"));
        System.out.println("1234.56 日元换算结果：" + jpy + "（JPY 无小数位）");

        BigDecimal spread = cny.multiply(new BigDecimal("0.01")).setScale(2, RoundingMode.HALF_UP);
        BigDecimal merchantAmount = cny.subtract(spread);
        System.out.println("1% 点差：" + spread + " 元，商家实收 " + merchantAmount + " 元");
        System.out.println("结论：币种小数位、舍入模式、点差都要显式约定，跨币种链路越长越要算误差");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把点差从 1% 改成 0.5%，重算商家实收与平台点差收入，说明点差定价与商家流失的关系。
 * 2. 走 CNY→EUR→JPY→CNY 三段换算（自定汇率），计算往返误差，验证误差与链长正相关。
 * 3. 挑战：设计“汇率锁定 30 分钟”的下单流程：锁定价与实时价差异如何处理，说明资损与体验的权衡。
 * ============================================================
 */
