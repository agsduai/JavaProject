/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：14-07
 * 课名：日期时间API：LocalDate与LocalDateTime
 * ------------------------------------------------------------
 * 知识点：
 *   - 日期时间 API 在 `java.time` 包（JDK 8 引入）。三个最常用类：`LocalDate`（只有年月日）、`LocalTime`（只有时分秒）、`LocalDateTime`（年月日 + 时分秒）。
 *   - 三个类都是**不可变对象**：任何 `plus`/`minus`/`with` 操作都返回**新对象**，原对象永远不变。所以 `date.plusDays(1);` 单独写一行、不接收返回值，等于什么都没做。
 *   - 获取对象：`LocalDate.now()` 当前日期、`LocalDate.of(2026, 5, 1)` 指定日期、`LocalDate.parse("2026-05-01")` 从字符串解析（默认 ISO 格式 `yyyy-MM-dd`）。
 *   - 常用取值：`getYear()`、`getMonthValue()`（1~12 的数字）、`getDayOfMonth()`、`getDayOfWeek()`（星期枚举）、`lengthOfMonth()`（当月天数）、`isLeapYear()`（是否闰年）。
 *   - 加减：`plusYears` / `plusMonths` / `plusDays` / `minusWeeks` 等，可以链式调用；**加月份跨月末会自动修正**——`2024-01-31` 加一个月得到 `2024-02-29`（闰年），不会出现 `2024-02-31`。
 *   - 比较：`isBefore` / `isAfter` / `isEqual` 判断先后，`equals` 判断相等；"差几天"这类计算下一课配合 `ChronoUnit` 完成。
 *   - 格式化与解析：`DateTimeFormatter.ofPattern("yyyy-MM-dd")`，`fmt.format(date)` 输出字符串、`LocalDate.parse(s, fmt)` 反向解析；**格式必须与字符串严格一致**，否则抛 `DateTimeParseException`。
 *   - `DateTimeFormatter` 本身不可变、**线程安全**，可以定义成常量到处复用（老的 `SimpleDateFormat` 线程不安全，多线程下会算错日期）。
 *   - 易错：`getMonthValue()` 返回数字 1~12，而 `getMonth()` 返回英文月份枚举；写"几月"要用前者。
 * ============================================================
 */

package com.heima.ch14;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

// ==================== 示例代码 ====================

public class LocalDateBasic {
    /** 格式化器定义成常量：不可变、线程安全，可到处复用 */
    static final DateTimeFormatter CN_DATE = DateTimeFormatter.ofPattern("yyyy年MM月dd日");
    static final DateTimeFormatter ISO_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    public static void main(String[] args) {
        // 1) 三种获取方式
        LocalDate today = LocalDate.now();
        LocalDate release = LocalDate.of(2026, 11, 27);
        LocalDate parsed = LocalDate.parse("2026-12-31");
        System.out.println("now      = " + today);
        System.out.println("of       = " + release);
        System.out.println("parse    = " + parsed);

        // 2) 取值：年、月（数字）、日、星期、当月天数、是否闰年
        System.out.println("年=" + today.getYear()
                + " 月=" + today.getMonthValue()
                + " 日=" + today.getDayOfMonth()
                + " 星期=" + today.getDayOfWeek()
                + " 本月共" + today.lengthOfMonth() + "天"
                + " 闰年=" + today.isLeapYear());

        // 3) 加减与链式调用：都是返回新对象，原对象不变
        LocalDate deadline = release.plusMonths(2).plusDays(15).minusWeeks(1);
        System.out.println("deadline = " + deadline + "（原 release 不变：" + release + "）");

        // 4) 月末自动修正：1月31日加一个月，2月自动取月末
        System.out.println("2024-01-31 加1个月 = " + LocalDate.of(2024, 1, 31).plusMonths(1));   // 2024-02-29（闰年）
        System.out.println("2023-01-31 加1个月 = " + LocalDate.of(2023, 1, 31).plusMonths(1));   // 2023-02-28
        System.out.println("2024-03-31 加1个月 = " + LocalDate.of(2024, 3, 31).plusMonths(1));   // 2024-04-30

        // 5) 比较：isBefore / isAfter
        System.out.println("今天在 parsed 之前吗：" + today.isBefore(parsed));

        // 6) 格式化与解析（互逆）
        String text = CN_DATE.format(release);
        LocalDate back = LocalDate.parse(text, CN_DATE);
        System.out.println("格式化   = " + text);
        System.out.println("解析回来 = " + ISO_DATE.format(back));

        // 7) 格式与字符串不一致会抛 DateTimeParseException（这里演示并捕获，不让程序崩溃）
        try {
            LocalDate.parse("2026/05/01", ISO_DATE); // 斜杠与 yyyy-MM-dd 不匹配
        } catch (Exception e) {
            System.out.println("解析失败：" + e.getClass().getSimpleName() + "，格式必须与字符串严格一致");
        }
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 统计 2000~2100 年之间的闰年个数并全部输出（用 isLeapYear 判断），最后说明闰年的完整规则（能被 4 整除但不能被 100 整除，或能被 400 整除）。
 * 2. 给定生日字符串 `"2008-05-12"`：解析成 LocalDate 后，输出今年生日是星期几，并用 isBefore/isAfter 判断今年的生日"已过"还是"未过"。
 * 3. 挑战：分别对 2023-01-31、2024-01-31、2024-03-31 三天调用 plusMonths(1)，把结果列成表格，总结 java.time 的月末处理规则；再用 DateTimeFormatter 把三个结果格式化成 "yyyy年MM月dd日"。
 * ============================================================
 */
