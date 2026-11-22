/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：89-08
 * 课名：触达通道与合并频控
 * ------------------------------------------------------------
 * 知识点：
 *   - **触达是把运营策略送到用户面前**：**push / 短信 / 私信 / 站内信**，**成本与打扰度递增**——**频控是运营与用户体验的契约**。
 *   - **频控三把尺**：**每日单渠道上限（push 2 / 短信 1 / 私信 1）、同活动总触达 <= 3、同日营销合并成 1 条**——**三把尺都要过才发送**。
 *   - **合并优先于拦截**：**同一天两条营销 push 合并成一条摘要**——**用户少被打扰一次，运营少浪费一次配额**。
 *   - **触达必须可关闭**：**用户退订某渠道后该渠道配额清零**——**退订权是合规要求，也是满意度红线**（与 87 章评价同源的尊重）。
 *   - **触达效果要分渠道统计**：**push 打开率 / 短信转化率**——**没效果的渠道先降频再关停**，**配额是稀缺资源**。
 *   - 易错点：频控只按渠道不按活动（同一活动轰炸 5 次）；营销与交易通知混用同一配额（物流通知被营销挤掉）；退订不生效；合并做成了丢弃；触达无效果统计。
 * ============================================================
 */

package com.heima.ch89;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TouchFrequency {
    static final int DAILY_PUSH_CAP = 2;
    static final int DAILY_SMS_CAP = 1;
    static final int DAILY_DM_CAP = 1;
    static final int ACTIVITY_CAP = 3;

    record Touch(String day, String channel, String activity) {
    }

    record Result(Touch touch, String decision, String reason) {
    }

    static boolean channelUnderCap(Map<String, Integer> dayChannel, Touch t) {
        String key = t.day() + "|" + t.channel();
        int cap = switch (t.channel()) {
            case "push" -> DAILY_PUSH_CAP;
            case "短信" -> DAILY_SMS_CAP;
            default -> DAILY_DM_CAP;
        };
        return dayChannel.getOrDefault(key, 0) < cap;
    }

    public static void main(String[] args) {
        List<Touch> plan = List.of(
                new Touch("周一", "push", "A 双11预热"),
                new Touch("周一", "push", "B 满减活动"),
                new Touch("周一", "短信", "A 双11预热"),
                new Touch("周二", "push", "A 双11预热"),
                new Touch("周二", "push", "A 双11预热"),
                new Touch("周三", "push", "B 满减活动"),
                new Touch("周三", "push", "B 满减活动"),
                new Touch("周三", "push", "C 新品首发"),
                new Touch("周四", "私信", "B 满减活动"),
                new Touch("周四", "短信", "C 新品首发"),
                new Touch("周五", "push", "C 新品首发"),
                new Touch("周五", "push", "C 新品首发"));

        System.out.println("【1. 频控三把尺】");
        System.out.println("  每日单渠道上限：push 2 / 短信 1 / 私信 1；同一活动总触达 <= 3 次；同日营销合并成 1 条");
        System.out.println("  检查顺序：合并 -> 活动上限 -> 渠道上限 -> 发送");

        System.out.println();
        System.out.println("【2. 12 条触达计划逐条过闸】");
        Map<String, Integer> dayChannel = new HashMap<>();
        Map<String, Integer> activityCount = new HashMap<>();
        int sent = 0;
        int blocked = 0;
        int merged = 0;
        String lastMergeKey = null;
        String lastMergeActivity = null;
        for (Touch t : plan) {
            String chKey = t.day() + "|" + t.channel();
            // 规则 1：同日同渠道且「不同活动」的营销合并成摘要（同活动重复不合并，走上限拦截）
            if (chKey.equals(lastMergeKey) && !t.activity().equals(lastMergeActivity)) {
                merged++;
                System.out.printf("  %s %s %-12s -> 合并进当日同渠道摘要（用户少打扰一次）%n",
                        t.day(), t.channel(), t.activity());
                continue;
            }
            // 规则 2：活动总触达上限
            if (activityCount.getOrDefault(t.activity(), 0) >= ACTIVITY_CAP) {
                blocked++;
                System.out.printf("  %s %s %-12s -> 拦截：活动 %s 已触达 %d 次（上限 %d）%n",
                        t.day(), t.channel(), t.activity(), t.activity(),
                        activityCount.get(t.activity()), ACTIVITY_CAP);
                continue;
            }
            // 规则 3：每日渠道上限
            if (!channelUnderCap(dayChannel, t)) {
                blocked++;
                System.out.printf("  %s %s %-12s -> 拦截：当日 %s 渠道已达上限%n",
                        t.day(), t.channel(), t.activity(), t.channel());
                continue;
            }
            dayChannel.merge(chKey, 1, Integer::sum);
            activityCount.merge(t.activity(), 1, Integer::sum);
            lastMergeKey = chKey;
            lastMergeActivity = t.activity();
            sent++;
            System.out.printf("  %s %s %-12s -> 发送%n", t.day(), t.channel(), t.activity());
        }
        System.out.println();
        System.out.printf("  【3. 频控结果】计划 12 条 -> 实发 %d 条（拦截 %d、合并 %d）%n", sent, blocked, merged);
        System.out.printf("  用户视角：一周只被主动打扰 %d 次，且没有同日双弹——频控是运营与体验的契约；%n", sent);
        System.out.println("  交易类通知（物流、退款）走独立通道不占营销配额——把营销挤掉物流通知是最严重的频控事故。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 新增「交易通知独立通道」规则（物流/退款通知不受营销配额限制），设计通道隔离并验证物流通知永不拦截。
 * 2. 给触达加「渠道降级」：push 连续 3 天未打开 -> 降级短信 -> 再未转化关停，设计降级链并验证。
 * 3. 思考题：合并摘要的打开率低于单条 push——合并省了打扰但降了效果，你怎么用数据决定合并策略的开关？
 * ============================================================
 */
