/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：86-10
 * 课名：结算报表与经营指标
 * ------------------------------------------------------------
 * 知识点：
 *   - **take rate 是平台视角的核心指标**：**take rate = 平台净收 / GMV =（佣金 + 服务费 − 补贴）/ GMV**——**它把「平台这门生意赚不赚钱」压成一个可比的百分数**。
 *   - **take rate 可以为负**：**补贴大户的净收是负的**——**不是算错，是平台在用补贴买 GMV**，**报表必须如实显示负值，藏起来才是事故**。
 *   - **佣金集中度是帕累托的复用**：**头部商家贡献大部分佣金**，**头部商家流失的冲击要用这个数字提前量化**——**与 85-03 的 ABC 同一个思想，对象换成商家**。
 *   - **GMV 口径必须写死**：**含退款与不含退款的 take rate 会差零点几个百分点**，**周报月报口径漂移会让趋势失真**——**口径变更要在报表上标注生效日期**。
 *   - **指标要能下钻**：**take rate 异常点开就是佣金/服务费/补贴三个分项**——**只有总数没有分项的报表，发现异常也定位不了**。
 *   - 易错点：take rate 用含补贴的费收（把成本当收入）；GMV 口径漂移；补贴大户被平均数掩盖；集中度按 GMV 不按佣金算；报表只有合计没有下钻。
 * ============================================================
 */

package com.heima.ch86;

import java.util.Comparator;
import java.util.List;

public class SettlementMetrics {
    // 一个商家一个结算周期的四项数据（分）
    record Merchant(String id, String name, long gmv, long commission, long fee, long subsidy) {
        long netIncome() {
            return commission + fee - subsidy;
        }

        double takeRate() {
            return netIncome() * 100.0 / gmv;
        }
    }

    static String wan(long fen) {
        return String.format("%.2f 万", fen / 1_000_000.0);
    }

    public static void main(String[] args) {
        List<Merchant> merchants = List.of(
                new Merchant("甲", "服饰旗舰店", 50_000_000L, 2_500_000L, 1_000_000L, 0),
                new Merchant("乙", "食品专营店", 30_000_000L, 1_500_000L, 600_000L, 0),
                new Merchant("丙", "图书工作室", 12_000_000L, 600_000L, 240_000L, 120_000L),
                new Merchant("丁", "家电新势力", 20_000_000L, 1_000_000L, 400_000L, 4_000_000L));

        System.out.println("【1. 四商家一周期指标（take rate = 平台净收 / GMV）】");
        System.out.printf("  %-4s %-10s %9s %8s %8s %8s %9s %9s%n",
                "商家", "名称", "GMV", "佣金", "服务费", "补贴", "平台净收", "take rate");
        for (Merchant m : merchants) {
            System.out.printf("  %-4s %-10s %9s %8s %8s %8s %9s %8.2f%%%n",
                    m.id(), m.name(), wan(m.gmv()), wan(m.commission()), wan(m.fee()),
                    wan(m.subsidy()), wan(m.netIncome()), m.takeRate());
        }

        System.out.println();
        System.out.println("【2. take rate 解读：正常区间与异常值】");
        System.out.println("  甲/乙 7.00%：标准费率结构（5% + 2%），无补贴 -> 平台每 100 元 GMV 赚 7 元");
        System.out.printf("  丙 6.00%%：参加了补贴活动（%s），take rate 被拉低 1 个百分点%n", wan(merchants.get(2).subsidy()));
        System.out.printf("  丁 %.2f%%：补贴 %s 超过费收 %s -> 平台在用 %.2f%% 的负毛利买 GMV%n",
                merchants.get(3).takeRate(), wan(merchants.get(3).subsidy()), wan(merchants.get(3).fee() + merchants.get(3).commission()),
                merchants.get(3).takeRate());
        System.out.println("  负 take rate 不是算错：报表必须如实显示，并标注「补贴活动期」，藏在合计里才是事故。");

        System.out.println();
        System.out.println("【3. 全平台合计：平均数会掩盖补贴大户】");
        long gmvSum = 0;
        long netSum = 0;
        for (Merchant m : merchants) {
            gmvSum += m.gmv();
            netSum += m.netIncome();
        }
        System.out.printf("  合计 GMV %s，平台净收 %s，整体 take rate %.2f%%%n",
                wan(gmvSum), wan(netSum), netSum * 100.0 / gmvSum);
        long netSumNoDing = netSum - merchants.get(3).netIncome();
        long gmvSumNoDing = gmvSum - merchants.get(3).gmv();
        System.out.printf("  整体 %.2f%% 看着还行，除丁外三家平均 %.2f%%——平均数把 %.2f%% 的补贴大户藏起来了%n",
                netSum * 100.0 / gmvSum, netSumNoDing * 100.0 / gmvSumNoDing,
                merchants.get(3).takeRate());

        System.out.println();
        System.out.println("【4. 佣金集中度：帕累托换了个对象（85-03 的 ABC 思想）】");
        List<Merchant> sorted = merchants.stream()
                .sorted(Comparator.comparingLong(Merchant::commission).reversed()).toList();
        long commissionSum = 0;
        for (Merchant m : merchants) {
            commissionSum += m.commission();
        }
        long top2 = sorted.get(0).commission() + sorted.get(1).commission();
        System.out.printf("  佣金排序：%s %s -> %s + %s 占全部佣金 %s 的 %.1f%%%n",
                sorted.get(0).id(), sorted.get(1).id(), wan(sorted.get(0).commission()),
                wan(sorted.get(1).commission()), wan(commissionSum), top2 * 100.0 / commissionSum);
        System.out.println("  头部商家贡献七成佣金：甲或乙流失的冲击要提前量化——集中度就是谈判与续约的底气数据。");

        System.out.println();
        System.out.println("【5. GMV 口径坑：含退款与不含退款，take rate 差多少】");
        long refund = 2_000_000L;                 // 甲退款 2 万
        long netGmv = merchants.get(0).gmv() - refund;
        System.out.printf("  甲含退款 GMV %s -> take rate %.2f%%；不含退款 %s -> %.2f%%%n",
                wan(merchants.get(0).gmv()), merchants.get(0).takeRate(),
                wan(netGmv), merchants.get(0).netIncome() * 100.0 / netGmv);
        System.out.println("  两个口径差 0.29 个百分点：周报月报口径一旦漂移，趋势全失真——口径变更必须标注生效日期。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给丁的补贴砍半，重算整体 take rate，观察一家整改能拉回几个百分点，说明补贴预算该按什么优先级重新分配。
 * 2. 新增「售后率」列，验证「售后率高的商家 take rate 波动大」这句话，并解释机制（冲抵与补贴追回都在动）。
 * 3. 思考题：take rate 降到 5% 以下该报警吗？如果不看结构（哪家拖的）只看总阈值，会错过什么？
 * ============================================================
 */
