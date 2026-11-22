/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：88-06
 * 课名：工单 SLA 与升级
 * ------------------------------------------------------------
 * 知识点：
 *   - **工单 SLA 按「优先级」分档**：**P1 1 小时响应、P2 4 小时、P3 24 小时**——**deadline = 创建时刻 + 档位 SLA**，**与 84-10 的节点 SLA 同构，只是对象从物流换成了工单**。
 *   - **扫描分级四档**：**剩余 >50% 正常、<=50% 预警、超时告警、超 2 倍升级**——**升级是超时的加倍处罚：告警催办自己，升级把工单塞给组长**。
 *   - **升级不重置 SLA**：**升级换的是处理人，不换计时起点**——**重置计时的升级会让超时被洗白**。
 *   - **升级链要有终点**：**坐席 -> 组长 -> 主管 -> 客服负责人**，**每级时限翻倍递进**，**顶格之后只能靠加人或换流程解决**。
 *   - **批量扫描周期要短**：**5 分钟一轮**，**扫描本身用「deadline 索引」只扫临近的单**——**10 万工单全量扫会把扫描服务自己扫挂（同 85-10 的教训）**。
 *   - 易错点：SLA 按创建到关闭全程算（用户等待期间也计时）；升级重置 SLA；预警与告警同级别处理；升级链无限环；扫描周期与 SLA 量级不匹配。
 * ============================================================
 */

package com.heima.ch88;

public class TicketSla {
    record Ticket(String id, int priority, long createdMinutesAgo) {
        long slaMinutes() {
            return switch (priority) {
                case 1 -> 60;          // P1 1 小时
                case 2 -> 240;         // P2 4 小时
                default -> 1440;       // P3 24 小时
            };
        }
    }

    public static void main(String[] args) {
        Ticket[] tickets = {
                new Ticket("T1", 1, 30),
                new Ticket("T2", 1, 180),
                new Ticket("T7", 1, 240),
                new Ticket("T3", 2, 300),
                new Ticket("T4", 2, 120),
                new Ticket("T5", 3, 2160),
                new Ticket("T6", 3, 3600),
                new Ticket("T8", 3, 600)};
        // 按 87-01~88-02 的优先级排列后统一扫描；now = 0（创建时刻均为「多少分钟前」）

        System.out.println("【1. SLA 档位与分级规则】");
        System.out.println("  P1 响应 1 小时；P2 4 小时；P3 24 小时");
        System.out.println("  剩余 >50% 正常；<=50% 预警；超时 <=2x 告警催办；超时 >2x 升级组长");

        System.out.println();
        System.out.println("【2. 八张工单扫描】");
        int normal = 0;
        int warn = 0;
        int alarm = 0;
        int escalate = 0;
        for (Ticket t : tickets) {
            long sla = t.slaMinutes();
            long elapsed = t.createdMinutesAgo();
            long remain = sla - elapsed;
            double ratio = elapsed * 1.0 / sla;
            String grade;
            String action;
            if (remain <= 0) {
                if (ratio > 2) {
                    grade = "升级";
                    escalate++;
                    action = "超时 " + String.format("%.1f", ratio) + "x -> 升级组长，SLA 不重置";
                } else {
                    grade = "告警";
                    alarm++;
                    action = "自动催办处理人 + 群通知";
                }
            } else if (remain * 2 <= sla) {
                grade = "预警";
                warn++;
                action = "系统提醒（剩余不足一半）";
            } else {
                grade = "正常";
                normal++;
                action = "不干预";
            }
            System.out.printf("  %-3s P%d  SLA %4d 分钟  已过 %5d  剩余 %5d  -> %-4s %s%n",
                    t.id(), t.priority(), sla, elapsed, Math.max(remain, 0), grade, action);
        }

        System.out.println();
        System.out.println("【3. 分级统计与升级链】");
        System.out.printf("  正常 %d、预警 %d、告警 %d、升级 %d（共 %d 张）%n",
                normal, warn, alarm, escalate, tickets.length);
        System.out.println("  升级链：坐席 -> 组长（超 2x）-> 主管（超 4x）-> 客服负责人（超 8x），每级时限翻倍；");
        System.out.println("  T2/T7 超时 3~4 倍升级组长，T6 超 2.5 倍也升级——升级是「超时加倍」的确定性处罚，不是临时加塞。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把「剩余 <=50% 预警」改成「剩余 <=25%」，重算分级分布，说明预警过早会让预警变成噪音。
 * 2. 给升级链加「主管超 4x 后自动拆单给二线池」，设计拆单规则并验证 SLA 不被重置。
 * 3. 思考题：P3 工单 24 小时 SLA 在大促时是否应该自动放宽到 48 小时？放宽的代价谁来背？
 * ============================================================
 */
