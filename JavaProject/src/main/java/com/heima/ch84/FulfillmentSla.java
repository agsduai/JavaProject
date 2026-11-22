/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：84-10
 * 课名：履约 SLA 与超时干预
 * ------------------------------------------------------------
 * 知识点：
 *   - **SLA 是「节点间的时间预算」**：**每个节点的 deadline = 上一个节点实际时刻 + 该环节 SLA**，**链上任何一环超时都是这张单超时**——**不存在「平均不超时」**。
 *   - **超时分级决定干预成本**：**剩余 < 25% 预警（系统催办）、超时 ≤ 2× 告警（自动催办 + 群通知）、超时 > 2× 干预（人工介入）**——**级别越高人工越贵，别把所有超时都抛给人**。
 *   - **准时率的口径是「已到期节点」**：**没到 deadline 的节点不许进分母**，**否则在途单会把准时率刷高**——**口径错了，优化方向就错了**。
 *   - **瓶颈定位看准时率最低的环节**：**出库准时率 77.8% 说明仓是瓶颈**，**去催快递没用**——**SLA 数据的价值就是把「物流慢」定位到「哪个环节慢」**。
 *   - **干预队列按「超时倍数」排序**：**倍数越高越可能丢件客诉**，**人工队列永远先处理倍数最大的**，**而不是先到先处理**。
 *   - 易错点：deadline 用支付时刻起算而不是上一节点时刻；把未到期节点算进准时率分母；告警全抛人工导致干预队列爆炸；SLA 收紧了没同步改赔付规则。
 * ============================================================
 */

package com.heima.ch84;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class FulfillmentSla {
    // 节点链：times[i] 为空表示该节点还没发生；SLA[i] 是「上一节点 -> 本节点」的时间预算
    record FOrder(String id, LocalDateTime pay, LocalDateTime out, LocalDateTime pickup,
                  LocalDateTime linehaul, LocalDateTime dispatch, LocalDateTime sign) {
        LocalDateTime[] times() {
            return new LocalDateTime[]{out, pickup, linehaul, dispatch, sign};
        }
    }

    static final String[] NODES = {"出库", "揽收", "干线", "派送", "签收"};
    static final int[] SLA_HOURS = {12, 8, 24, 48, 24};
    static final DateTimeFormatter F = DateTimeFormatter.ofPattern("MM-dd HH:mm");

    public static void main(String[] args) {
        List<FOrder> orders = List.of(
                new FOrder("P1", t(20, 10, 0), t(20, 20, 0), null, null, null, null),
                new FOrder("P2", t(20, 12, 0), t(21, 3, 0), t(21, 10, 0), null, null, null),
                new FOrder("P3", t(20, 14, 0), t(21, 0, 0), t(21, 8, 0), t(21, 18, 0), null, null),
                new FOrder("P4", t(20, 22, 30), t(21, 8, 0), t(21, 13, 0), t(21, 16, 30), t(21, 17, 30), null),
                new FOrder("P5", t(21, 9, 0), null, null, null, null, null),
                new FOrder("P6", t(20, 20, 0), t(21, 6, 0), t(21, 12, 0), null, null, null),
                new FOrder("P7", t(20, 8, 0), t(20, 9, 30), t(20, 14, 0), t(21, 2, 0), null, null),
                new FOrder("P8", t(19, 20, 0), t(19, 23, 0), t(20, 5, 0), t(20, 12, 0), t(21, 6, 0), null),
                new FOrder("P9", t(20, 7, 0), t(20, 22, 0), null, null, null, null),
                new FOrder("P10", t(20, 10, 0), t(20, 16, 0), t(20, 20, 0), t(21, 2, 0), null, null));
        LocalDateTime now = t(22, 12, 0);

        System.out.println("【1. SLA 表与分级规则（扫描时刻 " + F.format(now) + "）】");
        for (int i = 0; i < NODES.length; i++) {
            String prev = i == 0 ? "支付" : NODES[i - 1];
            System.out.printf("  %s -> %-4s %2d 小时%n", prev, NODES[i], SLA_HOURS[i]);
        }
        System.out.println("  分级：未到期且剩余 >25% 正常；剩余 <=25% 预警；超时 <=2x 告警；超时 >2x 干预。");
        System.out.println("  deadline 一律从「上一节点实际时刻」起算，不是从支付时刻——节点晚了，后面全部顺延。");

        System.out.println();
        System.out.println("【2. 10 张在途单扫描明细】");
        System.out.printf("  %-4s %-6s %-6s %-12s %-11s %-7s %s%n",
                "单号", "已完成", "待办", "deadline", "剩余/超时", "倍数", "级别");
        List<double[]> rank = new ArrayList<>();
        for (FOrder o : orders) {
            LocalDateTime[] ts = o.times();
            int k = -1;
            for (int i = 0; i < ts.length; i++) {
                if (ts[i] != null) {
                    k = i;
                }
            }
            int next = k + 1;
            LocalDateTime last = k < 0 ? o.pay() : ts[k];
            LocalDateTime deadline = last.plusHours(SLA_HOURS[k + 1]);
            long overdueMin = Duration.between(deadline, now).toMinutes();
            long remainMin = -overdueMin;
            double multiple = 0;
            String grade;
            if (overdueMin > 0) {
                multiple = overdueMin / (double) (SLA_HOURS[k + 1] * 60);
                grade = multiple > 2 ? "干预" : "告警";
                System.out.printf("  %-4s %-6s %-6s %-12s 超 %6.1fh  %.2f    %s%n",
                        o.id(), k < 0 ? "支付" : NODES[k], NODES[next], F.format(deadline),
                        overdueMin / 60.0, multiple, grade);
            } else {
                double ratio = remainMin / (double) (SLA_HOURS[k + 1] * 60);
                grade = ratio > 0.25 ? "正常" : "预警";
                System.out.printf("  %-4s %-6s %-6s %-12s 剩 %6.1fh  %.2f    %s%n",
                        o.id(), k < 0 ? "支付" : NODES[k], NODES[next], F.format(deadline),
                        remainMin / 60.0, ratio, grade);
            }
            rank.add(new double[]{multiple, overdueMin > 0 ? 1 : 0, orders.indexOf(o)});
        }

        System.out.println();
        System.out.println("【3. 干预队列按超时倍数降序，告警单自动催办】");
        rank.sort(Comparator.comparingDouble((double[] a) -> a[0]).reversed());
        for (double[] r : rank) {
            FOrder o = orders.get((int) r[2]);
            LocalDateTime[] ts = o.times();
            int k = -1;
            for (int i = 0; i < ts.length; i++) {
                if (ts[i] != null) {
                    k = i;
                }
            }
            int next = k + 1;
            String action = switch (next) {
                case 0 -> "催仓出库";
                case 1 -> "催揽收";
                case 2 -> "干线中转查询";
                case 3 -> "催派送";
                default -> "催签收回传";
            };
            if (r[1] > 0 && r[0] > 2) {
                System.out.printf("  [干预] %s：超时 %.2f 倍，缺 %s -> %s + 升级仓库群/承运商群%n",
                        o.id(), r[0], NODES[next], action);
            } else if (r[1] > 0) {
                System.out.printf("  [告警] %s：超时 %.2f 倍，缺 %s -> 自动催办：%s%n",
                        o.id(), r[0], NODES[next], action);
            }
        }
        System.out.println("  人工只处理「干预」级（本例 2 张），告警单系统自动催办——全部抛给人工，队列必然爆炸。");

        System.out.println();
        System.out.println("【4. 节点准时率：已完成的节点里，哪个环节最差】");
        for (int i = 0; i < NODES.length; i++) {
            int done = 0;
            int violate = 0;
            List<String> bad = new ArrayList<>();
            for (FOrder o : orders) {
                LocalDateTime[] ts = o.times();
                if (ts[i] == null) {
                    continue;
                }
                LocalDateTime prev = i == 0 ? o.pay() : ts[i - 1];
                done++;
                double hours = Duration.between(prev, ts[i]).toMinutes() / 60.0;
                if (hours > SLA_HOURS[i]) {
                    violate++;
                    bad.add(o.id() + "（" + String.format("%.1fh", hours) + "）");
                }
            }
            if (done == 0) {
                System.out.printf("  %s -> %-4s 已完成 0 单，暂不参与排名%n", i == 0 ? "支付" : NODES[i - 1], NODES[i]);
                continue;
            }
            System.out.printf("  %s -> %-4s 已完成 %d 单，违约 %d 单，准时率 %.1f%% %s%n",
                    i == 0 ? "支付" : NODES[i - 1], NODES[i], done, violate,
                    (done - violate) * 100.0 / done,
                    bad.isEmpty() ? "" : "违约：" + String.join(" ", bad));
        }
        System.out.println("  出库准时率最低 -> 仓是瓶颈：去催承运商没用，扩产能或降预测才是对症的药。");

        System.out.println();
        System.out.println("【5. 口径红线：已到期未完成是违约，未到期不是】");
        int dueNotDone = 0;
        for (FOrder o : orders) {
            LocalDateTime[] ts = o.times();
            int k = -1;
            for (int i = 0; i < ts.length; i++) {
                if (ts[i] != null) {
                    k = i;
                }
            }
            LocalDateTime last = k < 0 ? o.pay() : ts[k];
            if (now.isAfter(last.plusHours(SLA_HOURS[k + 1]))) {
                dueNotDone++;
                int next = k + 1;
                System.out.printf("  %s：%s 节点已到期 %s 未完成 -> 计入违约清单%n",
                        o.id(), NODES[next], F.format(last.plusHours(SLA_HOURS[k + 1])));
            }
        }
        System.out.printf("  已到期未完成 %d 张；准时率分母只算「已完成」的节点，在途单不进分母%n", dueNotDone);
        System.out.println("  把在途单算进分母，准时率会被稀释成好看但无意义的数字——口径错了，优化方向就错了。");
    }

    static LocalDateTime t(int day, int h, int m) {
        return LocalDateTime.of(2026, 11, day, h, m);
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把干线 SLA 从 48 小时收紧到 36 小时，重算扫描结果，观察哪些单从正常变预警、干预队列怎么变。
 * 2. 给扫描加「节假日顺延」（deadline 落在 11-23 假期则 +24h），说明哪些单的级别会变、这个规则会不会被滥用。
 * 3. 思考题：扫描周期 5 分钟、10 万在途单，全量扫还是只扫「临近 deadline 的单」？说出索引怎么建、扫描风暴怎么防。
 * ============================================================
 */
