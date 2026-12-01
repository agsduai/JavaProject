/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：14-08
 * 课名：日期时间API进阶：Instant、Duration、Period与时区
 * ------------------------------------------------------------
 * 知识点：
 *   - `Instant` 是**时间戳**：UTC 时间线上的一点，没有时区概念。`Instant.now()` 当前时刻、`toEpochMilli()` 毫秒值（与 `System.currentTimeMillis()` 同源）。
 *   - **存储用 Instant / UTC，展示才转时区**——这是跨时区系统的铁律。同一串 `LocalDateTime` 字面量在不同时区代表不同时刻，直接存库会出事故。
 *   - `Duration`（时长）：计算两个"带时间"对象之间的物理时长，适用于 `LocalTime`、`LocalDateTime`、`Instant`；`toDays()` / `toHours()` / `toMinutes()` / `toMillis()` 换算。
 *   - `Period`（日期差）：计算两个 `LocalDate` 之间的年、月、日差，`getYears()` / `getMonths()` / `getDays()`；算"年龄"必须用它（Duration 是物理时长，不算年月）。
 *   - `ChronoUnit.DAYS.between(start, end)` 直接得到总天数，弥补 `Period` 不提供总数的问题；同理还有 `ChronoUnit.MONTHS`、`ChronoUnit.HOURS` 等。
 *   - `between` 的方向是**后者减前者**：顺序写反得到负值，表示"倒推"。
 *   - 时区：`ZoneId.of("Asia/Shanghai")`；`ZonedDateTime` = 带时区的完整时间。`zdt.withZoneSameInstant(other)` 把**同一时刻**换到另一个时区显示，时间数字会变、时刻不变。
 *   - 易错：`Duration.between` 不能传 `LocalDate`（没有时间部分），`Period.between` 不能传 `Instant`——类型不匹配直接编译不过，这是 java.time 用类型系统防住的第一类错误。
 * ============================================================
 */

package com.heima.ch14;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.Period;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;

// ==================== 示例代码 ====================

public class DateTimeAdvanced {
    public static void main(String[] args) {
        // 1) Instant：给一段代码计时
        Instant begin = Instant.now();
        long sum = 0;
        for (int i = 0; i < 1_000_000; i++) {
            sum += i;
        }
        Instant end = Instant.now();
        System.out.println("求和结果：" + sum + "，耗时 " + Duration.between(begin, end).toMillis() + " 毫秒");
        System.out.println("当前毫秒值 toEpochMilli = " + end.toEpochMilli());

        // 2) Duration：两个带时间的对象之间差多少
        Duration work = Duration.between(LocalTime.of(9, 0), LocalTime.of(17, 30));
        System.out.println("9:00 到 17:30 = " + work.toHours() + " 小时 " + work.toMinutesPart() + " 分钟");

        LocalDateTime leave = LocalDateTime.of(2026, 1, 30, 20, 0);
        LocalDateTime arrive = LocalDateTime.of(2026, 2, 2, 6, 30);
        Duration trip = Duration.between(leave, arrive);
        System.out.println("旅程总时长 = " + trip.toDays() + " 天 " + trip.toHoursPart() + " 小时");

        // 3) Period：算年龄（年月日差），ChronoUnit 算总天数
        LocalDate birthday = LocalDate.of(2008, 5, 12);
        LocalDate today = LocalDate.now();
        Period age = Period.between(birthday, today);
        long totalDays = ChronoUnit.DAYS.between(birthday, today);
        System.out.println("年龄 = " + age.getYears() + " 岁 " + age.getMonths() + " 个月 " + age.getDays() + " 天，共 " + totalDays + " 天");

        // 4) between 方向：后者减前者，写反是负数
        System.out.println("正着算 = " + ChronoUnit.DAYS.between(birthday, today)
                + "，反着算 = " + ChronoUnit.DAYS.between(today, birthday));

        // 5) 时区：同一时刻在不同时区的显示
        ZonedDateTime shanghai = ZonedDateTime.of(2026, 11, 27, 20, 0, 0, 0, ZoneId.of("Asia/Shanghai"));
        ZonedDateTime newYork = shanghai.withZoneSameInstant(ZoneId.of("America/New_York"));
        ZonedDateTime utc = shanghai.withZoneSameInstant(ZoneId.of("UTC"));
        System.out.println("上海 20:00 -> 纽约 " + newYork.toLocalDateTime() + " -> UTC " + utc.toLocalDateTime());
        System.out.println("三个是同一时刻吗：" + shanghai.toInstant().equals(newYork.toInstant()));

        // 6) 铁律演示：存储用 Instant，展示才带时区
        Instant stored = shanghai.toInstant();
        System.out.println("存库的 Instant = " + stored + "（读出来再按用户时区展示）");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 用 Instant + Duration 给冒泡排序计时：对 1000 个随机整数排序，输出耗时毫秒数，重复 5 次取平均值，说明为什么不能只用一次的耗时下结论。
 * 2. 给定两个日期字符串 `"2026-01-01"`、`"2027-03-15"`，解析成 LocalDate 后：用 Period 输出"X年X个月X天"，再用 ChronoUnit.DAYS.between 输出总天数，并说明 Period 与 ChronoUnit 各适合什么场景。
 * 3. 挑战：把同一个 `Instant.now()` 分别转成 Asia/Shanghai、America/New_York、UTC 的 ZonedDateTime 打印，验证三者 `toInstant()` 相等；再写一段话解释"为什么跨时区系统直接存 LocalDateTime 会出事故"。
 * ============================================================
 */
