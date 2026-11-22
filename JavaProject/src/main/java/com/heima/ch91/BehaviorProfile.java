/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：91-07
 * 课名：行为特征与用户分群
 * ------------------------------------------------------------
 * 知识点：
 *   - **行为特征是分层的原料**：**89-05 用 RFM（交易侧）**，**本课用行为侧**：**浏览深度、会话时长、活跃时段、品类偏好**——**交易之前的行为先变化**。
 *   - **特征从 Session 聚合**：**每会话深度/时长、每用户日均会话数**——**特征必须可解释**，**不可解释的特征进了分群也没法出策略**。
 *   - **活跃时段是触达的依据**：**用户分时段活跃直方图**——**push 发在该用户的活跃时段（89-08 频控内的优先级）**。
 *   - **行为分群与 RFM 互补**：**RFM 管「值多少钱」，行为分群管「怎么触达」**——**两套分群交叉才有完整策略**。
 *   - **特征有新鲜度**：**90 天前的行为特征过期**，**特征窗口与分层窗口对齐**（89-05 的滚动思想）。
 *   - 易错点：特征不可解释；行为分群替代 RFM（互补不是替代）；特征无窗口；活跃时段用全站平均不用个人；分群结果不落库没法做触达。
 * ============================================================
 */

package com.heima.ch91;

import java.util.Arrays;
import java.util.List;

public class BehaviorProfile {
    // 24 小时活跃直方图：每个时段的会话数
    record Profile(String id, int sessions, double avgDepth, double avgMinutes,
                   int peakHour, double[] hourHist, String favoriteCategory) {
    }

    public static void main(String[] args) {
        List<Profile> profiles = List.of(
                new Profile("u1", 14, 6.2, 8.5, 21, hist(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 2, 1, 0, 0, 0, 0, 3, 4, 5, 6, 5, 2), "服饰"),
                new Profile("u2", 3, 2.1, 1.5, 12, hist(0, 0, 0, 0, 0, 1, 3, 2, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0), "食品"),
                new Profile("u3", 22, 9.8, 15.0, 22, hist(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 2, 3, 4, 6, 8, 7, 3), "数码"));

        System.out.println("【1. 行为特征表：从 Session 聚合（每用户）】");
        System.out.printf("  %-4s %6s %8s %8s %8s %8s %8s%n", "用户", "会话数", "平均深度", "平均时长", "活跃峰值", "偏好品类", "特征标签");
        for (Profile p : profiles) {
            String tag = tagOf(p);
            System.out.printf("  %-4s %6d %8.1f %8.1f %7d:00 %8s %8s%n",
                    p.id(), p.sessions(), p.avgDepth(), p.avgMinutes(), p.peakHour(),
                    p.favoriteCategory(), tag);
        }

        System.out.println();
        System.out.println("【2. 特征 -> 分群 -> 触达动作（与 89-05 RFM 交叉）】");
        System.out.println("  u1：夜猫型 + 深度浏览 + 服饰 -> push 发在 21~23 点，推服饰新品（RFM 是金卡则叠加专属券）");
        System.out.println("  u2：午休浅逛 + 食品 -> 短文案轻触达，推食品秒杀（浅逛用户不做长图文）");
        System.out.println("  u3：深夜重度 + 数码 -> 大促预售提醒（89-11 的会员冲刺优先人群）");

        System.out.println();
        System.out.println("【3. 特征新鲜度：行为窗口 90 天滚动】");
        System.out.println("  特征按 90 天滚动窗口计算（与 89-02 成长值同一滚动思想）——90 天前的时段偏好不代表今天；");
        System.out.println("  特征新鲜度过期 -> 分群自动重新计算，触达策略跟着刷新。");
    }

    static double[] hist(int... values) {
        return Arrays.stream(values).asDoubleStream().toArray();
    }

    static String tagOf(Profile p) {
        if (p.sessions >= 15 && p.avgDepth >= 6) {
            return "重度浏览";
        }
        if (p.avgMinutes <= 3) {
            return "浅逛用户";
        }
        return "中度用户";
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给 Profile 加「品类偏好占比」字段（三品类会话占比），设计分群标签并验证 u1 的服饰偏好占比。
 * 2. 把活跃时段改成「工作日/周末」两张直方图，讨论工作日 push 与周末 push 的时段策略差异。
 * 3. 思考题：行为特征与 RFM 分层冲突（高 RFM 但行为沉睡）——触达信谁？交叉分群的格子怎么命名？
 * ============================================================
 */
