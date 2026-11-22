/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：91-01
 * 课名：行为分析全景与埋点模型
 * ------------------------------------------------------------
 * 知识点：
 *   - **行为分析回答「用户怎么用」**：**42 章可观测性看系统（QPS/延迟）**，**本章看产品（漏斗/留存/路径）**——**数据源是埋点不是日志**。
 *   - **埋点分四层**：**曝光（item_view）、点击（item_click）、浏览过程（page_stay）、交易（order_submit）**——**层级决定漏斗步骤**，**漏斗断在埋点缺失处**。
 *   - **事件 = 谁 + 何时 + 何地 + 干了什么**：**userId、timestamp、sessionId、事件名 + 属性**——**schema 是埋点的合同**，**少一个必填字段整条漏斗断掉**。
 *   - **schema 校验在采集端前置**：**缺字段/未知事件名/时间倒流在客户端拦截**——**脏数据进了仓库，后面每一章的分析都在沙子上盖楼**。
 *   - **埋点变更要版本化**：**schema v2 改字段名，v1 历史数据仍要能查**——**埋点无版本 = 分析口径漂移**（与 89-05 阈值进配置同理）。
 *   - 易错点：事件名不进白名单（脏事件淹没仓库）；userId 未登录空串混入；时间戳用客户端本地时间（倒流）；属性类型漂移（item_id 时而数字时而字符串）；埋点变更无版本。
 *   - 关联：承接第59章 离线计算、第63章 数仓、第42章 可观测性、第69章 广告；为第92章 画像铺路。
 * ============================================================
 */

package com.heima.ch91;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class EventSchema {
    static final Set<String> KNOWN_EVENTS = Set.of(
            "item_view", "item_click", "page_stay", "order_submit", "pay_success");

    record Event(String name, String userId, long tsMillis, String itemId) {
    }

    record Validated(Event event, List<String> violations, boolean pass) {
    }

    static Validated validate(Event e) {
        List<String> v = new ArrayList<>();
        if (!KNOWN_EVENTS.contains(e.name())) {
            v.add("未知事件名：" + e.name());
        }
        if (e.userId() == null || e.userId().isBlank()) {
            v.add("userId 缺失（未登录请用设备号兜底）");
        }
        if (e.tsMillis() <= 0) {
            v.add("时间戳非法");
        }
        if (e.name().startsWith("item_") && (e.itemId() == null || e.itemId().isBlank())) {
            v.add("item_ 系事件缺 itemId 属性");
        }
        return new Validated(e, v, v.isEmpty());
    }

    public static void main(String[] args) {
        Event[] events = {
                new Event("item_view", "u1001", 1_700_000_000_000L, "I-88"),
                new Event("item_click", "u1001", 1_700_000_030_000L, "I-88"),
                new Event("order_submit", "", 1_700_000_100_000L, "I-88"),
                new Event("cart_add", "u1002", 1_700_000_200_000L, "I-89"),
                new Event("item_click", "u1002", 1_700_000_300_000L, null)};

        System.out.println("【1. 埋点四层：曝光 -> 点击 -> 浏览 -> 交易（漏斗的骨架）】");
        System.out.println("  白名单事件：" + String.join(" / ", KNOWN_EVENTS.stream().sorted().toList()));
        System.out.println("  schema 必填：userId、timestamp、合法事件名；item_ 系事件另需 itemId");

        System.out.println();
        System.out.println("【2. 五条事件逐条校验】");
        int pass = 0;
        int rejected = 0;
        for (Event e : events) {
            Validated r = validate(e);
            if (r.pass()) {
                pass++;
            } else {
                rejected++;
            }
            System.out.printf("  %-12s user=%-6s -> %s%n", e.name(),
                    e.userId() == null || e.userId().isBlank() ? "（空）" : e.userId(),
                    r.pass() ? "通过" : "拦截 " + String.join("；", r.violations()));
        }

        System.out.println();
        System.out.println("【3. 埋点质量：校验通过率是数据仓库的第一健康度】");
        System.out.printf("  通过 %d / 拦截 %d（共 %d 条），通过率 %.0f%% -> %s%n",
                pass, rejected, events.length, pass * 100.0 / events.length,
                pass * 100.0 / events.length >= 80 ? "可入仓（<80% 先修埋点）" : "埋点质量差，先修再分析");
        System.out.println("  拦截的两条：一条 userId 空（未登录未兜底设备号）、一条 cart_add 不在白名单");
        System.out.println("  ——同名不同义的脏事件进了仓库，漏斗会在这一步悄悄断掉且没人发现。");

        System.out.println();
        System.out.println("【4. schema 版本化：埋点变更的保险】");
        System.out.println("  v1: item_id；v2: 改 sku_id 并保留 item_id 兼容 30 天 -> 报表按 schema_version 区分口径；");
        System.out.println("  没有版本的埋点变更 = 分析口径漂移——上线新埋点与上线新服务一样要灰度。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 新增「时间倒流校验」（同一 userId 事件时间戳必须单调不减），设计触发样例并验证。
 * 2. 给校验加「采样豁免」（debug 渠道事件只告警不拦截），讨论豁免会不会变成脏数据后门。
 * 3. 思考题：埋点通过率 95% 与 99% 的差距对漏斗分析的影响怎么量化？哪个步骤最容易被脏数据打断？
 * ============================================================
 */
