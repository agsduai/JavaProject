/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：92-06
 * 课名：生命周期标签状态机
 * ------------------------------------------------------------
 * 知识点：
 *   - **生命周期是状态机**：**新客 -> 活跃 -> 沉默 -> 流失 -> 召回**——**迁移由「事件 + 时间阈值」触发**（与 91-03 漏斗、91-07 画像状态机同源）。
 *   - **白名单迁移表**：**Map<State, Set<State>> 只允许合法跳转**——**非法迁移（活跃直接跳流失）要拦截，状态机才可信**。
 *   - **时间阈值要写死**：**沉默 15 天未登录、流失 30 天未登录、召回后再活跃**——**阈值改一处，口径就变，必须版本化**。
 *   - **状态要带进入时间**：**当前状态 + 进入时间 + 最近活跃时间**——**光有状态算不出「还剩几天就流失」**。
 *   - **流失≠永远流失**：**召回（重新登录）要从流失迁回活跃**——**状态机必须有回迁边，否则画像越来越死**。
 *   - 易错点：缺迁移白名单；阈值散落在代码各处；状态不带时间；流失不可回迁；新客不设转化窗口。
 * ============================================================
 */

package com.heima.ch92;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public class LifecycleState {
    enum State { NEW, ACTIVE, SILENT, CHURNED, RECALLED }

    static final Map<State, Set<State>> ALLOWED = new EnumMap<>(State.class);

    static {
        ALLOWED.put(State.NEW, EnumSet.of(State.ACTIVE, State.CHURNED));
        ALLOWED.put(State.ACTIVE, EnumSet.of(State.SILENT, State.CHURNED));
        ALLOWED.put(State.SILENT, EnumSet.of(State.ACTIVE, State.CHURNED));
        ALLOWED.put(State.CHURNED, EnumSet.of(State.RECALLED));
        ALLOWED.put(State.RECALLED, EnumSet.of(State.ACTIVE, State.SILENT));
    }

    record User(long id, State state, int daysSinceLogin) {
    }

    public static void main(String[] args) {
        int SILENT_DAYS = 15, CHURN_DAYS = 30;

        System.out.println("【1. 事件 + 时间阈值驱动迁移】");
        User u = new User(1001, State.ACTIVE, 0);
        System.out.println("  初始：" + u.state() + "（最近活跃 " + u.daysSinceLogin() + " 天前）");

        u = transition(u, State.SILENT, "15 天未登录，进入沉默");
        System.out.println("  15 天未登录 -> " + u.state());

        u = transition(u, State.CHURNED, "30 天未登录，进入流失");
        System.out.println("  30 天未登录 -> " + u.state());

        u = transition(u, State.RECALLED, "重新登录，进入召回");
        System.out.println("  重新登录 -> " + u.state());

        u = transition(u, State.ACTIVE, "召回后 7 天内再活跃");
        System.out.println("  召回后再活跃 -> " + u.state());

        System.out.println();
        System.out.println("【2. 非法迁移拦截】");
        User bad = new User(1002, State.ACTIVE, 0);
        try {
            transition(bad, State.RECALLED, "活跃不能直接跳召回（没有这条边）");
        } catch (IllegalStateException e) {
            System.out.println("  拦截：" + e.getMessage());
        }

        System.out.println();
        System.out.println("【3. 状态带时间，才能算「还剩几天流失」】");
        System.out.printf("  活跃用户连续 %d 天未登录触发沉默，%d 天触发流失；状态机靠阈值把时间变成可计算的迁移。%n",
                SILENT_DAYS, CHURN_DAYS);
    }

    static User transition(User u, State target, String reason) {
        if (!ALLOWED.get(u.state()).contains(target)) {
            throw new IllegalStateException(
                    "非法迁移 " + u.state() + " -> " + target + "（" + reason + "）");
        }
        System.out.printf("  %s -> %s：%s%n", u.state(), target, reason);
        return new User(u.id(), target, target == State.ACTIVE ? 0 : u.daysSinceLogin());
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给状态机加「SILENT -> RECALLED」边，并补充一个「沉默用户被短信召回」的迁移用例。
 * 2. 给 User 加「进入当前状态的时间」，实现「还剩几天就流失 = 30 - (今天 - 最近活跃日)」。
 * 3. 思考题：如果沉默阈值从 15 天改成 20 天，历史已标「沉默」的用户要不要重算？如何做状态迁移的版本化与回放？
 * ============================================================
 */
