/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：89-07
 * 课名：流失预警与挽留
 * ------------------------------------------------------------
 * 知识点：
 *   - **流失预警在「用户还没走」时发出**：**等状态机判到「流失」（89-06）就晚了**，**预警看的是活跃度的「衰减斜率」**——**预警的价值全在提前量**。
 *   - **衰减用加权滑动窗口**：**本周 ×4、上周 ×2、前周 ×1、大前周 ×0.5**——**越近的周权重越大**，**衰减斜率比单周绝对值灵敏**。
 *   - **预警分 = (基线 − 当前加权) / 基线**：**>=50% 高危、30%~50% 中危、<30% 正常**——**阈值与 87-09 告警同一套分级哲学**。
 *   - **预警分绑动作分级**：**高危 -> 挽留券 + 人工关怀（联动 89-05 重要挽留）**、**中危 -> 触达（89-08 频控内）**、**正常不打扰**——**动作成本随危险程度递增**。
 *   - **挽留要闭环复盘**：**发券后 30 天内是否回流**——**挽留成功率是挽留券预算的验收标准，发券不跟踪等于白送**。
 *   - 易错点：用登录活跃代替购买活跃；窗口权重全 1（斜率看不见）；预警阈值一刀切；挽留券无预算控制；发券后不跟踪回流。
 * ============================================================
 */

package com.heima.ch89;

public class ChurnAlert {
    static final double[] WEIGHTS = {0.5, 1, 2, 4};   // 大前周 -> 本周（索引 0 = 4 周前）

    record User(String id, double[] weeklyActive) {
        double weighted() {
            double s = 0;
            for (int i = 0; i < weeklyActive.length; i++) {
                s += weeklyActive[i] * WEIGHTS[i];
            }
            return s;
        }

        // 基线 = 前 3 周（历史稳定期）的平均活跃 × 7.5 权重和
        double baseline() {
            double avg = (weeklyActive[0] + weeklyActive[1] + weeklyActive[2]) / 3.0;
            return avg * 7.5;
        }
    }

    static String gradeOf(double alertScore) {
        return alertScore >= 0.5 ? "高危" : alertScore >= 0.3 ? "中危" : "正常";
    }

    public static void main(String[] args) {
        User[] users = {
                new User("U1", new double[]{10, 10, 10, 10}),   // 稳定
                new User("U2", new double[]{10, 10, 10, 2}),    // 本周骤降
                new User("U3", new double[]{10, 10, 3, 1}),     // 持续衰减
                new User("U4", new double[]{0, 0, 0, 0})};      // 已无活跃

        System.out.println("【1. 加权滑动窗口：本周 ×4、上周 ×2、前周 ×1、大前周 ×0.5（Σ权重 7.5）】");
        System.out.println("  基线 = 前 3 周平均活跃 × 7.5；预警分 = (基线 − 当前加权) / 基线；>=50% 高危、30%~50% 中危、<30% 正常");

        System.out.println();
        System.out.println("【2. 四个用户的衰减预警】");
        for (User u : users) {
            double cur = u.weighted();
            double base = u.baseline();
            double alert = base <= 0 ? 1.0 : (base - cur) / base;
            String grade = gradeOf(alert);
            String action = switch (grade) {
                case "高危" -> "挽留券 + 人工关怀（联动 89-05 重要挽留）";
                case "中危" -> "定向触达（89-08 频控内 push）";
                default -> "不打扰";
            };
            System.out.printf("  %-3s 四周活跃 %-20s 加权 %.1f / 基线 %.1f -> 预警分 %.0f%% %s | %s%n",
                    u.id(), java.util.Arrays.toString(u.weeklyActive()), cur, base,
                    alert * 100, grade, action);
        }
        System.out.println("  U4 基线为 0（四周全无活跃）-> 预警分 100%，但走 89-06 状态机判「流失」更准确；");

        System.out.println();
        System.out.println("【3. 挽留闭环：发券后 30 天跟踪回流】");
        System.out.println("  U3 持续衰减判高危 -> 发挽留券 -> 30 天内回流算挽留成功，未回流记挽留失败；");
        System.out.println("  挽留成功率 = 成功 / 发券数 —— 它是挽留券预算的验收标准，与 82 章实验口径对齐（对照组不发券）。");
        System.out.println("  没有回流跟踪的挽留券 = 白送折扣：预算在烧，效果没人知道。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把权重改成 {1,1,1,3}（本周只放大 3 倍），重算四人预警分，观察斜率灵敏度怎么变。
 * 2. 给高危挽留加「预算闸」（本周挽留券预算 1000 元，超额转中危动作），设计预算扣减与超额分流。
 * 3. 思考题：预警分高的用户可能只是「买完了该买的」（耐用品），挽留券反而赔本——怎么把品类周期纳入预警？
 * ============================================================
 */
