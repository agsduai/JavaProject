/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：89-10
 * 课名：会员数据报表与价值分层
 * ------------------------------------------------------------
 * 知识点：
 *   - **会员报表的核心是「层级价值分布」**：**等级金字塔（人数）与价值金字塔（GMV）通常倒挂**——**少数高等级用户贡献大部分 GMV（85-03 帕累托的用户版）**。
 *   - **LTV 分层看长期**：**LTV = 客均年消费 × 留存年限**，**高等级用户的留存年限更长**——**报表同时给「本期 GMV」与「LTV」两列**，**只看本期会低估高等级价值**。
 *   - **会员渗透率与 GMV 占比是一对**：**渗透率 = 会员数 / 总用户数**，**会员 GMV 占比 = 会员 GMV / 全站 GMV**——**占比远高于渗透率说明会员体系有效**。
 *   - **报表要带健康度**：**升级率、保级成功率、积分过期率**——**只有 GMV 没有过程指标，权益体系坏了都看不见**。
 *   - **报表要能下钻到人**：**任一数字点开是清单**（与 86-10/88-10 同原则）——**高价值用户流失预警清单直接连到 89-07**。
 *   - 易错点：只有 GMV 没有 LTV；渗透率与占比混说；无过程指标；不下钻；等级分布用绝对数不用占比（用户总量增长会掩盖结构恶化）。
 * ============================================================
 */

package com.heima.ch89;

public class MemberMetrics {
    record TierStat(String tier, int users, long gmvWan, double retainYears, double annualPerUser) {
    }

    public static void main(String[] args) {
        TierStat[] tiers = {
                new TierStat("普通", 8000, 240, 1.2, 300),
                new TierStat("银卡", 3000, 300, 1.5, 1000),
                new TierStat("金卡", 1500, 300, 2.0, 2000),
                new TierStat("铂金", 400, 220, 2.5, 5500),
                new TierStat("钻石", 100, 240, 3.0, 24000)};
        int totalUsers = 0;
        long totalGmv = 0;
        for (TierStat t : tiers) {
            totalUsers += t.users();
            totalGmv += t.gmvWan();
        }
        int members = totalUsers - tiers[0].users;
        long memberGmv = totalGmv - tiers[0].gmvWan;

        System.out.println("【1. 等级金字塔 vs 价值金字塔（人数占比 vs GMV 占比）】");
        System.out.printf("  %-4s %8s %8s %9s %9s %10s%n", "等级", "人数", "人数占比", "GMV(万)", "GMV占比", "LTV(元)");
        for (TierStat t : tiers) {
            long ltv = Math.round(t.annualPerUser() * t.retainYears());
            System.out.printf("  %-4s %8d %7.1f%% %9d %8.1f%% %10d%n",
                    t.tier(), t.users(), t.users() * 100.0 / totalUsers,
                    t.gmvWan(), t.gmvWan() * 100.0 / totalGmv, ltv);
        }

        System.out.println();
        System.out.println("【2. 渗透率与占比：会员体系是否有效】");
        System.out.printf("  会员渗透率 = %d / %d = %.1f%%（会员数 / 总用户数）%n",
                members, totalUsers, members * 100.0 / totalUsers);
        System.out.printf("  会员 GMV 占比 = %d / %d = %.1f%%（剔除普通用户）%n",
                memberGmv, totalGmv, memberGmv * 100.0 / totalGmv);
        System.out.printf("  占比 %.1f%% 远高于渗透率 %.1f%%：会员身份与消费强度强相关——体系有效；%n",
                memberGmv * 100.0 / totalGmv, members * 100.0 / totalUsers);
        System.out.println("  若两者接近，说明等级没门槛价值，权益需要重做。");

        System.out.println();
        System.out.println("【3. LTV 视角：高等级的价值被本期 GMV 低估】");
        long ltvTop = Math.round((tiers[3].annualPerUser() + tiers[4].annualPerUser()) / 2.0
                * ((tiers[3].retainYears() + tiers[4].retainYears()) / 2.0));
        System.out.printf("  铂金+钻石合计 %d 人（%.1f%%），LTV 均值约 %d 元/人——本期 GMV 只反映一年，LTV 反映全生命周期%n",
                tiers[3].users() + tiers[4].users(),
                (tiers[3].users() + tiers[4].users()) * 100.0 / totalUsers, ltvTop);
        System.out.println("  高等级用户流失的代价 = LTV 而不是本期 GMV——流失预警（89-07）优先保这两层。");

        System.out.println();
        System.out.println("【4. 过程健康度：权益体系是否在空转】");
        System.out.println("  升级率 3.2%、保级成功率 71%、积分过期率 18%、权益核销率 65%——四个过程指标进报表；");
        System.out.println("  积分过期率 18% 偏高：要么提醒不足（89-04），要么积分价值感不足——过程指标指路，GMV 只报结果。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 新增「会员 GMV 环比」列，设计口径（含/不含新客）并说明新客入会怎么影响环比的解读。
 * 2. 把等级分布从绝对数改成占比重算金字塔，构造一个「用户总量翻倍但结构恶化」的场景验证占比的价值。
 * 3. 思考题：LTV 公式里「留存年限」是估计值——估计偏高会怎样？用什么数据校准留存年限最可靠？
 * ============================================================
 */
