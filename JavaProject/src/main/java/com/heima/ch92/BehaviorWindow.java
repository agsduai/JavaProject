/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：92-04
 * 课名：行为标签滚动统计（近 N 天窗口）
 * ------------------------------------------------------------
 * 知识点：
 *   - **行为标签来自滚动窗口**：**近 30 天登录次数、近 7 天下单金额、近 90 天客单价**——**窗口在变，标签在变**。
 *   - **滑动窗口 vs 快照**：**滑动窗口要存明细（或按天预聚合）**，**不能只存一个总数**——**否则「今天」进不来、「第 N+1 天」出不去**。
 *   - **按天预聚合再滚动求和**：**每日一个桶（days[]），窗口求和 = 当前窗口内桶之和**（与 91-09 预聚合同源）——**新的一天把最旧一天踢出窗口**。
 *   - **窗口要「左闭右开」语义明确**：**近 N 天 = [今天-N+1, 今天]**——**不写清边界，离线与实时对不上**。
 *   - **行为标签要带窗口标注**：**`login_cnt_30d`、`gmv_7d` 这种名字把口径写进标签名**——**换窗口就换标签名，别覆盖旧标签**。
 *   - 易错点：只存累计值；窗口边界不清；离线与实时窗口定义不一致；换窗口覆盖旧标签导致历史不可回放。
 * ============================================================
 */

package com.heima.ch92;

import java.util.Arrays;

public class BehaviorWindow {
    // 近 30 天每日登录次数，天数从 0（今天）到 29（29 天前）
    static long[] loginByDay = new long[30];
    static int today = 0; // 今天对应的桶下标

    public static void main(String[] args) {
        System.out.println("【1. 按天预聚合：每天一个桶，滚动窗口求和】");
        System.out.println("  初始：近 30 天登录 0 次");
        System.out.println("  近30天登录 = " + windowSum(30));

        System.out.println();
        System.out.println("【2. 每天新增行为：新的一天进来，最旧一天出去】");
        // 第 0 天到今天逐步积累（前 5 天每天登录 3 次）
        for (int d = 0; d < 5; d++) {
            addLogin(3);
        }
        System.out.println("  前 5 天每天登录 3 次后：近30天登录 = " + windowSum(30));

        System.out.println();
        System.out.println("【3. 窗口长度不同，口径不同】");
        System.out.println("  近 7 天登录 = " + windowSum(7));
        System.out.println("  近 30 天登录 = " + windowSum(30));

        System.out.println();
        System.out.println("【4. 滚动 30 天后，旧桶被自然淘汰】");
        // 快速推进 30 天，每一天登录 3 次
        for (int d = 5; d < 35; d++) {
            addLogin(3);
        }
        System.out.println("  连续 35 天每天登录 3 次后：近30天登录 = " + windowSum(30));
        System.out.println("  应等于 30*3=90（第 0~4 天的 5 天已滑出窗口，被淘汰）");
    }

    static void addLogin(long cnt) {
        today = (today + 1) % loginByDay.length; // 新的一天
        loginByDay[today] = cnt;                 // 覆盖最旧一天（环形数组天然淘汰）
    }

    static long windowSum(int n) {
        long sum = 0;
        for (int i = 0; i < n; i++) {
            int idx = (today - i + loginByDay.length) % loginByDay.length;
            sum += loginByDay[idx];
        }
        return sum;
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把「登录次数」改成「近 7 天下单金额（分）」，用环形数组实现 addOrder(long fen)，并校验窗口淘汰后金额正确。
 * 2. 实现「近 90 天客单价 = 近 90 天金额 / 近 90 天订单数」，注意除零保护与整除精度。
 * 3. 思考题：环形数组「覆盖最旧桶」与「按天存历史再求和」各有什么取舍？离线 T+1 为什么不直接用环形数组？
 * ============================================================
 */
