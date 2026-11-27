/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 70-01
 * 课名：国际化格式与复数规则
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】用 Locale、NumberFormat、Currency 与 MessageFormat 输出不同地区的数字、货币与复数形式，说明“1 file / 3 files”与中文“3 个文件”的规则差异。
 *   - 【考核点】Locale 使用、数字/货币格式、复数选择、MessageFormat
 *   - 【易错点】用默认 Locale 硬编码；货币小数位写死；英文复数直接拼 s
 *   - 【提示】货币小数位取 Currency.getDefaultFractionDigits（JPY 为 0、KWD 为 3）；复数用 MessageFormat 的 choice 规则
 * ============================================================
 */

package com.heima.practice.enterprise;

// ==================== 示例代码 ====================

import java.text.MessageFormat;
import java.text.NumberFormat;
import java.util.Currency;
import java.util.Locale;

public class PluralRuleFormatter {
    public static void main(String[] args) {
        Locale[] locales = {Locale.US, Locale.CHINA, Locale.of("ru", "RU")};
        for (Locale locale : locales) {
            NumberFormat number = NumberFormat.getNumberInstance(locale);
            System.out.printf("%-10s 数字：%s%n", locale, number.format(1234567.891));
        }

        for (int n : new int[]{1, 2, 5}) {
            System.out.println("英文：" + n + " " + (n == 1 ? "file" : "files")
                    + " / 中文：" + n + " 个文件");
        }

        for (String code : new String[]{"USD", "JPY", "KWD"}) {
            Currency currency = Currency.getInstance(code);
            System.out.printf("%s 默认小数位 %d%n", code, currency.getDefaultFractionDigits());
        }

        MessageFormat plural = new MessageFormat("{0,choice,0#no files|1#1 file|1<{0} files}");
        System.out.println("MessageFormat 复数：" + plural.format(new Object[]{0})
                + " / " + plural.format(new Object[]{1})
                + " / " + plural.format(new Object[]{3}));
        System.out.println("结论：格式随 Locale 变，复数规则随语言变，货币小数位随币种变，三者都不能硬编码");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给俄语加一条复数规则（1 файл / 2~4 файла / 5+ файлов），用 choice 表达式实现并验证 1、2、5、21 四个输入。
 * 2. 用 DateTimeFormatter 按 Locale 输出日期时间，对比 US 与 CHINA 的格式差异，并说明时区必须显式指定。
 * 3. 挑战：设计一份 i18n 自检清单（硬编码字符串、拼接语序、货币小数位、时区、排序 Collator），并说明伪本地化测试怎么发现漏翻。
 * ============================================================
 */
