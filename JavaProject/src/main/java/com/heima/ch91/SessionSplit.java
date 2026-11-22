/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：91-02
 * 课名：Session 切分
 * ------------------------------------------------------------
 * 知识点：
 *   - **Session 是行为分析的基本单位**：**「一次访问」= 相邻事件间隔 <= 30 分钟的事件序列**——**PV 是流水，Session 是「次」，漏斗与留存都以「次」为粒度**。
 *   - **切分只有一条规则但有两个细节**：**间隔 > 30 分钟切新会话**；**跨天必须切**（日历口径）——**不跨天切的 Session 会横跨两天，日报口径打架**。
 *   - **乱序事件要先排序再切**：**客户端上报乱序是常态（与 84-07 轨迹同源）**——**先按时间排序再切分**，**顺序错了会切出一堆碎片会话**。
 *   - **会话时长与深度是质量指标**：**时长 = 末事件 − 首事件**、**深度 = 事件数**——**单事件会话（弹跳）占比是落地页质量的信号**。
 *   - **Session ID 要可重建**：**切分是确定性算法**，**同一段事件流任何机器重切结果一致**——**依赖服务端发号就不可复算**。
 *   - 易错点：间隔阈值写死不分端（App 后台常驻 vs Web 30 分钟）；乱序不排序；跨天不切；会话 ID 服务端发放不可复算；弹跳会话被当成无效丢弃。
 * ============================================================
 */

package com.heima.ch91;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

public class SessionSplit {
    static final long GAP_MILLIS = 30 * 60 * 1000L;    // 30 分钟不活跃切分

    record Event(String userId, long ts, String name) {
    }

    record Session(String userId, int index, long start, long end, List<String> names) {
        long durationMinutes() {
            return (end - start) / 60000;
        }

        boolean bounce() {
            return names.size() == 1;
        }
    }

    static List<Session> split(List<Event> events) {
        List<Session> out = new ArrayList<>();
        List<Event> sorted = new ArrayList<>(events);
        sorted.sort(Comparator.comparingLong(Event::ts));      // 先排序：乱序上报是常态
        int idx = 1;
        long start = -1;
        long last = -1;
        List<String> names = new ArrayList<>();
        for (int i = 0; i < sorted.size(); i++) {
            Event e = sorted.get(i);
            boolean newDay = i > 0 && !sameDay(last, e.ts());
            boolean gapTooLong = i > 0 && e.ts() - last > GAP_MILLIS;
            if (start < 0) {
                start = e.ts();
            } else if (gapTooLong || newDay) {
                out.add(new Session(e.userId(), idx++, start, last, names));
                start = e.ts();
                names = new ArrayList<>();
            }
            names.add(e.name());
            last = e.ts();
        }
        if (start >= 0) {
            out.add(new Session(sorted.get(0).userId(), idx, start, last, names));
        }
        return out;
    }

    static boolean sameDay(long a, long b) {
        return a / 86400000L == b / 86400000L;
    }

    public static void main(String[] args) {
        long base = 1_700_000_000_000L;            // 假设 00:00
        List<Event> events = Arrays.asList(
                new Event("u1", base, "page_view"),
                new Event("u1", base + 5 * 60000, "item_view"),
                new Event("u1", base + 12 * 60000, "item_click"),
                new Event("u1", base + 100 * 60000, "page_view"),        // 间隔 100 分钟 -> 切新会话
                new Event("u1", base + 103 * 60000, "order_submit"),
                new Event("u1", base + 26 * 3600000L, "page_view"));     // 跨天 -> 切新会话

        System.out.println("【1. 切分规则：间隔 > 30 分钟或跨天 -> 新会话；事件先按时间排序】");
        List<Session> sessions = split(events);
        for (Session s : sessions) {
            System.out.printf("  会话 %d：%s ~ %s，时长 %d 分钟，%d 个事件 [%s]%s%n",
                    s.index(), s.start(), s.end(), s.durationMinutes(), s.names.size(),
                    String.join(" -> ", s.names()), s.bounce() ? "（弹跳会话）" : "");
        }

        System.out.println();
        System.out.println("【2. 指标：会话数、弹跳率、平均深度】");
        long bounce = sessions.stream().filter(Session::bounce).count();
        double avgDepth = sessions.stream().mapToInt(s -> s.names.size()).average().orElse(0);
        System.out.printf("  会话 %d 个，弹跳 %d 个（%.0f%%），平均深度 %.1f 个事件%n",
                sessions.size(), bounce, bounce * 100.0 / sessions.size(), avgDepth);
        System.out.println("  弹跳会话（只看一页就走）是落地页质量的信号——不能丢弃，要单独分析。");

        System.out.println();
        System.out.println("【3. 可复算：同一事件流重切结果一致】");
        List<Session> again = split(events);
        boolean same = again.size() == sessions.size()
                && again.get(0).start() == sessions.get(0).start();
        System.out.printf("  重切会话数 %d、首会话起点一致 -> %s（切分是确定性算法，不发号）%n",
                again.size(), same ? "可复算" : "不可复算");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把间隔阈值改成 App 场景的 5 分钟，重算会话数，观察碎片会话怎么变多。
 * 2. 加入乱序事件（时间戳 8 分钟的事件后上报），验证先排序再切分的必要性。
 * 3. 思考题：后台常驻 App 每 10 分钟心跳上报一次，会把 Session 无限拉长——心跳事件该怎么处理？
 * ============================================================
 */
