/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：89-09
 * 课名：会员运营的效果评估
 * ------------------------------------------------------------
 * 知识点：
 *   - **会员权益不是白给的，要算 ROI**：**ROI = 增量毛利 / 权益成本**——**增量必须与对照比**，**拿会员 GMV 直接除成本是 82 章批过的「表面 ROI」**。
 *   - **对照组同期随机分流**：**会员组 vs 非会员组**，**两组本来就有差异，直接比会高估**——**正确口径是「同期同规模随机对照的增量」**。
 *   - **权益成本要全口径**：**免邮补贴 + 生日礼 + 折扣让利 + 专属客服人力**——**只算看得见的券，ROI 会虚高一倍**。
 *   - **LTV 是长期视角**：**LTV = 客均年消费 × 平均留存年限**，**会员的留存年限更长是权益的真实回报**——**单周期 ROI < 1 不一定是亏，LTV 视角可能翻正**。
 *   - **效果评估要区分「会员天生好」与「会员变好」**：**随机对照剥离「选择偏差」**——**高价值用户本来就更容易成为会员**。
 *   - 易错点：表面 ROI（会员 GMV / 成本）；对照不随机；权益成本漏项；单周期下结论不看 LTV；把「会员天生高消费」当成权益效果。
 * ============================================================
 */

package com.heima.ch89;

public class MemberRoi {
    record Group(String name, int users, long gmvFen, long refundFen, double grossMargin) {
        long netGmv() {
            return gmvFen - refundFen;
        }
    }

    static String wan(long fen) {
        return String.format("%.0f 万", fen / 1_000_000.0);
    }

    public static void main(String[] args) {
        // 同期随机分流：各 50000 人，会员组发权益，对照组不发
        Group member = new Group("会员组", 50_000, 100_000_000L * 100, 5_000_000L * 100, 0.20);
        Group control = new Group("对照组", 50_000, 80_000_000L * 100, 3_000_000L * 100, 0.20);
        long benefitCost = 3_000_000L * 100;       // 权益成本 300 万：免邮补贴 + 生日礼 + 折扣让利 + 客服人力

        System.out.println("【1. 同期随机分流（各 5 万人）：会员组发权益、对照组不发】");
        for (Group g : new Group[]{member, control}) {
            System.out.printf("  %-6s %d 人，GMV %s，净 GMV %s%n",
                    g.name(), g.users(), wan(g.gmvFen()), wan(g.netGmv()));
        }

        System.out.println();
        System.out.println("【2. 表面 ROI vs 增量 ROI】");
        double surfaceRoi = member.netGmv() * member.grossMargin() / (double) benefitCost;
        long incGmv = member.netGmv() - control.netGmv();
        double incGross = incGmv * member.grossMargin();
        double incRoi = incGross / benefitCost;
        System.out.printf("  表面 ROI = 会员净毛利 %s / 成本 %s = %.2f（把天生高消费算成了功劳）%n",
                wan(Math.round(member.netGmv() * member.grossMargin())), wan(benefitCost), surfaceRoi);
        System.out.printf("  增量 GMV %s -> 增量毛利 %s -> 增量 ROI = %.2f%n",
                wan(incGmv), wan(Math.round(incGross)), incRoi);
        System.out.printf("  表面比增量虚高 %.1f 倍：对照组的存在让权益效果第一次「可被相信」%n", surfaceRoi / incRoi);

        System.out.println();
        System.out.println("【3. 权益成本全口径：漏项让 ROI 虚高】");
        System.out.printf("  本例 300 万 = 免邮补贴 120 万 + 生日礼 60 万 + 折扣让利 90 万 + 专属客服人力 30 万%n");
        System.out.println("  只算券面的口径会漏掉免邮补贴与人力——全口径成本才是 ROI 的分母。");

        System.out.println();
        System.out.println("【4. LTV 视角：单周期 ROI < 1 不一定是亏】");
        double annualSpend = 3000;                 // 会员客均年消费 3000 元
        double retentionYears = 2.5;               // 会员平均留存 2.5 年（非会员 1.8 年）
        double ltv = annualSpend * retentionYears;
        System.out.printf("  LTV = 客均年消费 %.0f 元 × 留存 %.1f 年 = %.0f 元（非会员 %.0f 元）%n",
                annualSpend, retentionYears, ltv, annualSpend * 1.8);
        System.out.printf("  本周期增量 ROI %.2f < 权益的长期价值：留存差 %.1f 年贡献的 LTV 差 %.0f 元/人%n",
                incRoi, retentionYears - 1.8, ltv - annualSpend * 1.8);
        System.out.println("  结论要分两层说：单周期增量 ROI 是短线体检，LTV 差额是权益的长期理由——两层都摆出来再决策。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把对照组换成「历史同期」而非随机分流，重算增量 ROI，说明季节效应怎么把结论带偏。
 * 2. 给权益成本加「积分发放的负债成本」（89-04 的积分是负债），重算全口径 ROI。
 * 3. 思考题：会员组与非会员组的差异里，多少是权益带来的、多少是「高价值用户更愿意入会」？设计一个能拆开两者的实验。
 * ============================================================
 */
