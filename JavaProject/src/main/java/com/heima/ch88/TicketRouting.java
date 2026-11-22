/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：88-02
 * 课名：工单分流：技能组路由
 * ------------------------------------------------------------
 * 知识点：
 *   - **分流决定「谁接、多快接」**：**问题类型映射技能组**，**金额与复诉映射优先级**——**路由表是配置不是代码**，**新增问题类型改配置不改程序**。
 *   - **三个技能组各司其职**：**一线综合组通吃常见问题**、**退款售后组管钱**、**专家投诉组管情绪与舆情**——**把投诉派给一线是最常见的升级事故源**。
 *   - **优先级三档**：**P1 投诉与大额（1 小时响应）、P2 售后（4 小时）、P3 咨询（24 小时）**——**优先级决定排队插队与 SLA 档位（88-06）**。
 *   - **提级规则要量化**：**订单金额 >= 1000 元提一级**、**同用户 30 天内第 2 次投诉进专家组**——**提级靠规则不靠坐席心情**。
 *   - **路由也要防饿死**：**P3 24 小时是上限**，**队列里超 12 小时的 P3 自动提 P2**——**没有防饿死规则，长尾咨询永远排在最后**。
 *   - 易错点：路由写死在 if-else；投诉派给一线组；提级规则拍脑袋（金额阈值不分品类）；防饿死缺失；路由变更没有灰度直接全量。
 * ============================================================
 */

package com.heima.ch88;

import java.util.List;

public class TicketRouting {
    enum Group {LINE1, REFUND, EXPERT}

    record Ticket(String id, String type, long orderFen, boolean repeatComplaint) {
        long amount() {
            return orderFen;
        }
    }

    record Route(Ticket ticket, Group group, int priority, String reason) {
    }

    static final long BIG_ORDER_FEN = 100_000L;      // 订单 >= 1000 元提一级

    static Route route(Ticket t) {
        return switch (t.type()) {
            case "投诉" -> new Route(t, Group.EXPERT, 1,
                    t.repeatComplaint() ? "投诉且 30 天内复诉 -> 专家组 P1" : "投诉 -> 专家组 P1");
            case "退款", "售后换货" -> {
                int pr = t.amount() >= BIG_ORDER_FEN ? 1 : 2;
                yield new Route(t, Group.REFUND, pr,
                        "退款售后 -> 退款组 P" + pr + (pr == 1 ? "（订单 >= 1000 元提一级）" : ""));
            }
            default -> new Route(t, Group.LINE1, 3, "咨询类 -> 一线综合组 P3");
        };
    }

    static String yuan(long fen) {
        return String.format("%.2f", fen / 100.0);
    }

    public static void main(String[] args) {
        List<Ticket> tickets = List.of(
                new Ticket("T1", "物流咨询", 20000L, false),
                new Ticket("T2", "退款", 8900L, false),
                new Ticket("T3", "投诉", 9900L, false),
                new Ticket("T4", "发票开具", 0L, false),
                new Ticket("T5", "退款", 150000L, false),
                new Ticket("T6", "物流咨询", 6600L, false),
                new Ticket("T7", "投诉", 19900L, true),
                new Ticket("T8", "售后换货", 39900L, false));

        System.out.println("【1. 技能组与路由规则】");
        System.out.println("  一线综合组：物流咨询/发票/其他 -> P3（24 小时）");
        System.out.println("  退款售后组：退款/换货 -> P2（4 小时），订单 >= 1000 元提 P1");
        System.out.println("  专家投诉组：投诉（含 30 天内复诉）-> P1（1 小时）");

        System.out.println();
        System.out.println("【2. 八张工单逐单路由】");
        java.util.List<Route> routes = new java.util.ArrayList<>();
        for (Ticket t : tickets) {
            Route r = route(t);
            routes.add(r);
            System.out.printf("  %-3s %-6s 订单 %9s  ->  %-8s P%d  %s%n",
                    t.id(), t.type(), yuan(t.amount()), r.group(), r.priority(), r.reason());
        }

        System.out.println();
        System.out.println("【3. 分流统计】");
        for (Group g : Group.values()) {
            long n = routes.stream().filter(r -> r.group() == g).count();
            System.out.printf("  %-8s %d 张%n", g, n);
        }
        for (int pr : new int[]{1, 2, 3}) {
            long n = routes.stream().filter(r -> r.priority() == pr).count();
            System.out.printf("  P%d：%d 张%n", pr, n);
        }

        System.out.println();
        System.out.println("【4. 接单顺序：优先级升序，同级先到先得】");
        routes.stream().sorted(java.util.Comparator
                        .comparingInt((Route r) -> r.priority())
                        .thenComparing(r -> r.ticket().id()))
                .forEach(r -> System.out.printf("  取 P%d：%s（%s，%s）%n",
                        r.priority(), r.ticket().id(), r.ticket().type(), r.group()));

        System.out.println();
        System.out.println("【5. 防饿死：P3 超时自动提级】");
        System.out.println("  P3 队列超 12 小时未接 -> 自动提 P2 -> 超 24 小时告警；");
        System.out.println("  T4 发票单如果 12 小时没人理，会自己变成 P2 插队——没有防饿死，长尾咨询永远排在最后。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 新增「物流破损」类型路由到退款组 P1，设计关键词命中规则并验证与「物流咨询」不冲突。
 * 2. 把大额提级阈值从 1000 元改成 500 元，重算优先级分布，观察 P1 数量变化对 SLA 达成率的影响（联动 88-06）。
 * 3. 思考题：路由表是配置，配置改错（投诉路由到一线）如何在上线前发现？配置的灰度与回滚怎么做？
 * ============================================================
 */
