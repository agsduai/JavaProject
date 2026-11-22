/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：87-06
 * 课名：刷单识别：行为特征打分
 * ------------------------------------------------------------
 * 知识点：
 *   - **87-02 看文本，本课看行为**：**下单到评价的间隔、浏览时长、IP 聚集、文本相似**——**水军能复制文本，复制不了真实购物行为**，**行为特征比文本特征难伪造**。
 *   - **四条规则各管一个破绽**：**间隔 < 5 分钟 +40**（收货都没到就评价）、**同 IP 段 3 单以上 +25**（工作室批量）、**浏览 < 10 秒 +20**（没看过商品）、**文本相似 > 0.8 +30**（模板）——**单条只加分，叠加过线才判**。
 *   - **判级三档与 84-08 同构**：**>=60 刷单嫌疑（转人工）、30~59 可疑（观察名单）、<30 正常**——**单条规则命中只是「可疑」，一票否决必误伤**。
 *   - **时间间隔是最硬的特征**：**物流再快也要隔天收货**，**下单 2 分钟就五星好评，物理上不可能**——**它不依赖任何词表和阈值敏感度**。
 *   - **特征要与订单数据关联**：**评价行为特征必须 join 订单（下单时间、浏览时长、IP）**，**评价表单打独斗什么都发现不了**——**数据关联是识别的前提**。
 *   - 易错点：把「隔天就评」当异常（收货快是好事）；IP 段聚合粒度太粗（同小区同段）；浏览时长没有下限埋点；相似度阈值写死不看文本长度；判级直接封号不留申诉。
 * ============================================================
 */

package com.heima.ch87;

import java.util.ArrayList;
import java.util.List;

public class ReviewBehavior {
    static final int R_FAST_REVIEW = 40;      // 下单到评价 < 5 分钟
    static final int R_IP_CLUSTER = 25;       // 同 IP 段 3 单以上
    static final int R_SHORT_BROWSE = 20;     // 浏览 < 10 秒
    static final int R_SIMILAR = 30;          // 与已展示评价相似度 > 0.8
    static final int SUSPECT = 60;
    static final int WATCH = 30;

    record Behavior(String id, long intervalMinutes, boolean ipCluster,
                    long browseSeconds, double similarity) {
        int score() {
            int s = 0;
            if (intervalMinutes < 5) {
                s += R_FAST_REVIEW;
            }
            if (ipCluster) {
                s += R_IP_CLUSTER;
            }
            if (browseSeconds < 10) {
                s += R_SHORT_BROWSE;
            }
            if (similarity > 0.8) {
                s += R_SIMILAR;
            }
            return s;
        }

        String grade() {
            int s = score();
            return s >= SUSPECT ? "刷单嫌疑" : s >= WATCH ? "可疑" : "正常";
        }
    }

    public static void main(String[] args) {
        List<Behavior> reviews = List.of(
                new Behavior("B1", 3 * 24 * 60, false, 120, 0.2),
                new Behavior("B2", 2, false, 45, 0.3),
                new Behavior("B3", 3, true, 30, 0.4),
                new Behavior("B4", 1, false, 60, 0.9),
                new Behavior("B5", 2 * 24 * 60, true, 90, 0.3),
                new Behavior("B6", 4, false, 5, 0.5));

        System.out.println("【1. 规则表：行为特征打分】");
        System.out.println("  R1 下单到评价 < 5 分钟 +40    R2 同 IP 段 3 单以上 +25");
        System.out.println("  R3 浏览时长 < 10 秒 +20       R4 文本相似度 > 0.8 +30");
        System.out.println("  判级：<30 正常；30~59 可疑（观察名单）；>=60 刷单嫌疑（转人工）");

        System.out.println();
        System.out.println("【2. 六条评价逐条打分】");
        int normal = 0;
        int watch = 0;
        int suspect = 0;
        for (Behavior b : reviews) {
            List<String> hits = new ArrayList<>();
            if (b.intervalMinutes() < 5) {
                hits.add("R1秒评+40");
            }
            if (b.ipCluster()) {
                hits.add("R2同IP段+25");
            }
            if (b.browseSeconds() < 10) {
                hits.add("R3秒浏览+20");
            }
            if (b.similarity() > 0.8) {
                hits.add("R4相似+30");
            }
            switch (b.grade()) {
                case "正常" -> normal++;
                case "可疑" -> watch++;
                default -> suspect++;
            }
            System.out.printf("  %-3s 间隔 %6d 分钟  IP聚集 %-3s  浏览 %3ds  相似 %.1f  [%s] 总分 %2d -> %s%n",
                    b.id(), b.intervalMinutes(), b.ipCluster() ? "是" : "否",
                    b.browseSeconds(), b.similarity(),
                    String.join(" ", hits.isEmpty() ? List.of("无") : hits), b.score(), b.grade());
        }

        System.out.println();
        System.out.println("【3. 判级统计：单条规则不判死】");
        System.out.printf("  正常 %d、可疑 %d、刷单嫌疑 %d（共 %d 条）%n", normal, watch, suspect, reviews.size());
        System.out.println("  B5 只命中同 IP 段 25 分：同小区宽带聚在一段很常见——单条命中只进观察，叠加过线才转人工；");
        System.out.println("  B2/B6 的「秒评」40 分最硬：物流再快也隔天收货，物理上不可能的间隔几乎不会误伤。");

        System.out.println();
        System.out.println("【4. 特征来自订单数据关联】");
        System.out.println("  间隔 = 评价时间 - 订单支付时间（订单域）；浏览时长 = 详情页埋点（行为域）；");
        System.out.println("  IP 段 = 接入日志（网关域）——评价中台自己不产数据，识别的前提是把三域数据关联起来。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 新增规则 R5「该用户 30 天内第 3 次评价同一店铺 +25」，设计触发样例并验证判级变化。
 * 2. 把「秒评」阈值从 5 分钟放宽到 60 分钟，重算判级，观察误伤与召回如何此消彼长。
 * 3. 思考题：水军把评价时间拖到收货之后、浏览时长挂满 5 分钟——行为特征全部达标后，还剩哪些特征可抓？
 * ============================================================
 */
