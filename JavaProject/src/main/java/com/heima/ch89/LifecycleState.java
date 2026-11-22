/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：89-06
 * 课名：用户生命周期状态机
 * ------------------------------------------------------------
 * 知识点：
 *   - **生命周期是「距最近一次购买天数」驱动的状态机**：**新客（注册 <=30 天）-> 活跃（30 天内有购）-> 沉睡（31~90 天无购）-> 流失（>90 天无购）-> 召回（流失后复购）**——**每个状态都有明确的判定窗口**。
 *   - **窗口阈值随品类调**：**快消 30/90 天、家电 90/365 天**——**阈值是运营口径进配置**，**写死会让家电用户集体「流失」**。
 *   - **召回是状态机里最有价值的一条边**：**流失 -> 召回 -> 回流活跃**，**召回用户 LTV 往往高于新客**——**召回成本 < 获客成本，这是会员体系的经济学根基**。
 *   - **状态判定用规则不用 ML**：**窗口规则可解释、可复算**，**先规则后模型**——**运营要能看懂为什么这个用户被判流失**。
 *   - **状态变化触发事件**：**进入沉睡 -> 触达（89-08）**、**流失 -> 挽留（89-07）**、**召回 -> 奖励**——**状态机 + 事件 = 运营自动化**。
 *   - 易错点：窗口写死不分品类；状态互斥规则打架（新客又沉睡）；召回没奖励（白回来一次）；状态变化不发事件；用登录活跃代替购买活跃。
 * ============================================================
 */

package com.heima.ch89;

public class LifecycleState {
    enum State {NEW, ACTIVE, SLEEPING, LOST, REACTIVATED}

    static final int NEW_WINDOW = 30;
    static final int SLEEP_DAYS = 30;      // 31~90 天无购 -> 沉睡
    static final int LOST_DAYS = 90;       // >90 天无购 -> 流失

    // 按注册天数、最近购买天数与流失历史判定状态（规则可解释、可复算）
    static State of(int daysSinceRegister, int daysSinceBuy, boolean wasLostBefore) {
        if (daysSinceRegister <= NEW_WINDOW) {
            return State.NEW;
        }
        if (wasLostBefore && daysSinceBuy <= SLEEP_DAYS) {
            return State.REACTIVATED;              // 流失后复购：召回
        }
        if (daysSinceBuy <= SLEEP_DAYS) {
            return State.ACTIVE;
        }
        if (daysSinceBuy <= LOST_DAYS) {
            return State.SLEEPING;
        }
        return State.LOST;
    }

    public static void main(String[] args) {
        Object[][] users = {
                {"U1", 10, 5, false},     // 注册 10 天，5 天前首购 -> 新客
                {"U2", 200, 8, false},    // 老用户，8 天前购买 -> 活跃
                {"U3", 400, 45, false},   // 45 天无购买 -> 沉睡
                {"U4", 800, 120, false},  // 120 天无购买 -> 流失
                {"U5", 900, 1, true}};    // 流失后昨天复购 -> 召回;
        System.out.println("【1. 判定规则：新客 30 天、活跃 <=30 天、沉睡 31~90 天、流失 >90 天、流失后复购 = 召回】");
        for (Object[] u : users) {
            State s = of((int) u[1], (int) u[2], (boolean) u[3]);
            System.out.printf("  %-3s 注册 %3d 天、最近购买 %3d 天前、流失历史 %s -> %s%n",
                    u[0], u[1], u[2], (boolean) u[3] ? "有" : "无", s);
        }

        System.out.println();
        System.out.println("【2. 状态迁移与触发事件】");
        System.out.println("  新客 -> 活跃（首购）：发「首购礼」（87-05 潜力新客联动）");
        System.out.println("  活跃 -> 沉睡（31 天无购）：触发沉睡触达（89-08 频控内）；");
        System.out.println("  沉睡 -> 流失（91 天无购）：转入挽留池（89-07 流失预警）；");
        System.out.println("  流失 -> 召回（复购）：发召回奖励 + 记录召回成本（与获客成本对比）。");

        System.out.println();
        System.out.println("【3. 召回的经济学：召回成本 < 获客成本】");
        double cac = 120;                                  // 获客成本 120 元/人
        double recallCost = 30;                            // 召回成本（挽留券 + 触达）
        double ltvOfRecall = 2600;                         // 召回用户后续 LTV
        System.out.printf("  获客 %.0f 元/人 vs 召回 %.0f 元/人：召回便宜 %.0f%%；召回 LTV %.0f 元 -> ROI %.1f%n",
                cac, recallCost, (1 - recallCost / cac) * 100, ltvOfRecall, ltvOfRecall / recallCost);
        System.out.println("  所以状态机里最值钱的边是「流失 -> 召回」：运营资源应该向这条边倾斜。");

        System.out.println();
        System.out.println("【4. 状态变化必须发事件】");
        System.out.println("  活跃 -> 沉睡：事件 SLEEPING_IN -> 触达系统订阅；");
        System.out.println("  流失 -> 召回：事件 REACTIVATED -> 权益系统发奖励；");
        System.out.println("  状态机 + 领域事件 = 运营自动化（78 章事件驱动架构在会员域的落地）。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把窗口改成家电口径（90/365 天），重算五人状态，观察谁从「流失」变「沉睡」。
 * 2. 给状态机加「暂停」（用户主动注销）状态，设计迁入迁出规则与数据保留策略（联动 68 章隐私）。
 * 3. 思考题：召回奖励发完用户又流失（二次流失）——第二次召回还给奖励吗？递减策略怎么设计？
 * ============================================================
 */
