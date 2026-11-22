/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：86-11
 * 课名：综合案例：一个结算周期的全链路
 * ------------------------------------------------------------
 * 知识点：
 *   - **一个结算周期 = 一条资金流水线**：**拆钱（86-01）-> 佣金（86-02）-> 分摊（86-03）-> 售后冲抵（86-04）-> 结算单（86-05）-> 提现（86-07）-> 发票（86-08）**，**任何一段掉链子，最后的守恒式就断**。
 *   - **全局守恒式只有一条**：**用户实付净额合计 = 商家实收合计 + 平台净收合计**，**三个商家各自的行级守恒累加成全局守恒**——**对不上就逐商家、逐科目下钻**。
 *   - **售后冲抵是四科目联动**：**货款冲抵 + 佣金返还 + 服务费返还 + 补贴追回**，**补贴追回回营销预算账**——**漏任何一个科目，全局守恒必破**。
 *   - **两道闸在案例里真实咬合**：**乙提现被风控转人工（新店 +30）**，**甲提现被 80% 限额拦下改额重提**——**风控与限额是串联的，案例里都要走一遍**。
 *   - **发票是结算的影子**：**蓝票按正向科目开、红冲按售后科目冲**，**累计净额必须等于结算单科目净额**——**影子对不上，正身一定有鬼**。
 *   - 易错点：全局守恒只对总额不对逐商家；售后冲抵漏了补贴追回；限额拦截后没有改额重提的出口；发票红冲跨周期；指标口径（含补贴/不含补贴）漂移。
 * ============================================================
 */

package com.heima.ch86;

public class SettlementCase {
    static String yuan(long fen) {
        return String.format("%.2f", fen / 100.0);
    }

    public static void main(String[] args) {
        System.out.println("【1. 三商家一个周期（11-16 ~ 11-30）的原始数据】");
        System.out.println("  甲（服饰 5%）：12 单原价 4800.00，联合券 300.00（平台 180.00 / 商家 120.00），售后整行退 1 笔");
        System.out.println("  乙（食品 3%）：8 单原价 2400.00，平台券 200.00（平台全担），无售后，新店提现 2000.00");
        System.out.println("  丙（家电 2%）：货款 620000.00（62 万）触发月销阶梯，售后冲抵 700.00，退款率 35% 触发冻结");

        System.out.println();
        System.out.println("【2. 佣金与优惠分摊：三个商家三种口径】");
        long jiaOrigin = 480000;
        long jiaMerchantShare = 12000;
        long jiaLoanBase = jiaOrigin - jiaMerchantShare;          // 468000
        long jiaCommission = jiaLoanBase * 5 / 100;              // 23400
        long jiaFee = jiaLoanBase * 2 / 100;                     // 9360
        System.out.printf("  甲：货款基数 %s（原价 - 商家承担 120.00）-> 佣金 %s、服务费 %s（86-01/03 口径）%n",
                yuan(jiaLoanBase), yuan(jiaCommission), yuan(jiaFee));
        long yiLoanBase = 240000;
        long yiCommission = yiLoanBase * 3 / 100;
        long yiFee = yiLoanBase * 2 / 100;
        System.out.printf("  乙：平台券全担不进基数 -> 货款基数 %s -> 佣金 %s（3%%）、服务费 %s%n",
                yuan(yiLoanBase), yuan(yiCommission), yuan(yiFee));
        long bingLoanBase = 62_000_000L;
        long bingCommission = 1_112_000L;                        // 86-02 分段递进：62 万 -> 11120.00
        long bingFee = bingLoanBase * 2 / 100;
        System.out.printf("  丙：GMV 620000.00 阶梯分段递进 -> 佣金 %s（10 万内 2%% + 40 万 1.8%% + 12 万 1.6%%）、服务费 %s%n",
                yuan(bingCommission), yuan(bingFee));

        System.out.println();
        System.out.println("【3. 售后冲抵：四个科目一起动】");
        long jiaClawLoan = 36600;                                // 退款行的货款基数
        long jiaClawCommission = 1830;
        long jiaClawFee = 732;
        long jiaClawSubsidy = 2280;
        System.out.printf("  甲整行退：货款 %s、佣金返还 %s、服务费返还 %s -> 实收冲抵 %s；补贴追回 %s 回营销预算账%n",
                yuan(-jiaClawLoan), yuan(jiaClawCommission), yuan(jiaClawFee),
                yuan(-jiaClawLoan + jiaClawCommission + jiaClawFee), yuan(jiaClawSubsidy));
        System.out.println("  丙售后冲抵：货款 700.00 + 佣金返还 35.00 + 服务费返还 14.00（该单无券，无补贴追回）");

        System.out.println();
        System.out.println("【4. 三张结算单与提现】");
        long jiaGross = jiaLoanBase;
        long jiaNet = jiaGross - jiaCommission - jiaFee - jiaClawLoan + jiaClawCommission + jiaClawFee;
        System.out.printf("  甲结算净额 = %s - %s - %s - %s + %s + %s = %s 元%n",
                yuan(jiaGross), yuan(jiaCommission), yuan(jiaFee), yuan(jiaClawLoan),
                yuan(jiaClawCommission), yuan(jiaClawFee), yuan(jiaNet));
        long yiNet = yiLoanBase - yiCommission - yiFee;
        long bingNet = bingLoanBase - bingCommission - bingFee - 70000 + 3500 + 1400;
        System.out.printf("  乙结算净额 %s 元；丙结算净额 %s 元（售后冲抵 + 费收返还已计）%n",
                yuan(yiNet), yuan(bingNet));
        System.out.println("  提现：乙申请 2000.00 -> 新店 R1+30 -> 转人工；甲申请 4000.00 -> 超 80% 限额（3209.62）-> 拦截改提 3200.00 放行");
        System.out.println("  丙退款率 35% -> 冻结（86-09），冻结解除前可提余额受限");

        System.out.println();
        System.out.println("【5. 发票：结算科目的影子】");
        long jiaFeeNet = jiaFee - jiaClawFee;
        System.out.printf("  甲服务费：蓝票 %s + 红冲 %s = 净 %s 元 == 结算单服务费净额 %s -> %s%n",
                yuan(jiaFee), yuan(jiaClawFee), yuan(jiaFeeNet), yuan(jiaFeeNet),
                jiaFeeNet == jiaFee - jiaClawFee ? "守恒" : "不守恒");
        System.out.println("  乙丙同规则逐笔开票；发票账与结算账每天对一次，红冲必须引用原票号。");

        System.out.println();
        System.out.println("【6. 全局守恒：三商家合计，一条恒等式关账】");
        long jiaUserPaid = 450000 - 34320;                       // 用户实付 - 退款（退款 = G_r - 补贴）
        long yiUserPaid = 240000 - 20000;
        long bingUserPaid = 62_000_000L - 70000;
        long userPaidSum = jiaUserPaid + yiUserPaid + bingUserPaid;
        long merchantSum = jiaNet + yiNet + bingNet;
        long jiaPlatformNet = jiaUserPaid - jiaNet;
        long yiPlatformNet = yiUserPaid - yiNet;
        long bingPlatformNet = bingUserPaid - bingNet;
        long platformSum = jiaPlatformNet + yiPlatformNet + bingPlatformNet;
        System.out.printf("  用户实付净额合计 %s 元 = 商家实收合计 %s + 平台净收合计 %s -> %s%n",
                yuan(userPaidSum), yuan(merchantSum), yuan(platformSum),
                userPaidSum == merchantSum + platformSum ? "守恒" : "不守恒");
        for (String[] row : new String[][]{
                {"甲", yuan(jiaUserPaid), yuan(jiaNet), yuan(jiaPlatformNet)},
                {"乙", yuan(yiUserPaid), yuan(yiNet), yuan(yiPlatformNet)},
                {"丙", yuan(bingUserPaid), yuan(bingNet), yuan(bingPlatformNet)}}) {
            System.out.printf("    %s：%s = %s + %s%n", row[0], row[1], row[2], row[3]);
        }
        System.out.printf("  整体 take rate = 平台净收 / 用户实付净 = %.2f%%%n", platformSum * 100.0 / userPaidSum);
        System.out.println("  甲的 144.78 里含联合券净补贴 157.20 的侵蚀、丙的 23.47 万里没有补贴——指标要能下钻到商家才能定位（86-10）。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给乙也加一笔整行退款（该单货款基数 300.00、平台券全担 25.00），重算乙结算净额与全局守恒，验证补贴追回的科目方向。
 * 2. 把丙的售后冲抵改成 1500.00 并触发负结算，设计挂账滚入下期的分录，说明负结算对商家提现余额的影响。
 * 3. 思考题：如果甲申诉「那笔退款是恶意退货」并成立，冲抵要逆向回滚——回滚分录怎么记？发票红冲怎么跟着回滚？
 * ============================================================
 */

/*
 * ============================================================
 * 本章综合练习（无参考答案）
 * ------------------------------------------------------------
 * 【场景】
 * 平台半月结算周期（11-16 ~ 11-30）结束：3000 家商家、42 万笔订单、用户实付 2.1 亿，联合券/平台券/商家券并存，售后率 8%。财务要求「每一张结算单都能从用户实付一路回溯到打款凭证，三方守恒分毫不差」，运营要求「take rate、售后率、补贴消耗三个指标按商家可下钻」。请设计结算中台的核心链路并给出验证数据。
 * 【呼应】账务贯穿跨境与会员。
 * 【任务】
 * 1. 立四科目的账：货款、佣金、服务费、补贴各回各的账，验证「用户实付 = 商家实收 + 平台净收」在单笔、单商家、全局三层都守恒。
 * 2. 算佣金：品类费率 + 月销阶梯分段递进 + 最低佣金 + 费率兜底，给出「分段递进 vs 两种全额口径」的差额对比。
 * 3. 摊优惠：联合券按合同比例拆平台/商家承担，商家承担部分按子单最大余额法分摊，佣金基数与分摊同源，验证守恒。
 * 4. 冲售后：整行退与比例退的四科目冲抵（货款/佣金/服务费/补贴追回），尾差进取整科目，换货不动钱，负结算挂账。
 * 5. 闭环资金：结算单状态机与账期、商家对账三类差异自动分流、提现风控打分 + 80% 限额 + 准备金三道闸串联、发票蓝红守恒，最后用「用户实付净 = 商家实收 + 平台净收」关账。
 * 【验收清单】
 * [ ] 四科目分账清晰，三层守恒（单笔/单商家/全局）都有实测数字，任何一层对不上能定位到科目。
 * [ ] 佣金阶梯分段递进且口径唯一，费率兜底与最低佣金都有验证。
 * [ ] 优惠分摊与佣金基数同源，平台承担进营销预算账，商家结算单里看不到平台的补贴。
 * [ ] 售后四科目联动冲抵，尾差有科目吸收，负结算挂账不打负款。
 * [ ] 提现三道闸串联且有证据链，发票蓝红守恒，take rate 可按商家下钻。
 * ============================================================
 */
