/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：88-10
 * 课名：客服数据报表与人效
 * ------------------------------------------------------------
 * 知识点：
 *   - **人效 = 会话量 / 坐席数 / 周期**：**它是排班（88-04）与招聘的基准**，**但人效必须与满意度同看**——**赶量拉高人效、拉低满意度，单看任何一个都会骗人**。
 *   - **AHT 是人效的分子分母中间项**：**AHT 降 1 分钟 = 每坐席每天多接 10+ 会话**，**降 AHT 靠知识库与工具，不靠催促**——**催出来的 AHT 是转人工率和重开率的来源**。
 *   - **FCR 首解率是最贵的指标**：**一次接触解决 = 用户最省事、成本最低**，**FCR 低意味着重复来电与重开工单**——**提 FCR 1 个百分点，AHT 往往自动下降**。
 *   - **报表要能下钻到会话**：**FCR 低点开就是未解决会话清单**，**与 86-10 的 take rate 下钻同一个原则**——**只有合计数的报表发现不了瓶颈**。
 *   - **指标之间有耦合关系**：**机器人分流率（88-05）↑ → 人工会话量 ↓ → 人效 ↑；AHT ↓ → FCR 可能 ↓（话术打发）**——**指标要看联动，不要孤立调**。
 *   - 易错点：人效单列为 KPI（逼出假解决）；AHT 用通话时长不含话后处理；FCR 按「工单关闭」判定（话术打发也算解决）；报表不能下钻；四组团队用同一目标值。
 * ============================================================
 */

package com.heima.ch88;

import java.util.List;

public class SupportMetrics {
    record Team(String id, String name, int sessions, int agents, double ahtMinutes,
                double fcr, double csat) {
        double perAgent() {
            return sessions * 1.0 / agents;
        }
    }

    public static void main(String[] args) {
        List<Team> teams = List.of(
                new Team("甲", "综合咨询组", 1200, 6, 4.0, 0.78, 0.91),
                new Team("乙", "新组建", 800, 5, 6.0, 0.65, 0.88),
                new Team("丙", "冲量组", 1000, 4, 3.5, 0.82, 0.82),
                new Team("丁", "售后专组", 560, 4, 7.0, 0.85, 0.95));

        System.out.println("【1. 四组周报：人效必须与满意度同看】");
        System.out.printf("  %-4s %-10s %8s %6s %7s %7s %7s %9s%n",
                "组", "名称", "会话/周", "坐席", "AHT", "FCR", "CSAT", "人效(会话/人)");
        for (Team t : teams) {
            System.out.printf("  %-4s %-10s %8d %6d %7.1f %6.0f%% %6.0f%% %11.0f%n",
                    t.id(), t.name(), t.sessions(), t.agents(), t.ahtMinutes(),
                    t.fcr() * 100, t.csat() * 100, t.perAgent());
        }

        System.out.println();
        System.out.println("【2. 逐组诊断：指标联动出结论】");
        System.out.println("  甲：人效 200、FCR 78%、CSAT 91% -> 健康基线");
        System.out.println("  乙：AHT 6 分钟 + FCR 65% -> 新人技能不足：AHT 长且一次解决不了，进培训排期（88-08）");
        System.out.println("  丙：人效 250 全场最高，CSAT 82% 全场最低 -> 压会话量赶出来的效率，KPI 单列人效的恶果");
        System.out.println("  丁：人效 140 全场最低，CSAT 95% -> 售后工单天然重：人效目标必须按业务线分设，不能一刀切");

        System.out.println();
        System.out.println("【3. AHT 的杠杆：降 1 分钟值多少】");
        Team yi = teams.get(1);
        double newYiPerAgent = yi.sessions() * 1.0 / yi.agents() * (yi.ahtMinutes() / 5.0);
        System.out.printf("  乙组 AHT 6.0 -> 5.0 分钟：同等人力可承接 %.0f 会话/人（+%.0f%%），无需加人%n",
                newYiPerAgent, (newYiPerAgent / yi.perAgent() - 1) * 100);
        System.out.println("  降 AHT 靠知识库一键回复与工单模板，不靠催促——催出来的快是转人工率和重开率。");

        System.out.println();
        System.out.println("【4. FCR 与重复成本：首解率是最贵的指标】");
        double repeatRate = 1 - teams.get(0).fcr();
        int repeatSessions = (int) Math.round(teams.get(0).sessions() * repeatRate * 0.4);
        System.out.printf("  甲组 FCR 78%% -> 22%% 未首解，其中约 %.0f%% 会重复触达 = 约 %d 个重复会话/周%n",
                40.0, repeatSessions);
        System.out.println("  提 FCR 1 个百分点 ≈ 每周少 5 个重复会话，AHT 与满意度随之改善——FCR 是客服指标里的源头。");

        System.out.println();
        System.out.println("【5. 报表下钻：合计数后面的清单才是行动项】");
        System.out.println("  乙组 FCR 65% 点开 = 280 条未首解会话 -> 按意图分类：上门取件规则 96 条、发票抬头 64 条…");
        System.out.println("  未首解清单前 5 名直接变成知识库更新项（88-05 的机器人欠账）——报表的终点是行动，不是汇报。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给四组分别设定差异化目标（售后组人效目标低于咨询组），写出目标公式并验证分组合理性。
 * 2. 新增「机器人分流量」列，计算各组人工会话净量，说明机器人解决率提升后的人效公式该怎么改。
 * 3. 思考题：丙组 CSAT 82% 但接通率 100%、人效 250——如果老板只看人效排名，团队会发生什么？怎么用数据说服老板改 KPI？
 * ============================================================
 */
