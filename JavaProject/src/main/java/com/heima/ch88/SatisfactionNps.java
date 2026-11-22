/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：88-09
 * 课名：满意度与 NPS
 * ------------------------------------------------------------
 * 知识点：
 *   - **满意度与 NPS 是两个口径**：**满意度 = 满意数 / 邀请数（CSAT，5 分制下 4~5 分）**；**NPS = 推荐者% − 贬损者%（5 分制下 5 分为推荐、1~2 分为贬损）**——**满意度看「这单办得行不行」，NPS 看「愿不愿意推荐」，别互相顶替**。
 *   - **评价邀请要控制打扰**：**每次会话结束发一次**，**用户点过「不再提醒」就不再发**——**骚扰式邀请会把样本拉偏成「烦的人更愿意骂」**。
 *   - **低分必须回访闭环**：**1~2 分的会话自动生成回访工单**——**满意度表的下半段是客诉的预警器（与 87-09 同源）**，**只统计不回访等于白测**。
 *   - **DSR 是商家的服务分**：**加权平均分进商家经营体系（87-08 信任分的输入之一）**——**客服满意度不是客服团队的私域指标**。
 *   - **NPS 的样本量决定波动**：**100 个样本的 NPS 波动 ±10 很正常**——**环比差 3~5 点不要下结论，看趋势至少 4 周**。
 *   - 易错点：满意度 100% 但样本只有 5 条；NPS 与满意度混用；低分不回访；邀请轰炸；把客服满意度当商品质量（归因错位）。
 * ============================================================
 */

package com.heima.ch88;

public class SatisfactionNps {
    public static void main(String[] args) {
        // 100 个会话的评价分布：5/4/3/2/1 分
        int[] dist = {55, 25, 12, 5, 3};          // 下标 0 = 5 分
        int total = 0;
        for (int n : dist) {
            total += n;
        }

        System.out.println("【1. 100 个会话的评价分布】");
        for (int i = 0; i < dist.length; i++) {
            int stars = 5 - i;
            System.out.printf("  %d 分：%3d 条（%5.1f%%）  %s%n", stars, dist[i], dist[i] * 100.0 / total,
                    stars == 5 ? "推荐者" : stars >= 3 ? "被动" : "贬损者");
        }

        System.out.println();
        System.out.println("【2. 满意率 CSAT：4~5 分占比】");
        int satisfied = dist[0] + dist[1];
        System.out.printf("  CSAT = (%d + %d) / %d = %.0f%%%n", dist[0], dist[1], total, satisfied * 100.0 / total);
        System.out.println("  CSAT 回答「这单办得行不行」——它是单点体验，不等于用户愿意推荐平台。");

        System.out.println();
        System.out.println("【3. NPS = 推荐者% − 贬损者%】");
        int promoters = dist[0];
        int passives = dist[1] + dist[2];
        int detractors = dist[3] + dist[4];
        int nps = (int) Math.round((promoters - detractors) * 100.0 / total);
        System.out.printf("  推荐者 %d%% − 贬损者 %d%% = NPS %+d（上周 %+d，环比 %+d）%n",
                promoters * 100 / total, detractors * 100 / total, nps, 40, nps - 40);
        System.out.println("  被动者 " + passives + "% 不进公式：NPS 只看极端态度——环比 +7 在 100 样本的波动范围（±10）内，");
        System.out.println("  别急着归因，看 4 周趋势再下结论。");

        System.out.println();
        System.out.println("【4. DSR：加权平均分进商家经营体系】");
        double dsr = (dist[0] * 5L + dist[1] * 4L + dist[2] * 3L + dist[3] * 2L + dist[4] * 1L) * 1.0 / total;
        System.out.printf("  DSR = (%d×5 + %d×4 + %d×3 + %d×2 + %d×1) / %d = %.2f / 5%n",
                dist[0], dist[1], dist[2], dist[3], dist[4], total, dsr);
        System.out.println("  DSR 是 87-08 信任分的输入之一：客服满意度不是客服团队的私域指标，是商家经营分的一部分。");

        System.out.println();
        System.out.println("【5. 低分回访闭环：1~2 分自动生成回访工单】");
        int lowScore = detractors;
        System.out.printf("  低分 %d 条 -> 回访工单 %d 张（48 小时内触达，回访结果回流 88-07 退款/赔付）%n",
                lowScore, lowScore);
        System.out.println("  只统计不回访的满意度是白测：下半段分布是客诉的预警器，与 87-09 的差评监控同源。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把邀请规则改成「只有转人工的会话才邀请」，重算分布与 NPS，说明样本偏差会往哪个方向偏。
 * 2. 新增「周环比看板」：连续 4 周记录 CSAT 与 NPS，设计波动范围公式（样本量 n 的标准误），验证 +7 是否显著。
 * 3. 思考题：客服满意度高但商品差评率高——两个指标打架时，归因怎么拆？用 87-05 的标签能不能辅助定位？
 * ============================================================
 */
