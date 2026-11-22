/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：84-05
 * 课名：承运商路由与时效承诺
 * ------------------------------------------------------------
 * 知识点：
 *   - **ETA 是一条日历链**：**支付 → 截单判断 → 出库日 → 干线 k 天 → 派送日 → 签收日**，**每一环都要跳过「仓库不生产日」与「承运商不作业日」**——**少跳一个周日，承诺就全是空头支票**。
 *   - **截单时间是第一个岔路口**：**16:00 前支付当天出库，过了顺延到下一个生产日**；**「还差 1 分钟」的两笔订单应付一样、签收日差一整天**。
 *   - **覆盖过滤先于选商**：**通达系不到的偏远地址直接从候选剔除**；**选商目标是「满足承诺时效前提下成本最低」**，**不是「永远选最快的」**。
 *   - **承诺时效取 ETA 分布的 90 分位**：**承诺写中位数，一半用户收不到承诺的时间**；**写 90 分位，超时的 10% 用赔付预算覆盖**。
 *   - **赔付是承诺时效的价格**：**每超时一单赔运费的 10%**，**赔付率 × 赔付额要进大促预算**——**承诺越激进转化越高、赔付越高，这是一条可算的曲线**。
 *   - 易错点：ETA 用「自然日 +N」不跳周日；仓库与承运商的休息日混为一谈；承诺时效写死「48h」不看干线波动；赔付按用户申报而不是按节点推算。
 * ============================================================
 */

package com.heima.ch84;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;

public class CarrierEta {
    record Carrier(String code, String name, int transitDays, long baseFen,
                   boolean coversRemote, boolean weekendOps) {
    }

    record Payment(String tag, LocalDate date, LocalTime time) {
    }

    static final DateTimeFormatter D = DateTimeFormatter.ofPattern("MM-dd");
    static final LocalTime CUTOFF = LocalTime.of(16, 0);   // 仓库截单时刻

    public static void main(String[] args) {
        List<Carrier> carriers = List.of(
                new Carrier("S", "顺丰类", 2, 1200, true, false),
                new Carrier("T", "通达类", 3, 500, false, false),
                new Carrier("P", "邮政类", 5, 400, true, true));

        System.out.println("【1. 承运商矩阵：干线时效 / 起步价 / 覆盖 / 周末能力】");
        for (Carrier c : carriers) {
            System.out.printf("  %s %-5s 干线 %d 天  起步 %s  偏远 %s  周日揽收派送 %s%n",
                    c.code(), c.name(), c.transitDays(), yuan(c.baseFen()),
                    c.coversRemote() ? "可达" : "不可达",
                    c.weekendOps() ? "作业" : "休息");
        }
        System.out.println("  仓库规则：截单 16:00，周日不生产；承运商规则：S/T 周日不揽收不派送。");

        List<Payment> payments = List.of(
                new Payment("A 周五 14:00", LocalDate.of(2026, 11, 20), LocalTime.of(14, 0)),
                new Payment("B 周五 17:30", LocalDate.of(2026, 11, 20), LocalTime.of(17, 30)),
                new Payment("C 周日 10:00", LocalDate.of(2026, 11, 22), LocalTime.of(10, 0)),
                new Payment("D 周四 14:00", LocalDate.of(2026, 11, 19), LocalTime.of(14, 0)));

        System.out.println();
        System.out.println("【2. 截单判断：四个支付时刻的出库日】");
        for (Payment p : payments) {
            LocalDate out = outboundDate(p.date(), p.time());
            String note = out.equals(p.date()) ? "当天出库"
                    : p.date().getDayOfWeek() == DayOfWeek.SUNDAY ? "支付日是周日，仓库不生产 -> 顺延"
                    : "过 16:00 截单 -> 顺延";
            System.out.printf("  %s 支付 -> 出库 %s（%s）%n", p.tag(), D.format(out), note);
        }
        System.out.println("  A 与 B 应付金额完全一样，只差 3 个半小时支付，签收日差一整天——截单时间就是分水岭。");

        System.out.println();
        System.out.println("【3. ETA 推演：出库 + 干线 k 天 + 次日派送，周日顺延】");
        System.out.printf("  %-12s", "支付时刻");
        for (Carrier c : carriers) {
            System.out.printf("  %-8s", c.name());
        }
        System.out.println();
        for (Payment p : payments) {
            System.out.printf("  %-12s", p.tag());
            for (Carrier c : carriers) {
                LocalDate out = outboundDate(p.date(), p.time());
                LocalDate arrive = out.plusDays(c.transitDays());
                LocalDate deliver = arrive.plusDays(1);
                boolean delayed = false;
                if (!c.weekendOps() && deliver.getDayOfWeek() == DayOfWeek.SUNDAY) {
                    deliver = deliver.plusDays(1);
                    delayed = true;
                }
                System.out.printf("  %-8s", D.format(deliver) + (delayed ? "*" : ""));
            }
            System.out.println();
        }
        System.out.println("  * 表示派送日撞上周日、承运商不作业顺延一天：D 场景 S 承运商本该 11-22 派送，顺延到 11-23。");
        System.out.println("  干线运输周日不停，停的只是「揽收」和「派送」两个作业节点——两种休息日不能混。");

        System.out.println();
        System.out.println("【4. 覆盖过滤与选商：收货乌鲁木齐（新疆），A 时刻支付】");
        Carrier t = carriers.get(1);
        System.out.printf("  %s %s：不覆盖偏远地址 -> 直接从候选剔除%n", t.code(), t.name());
        Carrier s = carriers.get(0);
        Carrier p = carriers.get(2);
        LocalDate pay = payments.get(0).date();
        long sDays = ChronoUnit.DAYS.between(pay, signDate(pay, s));
        long pDays = ChronoUnit.DAYS.between(pay, signDate(pay, p));
        System.out.printf("  剩余候选：%s 签收 %s（%d 天，%s）；%s 签收 %s（%d 天，%s）%n",
                s.code(), D.format(signDate(pay, s)), sDays, yuan(s.baseFen()),
                p.code(), D.format(signDate(pay, p)), pDays, yuan(p.baseFen()));
        int[] promises = {4, 7};
        for (int promise : promises) {
            Carrier best = null;
            for (Carrier c : carriers) {
                if (c == t) {
                    continue;
                }
                long days = ChronoUnit.DAYS.between(pay, signDate(pay, c));
                if (days <= promise && (best == null || c.baseFen() < best.baseFen())) {
                    best = c;
                }
            }
            System.out.printf("  承诺 %d 天送达 -> 选 %s（成本 %s）%n",
                    promise, best == null ? "无（必须放宽承诺）" : best.code(),
                    best == null ? "-" : yuan(best.baseFen()));
        }
        System.out.println("  选商公式：满足承诺时效的前提下成本最低——不是永远选最快的，也不是永远选最便宜的。");

        System.out.println();
        System.out.println("【5. 承诺时效：1000 单 ETA 分布取 90 分位，赔付进预算】");
        int[] etaDays = {3, 4, 5};
        int[] counts = {850, 120, 30};
        long total = 0;
        for (int n : counts) {
            total += n;
        }
        int target = (int) Math.ceil(total * 0.9);     // 第 900 个样本
        int cum = 0;
        int promiseDays = etaDays[etaDays.length - 1];
        int lateOrders = 0;
        for (int i = 0; i < etaDays.length; i++) {
            cum += counts[i];
            System.out.printf("  ETA %d 天：%d 单（累计 %d）%n", etaDays[i], counts[i], cum);
            if (cum >= target && promiseDays == etaDays[etaDays.length - 1]) {
                promiseDays = etaDays[i];
            }
        }
        for (int i = 0; i < etaDays.length; i++) {
            if (etaDays[i] > promiseDays) {
                lateOrders += counts[i];
            }
        }
        long penaltyPerOrder = carriers.get(1).baseFen() / 10;    // 超时赔运费 10%
        System.out.printf("  90 分位 = 第 %d 个样本 -> 承诺 %d 天送达%n", target, promiseDays);
        System.out.printf("  超出承诺 %d 单（%.0f%%），每单赔运费 10%% = %s -> 赔付预算 %s 元%n",
                lateOrders, lateOrders * 100.0 / total, yuan(penaltyPerOrder),
                yuan(lateOrders * penaltyPerOrder));
        System.out.println("  承诺写中位数（3 天）有一半用户收不到；写 90 分位，超时的 3% 用赔付预算覆盖——承诺是有价格的。");
    }

    // 出库日：16:00 前当天，否则次日；仓库周日不生产
    static LocalDate outboundDate(LocalDate payDate, LocalTime payTime) {
        LocalDate d = payTime.isBefore(CUTOFF) ? payDate : payDate.plusDays(1);
        while (d.getDayOfWeek() == DayOfWeek.SUNDAY) {
            d = d.plusDays(1);
        }
        return d;
    }

    // 签收日 = 出库 + 干线 + 1 天派送；派送日撞周日且承运商不作业则顺延
    static LocalDate signDate(LocalDate payDate, Carrier c) {
        LocalDate out = outboundDate(payDate, LocalTime.of(12, 0));
        LocalDate deliver = out.plusDays(c.transitDays() + 1);
        if (!c.weekendOps() && deliver.getDayOfWeek() == DayOfWeek.SUNDAY) {
            deliver = deliver.plusDays(1);
        }
        return deliver;
    }

    static String yuan(long fen) {
        return String.format("%.2f", fen / 100.0);
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把周日规则改成「周日正常揽收派送」，重算四个支付时刻的签收日，验证 D 场景 S 承运商提前了几天。
 * 2. 双十一峰值干线 +1 天，重算 90 分位承诺时效与赔付预算，说明承诺值要不要同步收紧。
 * 3. 思考题：承诺时效越短转化越高、赔付也越多；如果手里只有「近 30 天逐单签收时长」的数据，怎么定承诺值与赔付上限？
 * ============================================================
 */
