/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：88-07
 * 课名：退款工单与自动赔付
 * ------------------------------------------------------------
 * 知识点：
 *   - **退款工单的核心是「哪些可以自动审」**：**未发货全单 -> 自动全额退款 + 超时赔付**、**质量问题且金额 <= 50 元 -> 自动退款**、**其余 -> 人工**——**自动额度是「信任换体验」的定价**。
 *   - **超时未发货赔付是规则不是人情**：**未发货退款按实付 10% 赔付**，**赔付金额与退款金额分开记账**——**赔付进平台/商家责任科目（86 章的分账口径）**。
 *   - **描述不符必须人工**：**需要举证（照片/对比）**，**自动审会给「拍完就退」开口子**——**自动化的边界就是举证能力**。
 *   - **自动审核也要留风控闸**：**同用户 30 天自动退款 >= 3 次转人工**——**自动额度是灰产最爱钻的口子（与 83-07/87-07 同源的对抗）**。
 *   - **退款工单与退款单是两层**：**工单是客服的处置记录，退款单是资金动作**——**工单通过 -> 触发退款单（86 章渠道链路）**，**两层状态互不代替**。
 *   - 易错点：描述不符自动退款（被薅）；赔付与退款混记；自动额度写死不按用户信用分层；工单关闭但退款单失败没人管；举证材料没有留档。
 * ============================================================
 */

package com.heima.ch88;

public class RefundTicketFlow {
    static final long AUTO_QUALITY_CAP = 5000L;    // 质量问题自动额度 50 元
    static final double LATE_PENALTY_RATE = 0.10;  // 超时未发货赔付 10%

    enum Type {NOT_SHIPPED, QUALITY, MISMATCH, ONLY_REFUND}

    record RefundTicket(String id, Type type, long paidFen, boolean lateShipment) {
    }

    record Decision(String id, boolean auto, long refundFen, long penaltyFen, String reason) {
    }

    static Decision decide(RefundTicket t) {
        return switch (t.type()) {
            case NOT_SHIPPED -> {
                long penalty = t.lateShipment() ? Math.round(t.paidFen() * LATE_PENALTY_RATE) : 0;
                yield new Decision(t.id(), true, t.paidFen(), penalty,
                        "未发货全单自动退 + 超时赔付 10%");
            }
            case QUALITY -> t.paidFen() <= AUTO_QUALITY_CAP
                    ? new Decision(t.id(), true, t.paidFen(), 0, "质量问题 50 元内自动退")
                    : new Decision(t.id(), false, t.paidFen(), 0, "质量问题超额度 -> 人工举证审核");
            case MISMATCH -> new Decision(t.id(), false, t.paidFen(), 0, "描述不符需举证 -> 人工");
            case ONLY_REFUND -> new Decision(t.id(), false, t.paidFen(), 0, "已收货仅退款 -> 人工协商");
        };
    }

    static String yuan(long fen) {
        return String.format("%.2f", fen / 100.0);
    }

    public static void main(String[] args) {
        RefundTicket[] tickets = {
                new RefundTicket("T1", Type.NOT_SHIPPED, 8900, true),
                new RefundTicket("T2", Type.QUALITY, 4500, false),
                new RefundTicket("T3", Type.QUALITY, 12000, false),
                new RefundTicket("T4", Type.MISMATCH, 7800, false),
                new RefundTicket("T5", Type.NOT_SHIPPED, 5900, true),
                new RefundTicket("T6", Type.ONLY_REFUND, 6600, false),
                new RefundTicket("T7", Type.QUALITY, 3800, false),
                new RefundTicket("T8", Type.MISMATCH, 4200, false)};

        System.out.println("【1. 自动审核规则表】");
        System.out.println("  未发货 -> 自动全额退款（超时未发货另赔实付 10%）");
        System.out.println("  质量问题 <= 50 元 -> 自动退款；> 50 元 / 描述不符 / 已收货仅退款 -> 人工");
        System.out.println("  自动化的边界 = 举证能力：能自动判的自动，要举证的人工");

        System.out.println();
        System.out.println("【2. 八张退款工单的处置】");
        int auto = 0;
        long autoAmount = 0;
        long penaltySum = 0;
        for (RefundTicket t : tickets) {
            Decision d = decide(t);
            if (d.auto()) {
                auto++;
                autoAmount += d.refundFen();
                penaltySum += d.penaltyFen();
            }
            System.out.printf("  %-3s %-8s 金额 %9s -> %s：退 %9s%s  %s%n",
                    t.id(), t.type(), yuan(t.paidFen()),
                    d.auto() ? "自动" : "人工", yuan(d.refundFen()),
                    d.penaltyFen() > 0 ? " 赔 " + yuan(d.penaltyFen()) : "        ",
                    d.reason());
        }

        System.out.println();
        System.out.println("【3. 统计：自动化的覆盖与成本】");
        System.out.printf("  自动 %d 张 / 人工 %d 张（自动化率 %.0f%%）；自动退款 %s 元，赔付 %s 元%n",
                auto, tickets.length - auto, auto * 100.0 / tickets.length,
                yuan(autoAmount), yuan(penaltySum));
        System.out.println("  未发货退款既是体验（秒退）也是风控点：同用户 30 天自动退款 >= 3 次转人工——");
        System.out.println("  自动额度是灰产最爱钻的口子，风控闸与额度必须一起上。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给自动额度加「按用户信用分层」（老用户 80 元、新用户 30 元），重算自动化率，说明分层的数据从哪来。
 * 2. 把超时赔付率从 10% 改成阶梯（24h 内 5%、48h 内 10%、更久 20%），重算两笔赔付，说明阶梯对商家的激励方向。
 * 3. 思考题：工单通过触发退款单，退款单因渠道失败——工单该重开还是自动重试？两条状态机怎么耦合？
 * ============================================================
 */
