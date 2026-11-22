/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：91-03
 * 课名：漏斗分析
 * ------------------------------------------------------------
 * 知识点：
 *   - **漏斗 = 有序步骤的用户计数**：**浏览 -> 点击 -> 下单 -> 支付**，**每步的用户必须「有序且在窗口内」完成**——**只数事件数不数用户数，漏斗会虚高**。
 *   - **窗口语义决定口径**：**从首步起 24 小时内完成后续步骤**，**超窗的用户不计入下一步**——**无窗口的漏斗会把昨天的点击算进今天的转化**。
 *   - **转化率与全程转化率分开看**：**相邻步转化率定位「哪一步流失最多」**，**全程转化率回答「整体好不好」**——**步间流失最大的那一步才是优化点**。
 *   - **按维度下钻才有行动**：**同一漏斗按渠道拆开**，**流失点可能完全不同**——**合计漏斗的流失是平均数幻觉（86-10 同理）**。
 *   - **漏斗步骤依赖埋点四层**（91-01）：**某层埋点缺失，漏斗就在那里「归零」**——**漏斗异常先查埋点再查产品**。
 *   - 易错点：数事件数不数用户数；无窗口口径；步骤顺序不校验（支付先于浏览也算）；下钻维度缺失；漏斗步骤与埋点层级脱节。
 * ============================================================
 */

package com.heima.ch91;

public class FunnelAnalysis {
    record User(String id, String channel, long viewTs, long clickTs, long orderTs, long payTs) {
        // ts 为 0 表示该步未发生；漏斗要求有序且非零
    }

    static final long WINDOW_MILLIS = 24 * 3600000L;   // 首步起 24 小时窗口

    static boolean reached(User u, int step) {
        long[] ts = {u.viewTs(), u.clickTs(), u.orderTs(), u.payTs()};
        if (ts[0] == 0) {
            return false;
        }
        for (int k = 1; k <= step; k++) {
            if (ts[k] == 0 || ts[k] < ts[k - 1] || ts[k] - ts[0] > WINDOW_MILLIS) {
                return false;
            }
        }
        return true;
    }

    public static void main(String[] args) {
        // 1000 个用户的确定性样本：渠道 A 400 人（强），渠道 B 600 人（弱）
        User[] users = new User[1000];
        long base = 1_700_000_000_000L;
        for (int i = 0; i < 1000; i++) {
            boolean isA = i < 400;
            String ch = isA ? "A" : "B";
            int idx = isA ? i : i - 400;
            long view = base + i * 60_000L;
            long click = (isA && idx < 300 || !isA && idx < 320) ? view + 600_000L : 0;
            long order = (isA && idx < 160 || !isA && idx < 150) ? view + 3_600_000L : 0;
            long pay = (isA && idx < 130 || !isA && idx < 110) ? view + 7_200_000L : 0;
            users[i] = new User("u" + i, ch, view, click, order, pay);
        }

        String[] steps = {"浏览详情", "点击商品", "提交订单", "支付成功"};

        System.out.println("【1. 合计漏斗：1000 用户，窗口 24 小时，步骤有序】");
        for (int step = 0; step < steps.length; step++) {
            int count = 0;
            for (User u : users) {
                if (reached(u, step)) {
                    count++;
                }
            }
            double conv = step == 0 ? 100 : count * 100.0 / countOfStep(users, step - 1);
            System.out.printf("  %d. %-6s %4d 人（%.1f%%）%s%n", step + 1, steps[step], count, conv,
                    step == 0 ? "" : " <- 上一步 " + String.format("%.1f%%", conv) + " 流失 " + String.format("%.0f%%", 100 - conv));
        }
        System.out.println("  【2】口径：数「用户数」且要求步骤有序（支付先于浏览不算）、24 小时窗口内完成；");
        System.out.println("  全程转化率 = 240 / 1000 = 24.0%。");

        System.out.println();
        System.out.println("【3. 按渠道下钻：合计漏斗的流失是平均数幻觉】");
        for (String ch : new String[]{"A", "B"}) {
            int c0 = 0, c1 = 0, c2 = 0, c3 = 0;
            for (User u : users) {
                if (!u.channel().equals(ch)) {
                    continue;
                }
                c0 += reached(u, 0) ? 1 : 0;
                c1 += reached(u, 1) ? 1 : 0;
                c2 += reached(u, 2) ? 1 : 0;
                c3 += reached(u, 3) ? 1 : 0;
            }
            System.out.printf("  渠道 %s：浏览 %d -> 点击 %d（%.0f%%）-> 下单 %d -> 支付 %d，全程 %.1f%%%n",
                    ch, c0, c1, c1 * 100.0 / c0, c2, c3, c3 * 100.0 / c0);
        }
        System.out.println("  渠道 A 点击率 75%、渠道 B 53%——流失主因在 B 的「浏览 -> 点击」，合计漏斗看不出这一层。");

        System.out.println();
        System.out.println("【4. 行动结论】");
        System.out.println("  步间流失最大的一段是「点击 -> 下单」（50% 流失）-> 优化下单流程而非详情页；");
        System.out.println("  渠道 B 的点击转化差 -> 排查 B 渠道落地页与人群匹配——漏斗的终点是行动清单，不是报表。");
    }

    static int countOfStep(User[] users, int step) {
        int n = 0;
        for (User u : users) {
            if (reached(u, step)) {
                n++;
            }
        }
        return n;
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把窗口从 24 小时改成 1 小时，重算漏斗，观察哪些用户被窗口挤出、口径变化怎么解释给运营。
 * 2. 新增第 5 步「确认收货」，设计埋点与漏斗扩展，验证五步漏斗的步间转化率。
 * 3. 思考题：漏斗步骤可以「跳步」吗（详情页直接下单）？跳步用户算到达哪一步？两种口径各有什么问题？
 * ============================================================
 */
