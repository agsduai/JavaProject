/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：86-02
 * 课名：佣金计算与费率阶梯
 * ------------------------------------------------------------
 * 知识点：
 *   - **佣金 = 品类费率 × 商家货款基数**：**品类决定费率**（家电 2%、服饰 5%），**基数口径见 86-01**——**费率表是配置，计算引擎只认配置**。
 *   - **阶梯必须分段递进（progressive）**：**月 GMV 越高费率越低，但只有超出门槛的部分享受折扣**——**全额套最低档会让大商家佣金塌方，全额套标准档会让阶梯形同虚设**。
 *   - **费率表必须有兜底**：**新类目没配费率就用默认费率并打标人工复核**，**报错拒单等于把交易拒之门外**——**兜底价高，宁可后补不可漏收**。
 *   - **最低佣金保护小单收入**：**每笔订单佣金不足 1 元按 1 元收**，**否则 9.9 元包邮单的佣金盖不住通道成本**——**最低值是费率的下限闸**。
 *   - **费率变更只对新周期生效**：**当月已累计的 GMV 按旧费率跑完**，**中途改费率会让同月订单费率跳变，商家必闹**。
 *   - 易错点：阶梯全额套用不分段；费率用浮点累加出现 0.009999；新类目直接异常；最低佣金忘了乘阶梯折扣；费率改了重算历史订单。
 * ============================================================
 */

package com.heima.ch86;

import java.util.LinkedHashMap;
import java.util.Map;

public class CommissionCalc {
    // 品类费率表（百分数整数：2 表示 2%）；「默认」是兜底档
    static final Map<String, Integer> CATEGORY_RATE = new LinkedHashMap<>();
    static final int DEFAULT_RATE = 5;

    static {
        CATEGORY_RATE.put("家电", 2);
        CATEGORY_RATE.put("服饰", 5);
        CATEGORY_RATE.put("食品", 3);
        CATEGORY_RATE.put("图书", 4);
    }

    record Tier(long fromWan, long toWan, int rateMilli) {
    }

    static String yuan(long fen) {
        return String.format("%.2f", fen / 100.0);
    }

    static String rateOf(double percent) {
        return String.format("%.1f%%", percent);
    }

    // 分段递进：只有超出门槛的部分享受折扣档
    static long commissionProgressive(long monthGmvFen, int baseRatePercent) {
        long tier1Cap = 10_000_000L;          // 10 万元（分）
        long tier2Cap = 50_000_000L;          // 50 万元（分）
        long commission = 0;
        long r1 = monthGmvFen;
        // 第一段：全额标准费率
        long seg1 = Math.min(r1, tier1Cap);
        commission += seg1 * baseRatePercent / 100;
        // 第二段：10~50 万按 9 折
        long seg2 = Math.min(Math.max(r1 - tier1Cap, 0), tier2Cap - tier1Cap);
        commission += seg2 * baseRatePercent * 9 / 1000;
        // 第三段：超 50 万按 8 折
        long seg3 = Math.max(r1 - tier2Cap, 0);
        commission += seg3 * baseRatePercent * 8 / 1000;
        return commission;
    }

    public static void main(String[] args) {
        System.out.println("【1. 品类费率表与兜底】");
        for (Map.Entry<String, Integer> e : CATEGORY_RATE.entrySet()) {
            System.out.printf("  %-4s %s%n", e.getKey(), rateOf(e.getValue()));
        }
        System.out.printf("  %-4s %s（未配置类目的兜底价，打标人工复核）%n", "默认", rateOf(DEFAULT_RATE));

        System.out.println();
        System.out.println("【2. 月销阶梯：分段递进，只有超出部分享受折扣】");
        System.out.println("  规则：月 GMV <= 10 万标准费率；10~50 万 9 折；> 50 万 8 折");
        long gmv = 62_000_000L;               // 62 万元（分）
        int rate = CATEGORY_RATE.get("家电");
        long seg1 = 10_000_000L;
        long seg2 = 40_000_000L;
        long seg3 = gmv - seg1 - seg2;
        long c1 = seg1 * rate / 100;
        long c2 = seg2 * rate * 9 / 1000;
        long c3 = seg3 * rate * 8 / 1000;
        System.out.printf("  家电商家当月 GMV %s 元：首 10 万 × %s = %s%n",
                yuan(gmv), rateOf(rate), yuan(c1));
        System.out.printf("  10~50 万 40 万 × %s（9 折）= %s；50~62 万 12 万 × %s（8 折）= %s%n",
                rateOf(rate), yuan(c2), rateOf(rate * 0.8), yuan(c3));
        long progressive = commissionProgressive(gmv, rate);
        System.out.printf("  分段递进佣金合计 %s 元%n", yuan(progressive));

        System.out.println();
        System.out.println("【3. 三种口径对比：只有分段递进是公平的】");
        long flatBase = gmv * rate / 100;
        long flatLow = gmv * rate * 8 / 1000;
        System.out.printf("  全额标准 %s：比递进多收 %s 元（阶梯白设，大商家最亏）%n",
                yuan(flatBase), yuan(flatBase - progressive));
        System.out.printf("  全额最低 %s：比递进少收 %s 元（平台佣金塌方）%n",
                yuan(flatLow), yuan(progressive - flatLow));
        System.out.printf("  分段递进 %s：10 万按标准、40 万按 9 折、12 万按 8 折 -> %s%n",
                yuan(progressive), "谁多卖谁受益，但只受益于多出来的部分");

        System.out.println();
        System.out.println("【4. 费率兜底：新类目不能报错拒单】");
        String newCategory = "宠物服饰";
        Integer hit = CATEGORY_RATE.get(newCategory);
        System.out.printf("  品类「%s」查表：%s -> 用默认费率 %s 计算，并打标「费率待配置」%n",
                newCategory, hit == null ? "未配置" : String.valueOf(hit), rateOf(DEFAULT_RATE));
        System.out.println("  兜底价宁可偏高（默认 5%）：后补配置可以退差价，漏收佣金没法追。");

        System.out.println();
        System.out.println("【5. 最低佣金：小单的下限闸】");
        long[] orderFees = {3000, 1500};      // 30.00 元 / 15.00 元订单（服饰 5%）
        long minCommission = 100;             // 每笔最低 1.00 元
        for (long fee : orderFees) {
            long raw = fee * DEFAULT_RATE / 100;
            long actual = Math.max(raw, minCommission);
            System.out.printf("  订单 %s 元 × %s = %s%s -> 收 %s 元%n",
                    yuan(fee), rateOf(DEFAULT_RATE), yuan(raw),
                    raw < minCommission ? " < 最低 1.00 元，按最低收" : "",
                    yuan(actual));
        }
        System.out.println("  9.9 元包邮单的佣金盖不住支付通道成本：没有下限闸，小单越多平台越亏。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把阶梯改成「10~50 万 85 折、50 万以上 7 折」，重算 GMV 62 万的佣金，验证分段递进仍然介于两种全额口径之间。
 * 2. 给费率表加「宠物服饰 6%」后再跑第 4 段，说明兜底价与正式价之间那笔差价该补收还是该退还。
 * 3. 思考题：阶梯按「月 GMV」统计时，退货订单要不要从 GMV 里扣掉？扣与不扣，商家会分别怎么钻规则？
 * ============================================================
 */
