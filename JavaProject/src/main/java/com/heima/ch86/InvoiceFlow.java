/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：86-08
 * 课名：发票与结算凭证
 * ------------------------------------------------------------
 * 知识点：
 *   - **开票口径先分清「谁给谁开、就什么金额开」**：**平台就「佣金 + 技术服务费」向商家开票（平台是服务方）**，**货款发票由商家自行开具**——**口径错一张，税务口径全错**。
 *   - **发票跟着结算科目走**：**开票金额 = 结算单对应科目净额**，**不能按 GMV 开也不能按实收开**——**科目与票一一对应，税务与结算才互相对得上**。
 *   - **售后要红冲不要作废**：**已开的蓝票只能开红字发票冲抵（引用原票号，一票一红）**，**作废已开出的票在税务上是违规动作**。
 *   - **累计净额守恒**：**Σ蓝票 + Σ红票 = 结算单对应科目净额**，**每天对一次**——**红冲漏开、重开都会让累计净额与结算单打架**。
 *   - **抬头与税号是最后的人工闸**：**纳税人识别号 15/18/20 位大写字母数字**，**格式不对直接拒**——**票开出去再红冲重开的成本远高于开票前校验**。
 *   - 易错点：按 GMV 开票（把佣金也开了）；红冲不引用原票号；作废代替红冲；售后忘了红冲；税号全角/小写混入；一张票跨多个结算科目。
 * ============================================================
 */

package com.heima.ch86;

import java.util.ArrayList;
import java.util.List;

public class InvoiceFlow {
    record Invoice(String no, boolean blue, long amountFen, String refNo) {
        long signedAmount() {
            return blue ? amountFen : -amountFen;
        }
    }

    static String yuan(long fen) {
        return String.format("%.2f", fen / 100.0);
    }

    // 纳税人识别号：15 / 18 / 20 位大写字母 + 数字
    static boolean validTaxNo(String taxNo) {
        int len = taxNo.length();
        if (len != 15 && len != 18 && len != 20) {
            return false;
        }
        for (int i = 0; i < len; i++) {
            char c = taxNo.charAt(i);
            boolean ok = (c >= '0' && c <= '9') || (c >= 'A' && c <= 'Z');
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    public static void main(String[] args) {
        System.out.println("【1. 开票口径：谁给谁开、就什么金额开】");
        System.out.println("  平台 -> 商家：就「佣金 + 技术服务费」开票（平台是服务提供方，科目来自结算单）");
        System.out.println("  商家 -> 平台/消费者：货款发票由商家自行开具，平台只传递开票请求");
        System.out.println("  口径铁律：开票金额 = 结算单对应科目净额，不按 GMV、不按实收");

        System.out.println();
        System.out.println("【2. 蓝票开具：按结算单服务费明细逐笔开】");
        List<Invoice> invoices = new ArrayList<>();
        long[] serviceFees = {200, 240, 200};          // 三笔正向服务费 2.00 / 2.40 / 2.00
        for (int i = 0; i < serviceFees.length; i++) {
            Invoice inv = new Invoice(String.format("INV-2026-11-%04d", i + 1), true, serviceFees[i], null);
            invoices.add(inv);
            System.out.printf("  蓝票 %s：服务费 %s 元%n", inv.no(), yuan(inv.amountFen()));
        }
        long blueSum = 0;
        for (Invoice inv : invoices) {
            blueSum += inv.signedAmount();
        }
        System.out.printf("  蓝票合计 %s 元（结算单正向服务费 6.40）%n", yuan(blueSum));

        System.out.println();
        System.out.println("【3. 售后红冲：红字发票引用原票号，一票一红】");
        Invoice red = new Invoice("INV-2026-11-R001", false, 30, "INV-2026-11-0002");
        invoices.add(red);
        System.out.printf("  红票 %s：- %s 元，引用原票 %s（售后返还服务费 0.30）%n",
                red.no(), yuan(red.amountFen()), red.refNo());
        System.out.println("  已开出的蓝票不能作废，只能红冲——作废在税务口径上是违规动作。");

        System.out.println();
        System.out.println("【4. 累计守恒：Σ蓝票 + Σ红票 = 结算科目净额】");
        long net = 0;
        for (Invoice inv : invoices) {
            net += inv.signedAmount();
        }
        long settleNet = 640 - 30;                     // 正向 6.40 - 返还 0.30
        System.out.printf("  累计净额 %s 元 vs 结算单服务费净额 %s 元 -> %s%n",
                yuan(net), yuan(settleNet), net == settleNet ? "守恒" : "不守恒");
        System.out.println("  红冲漏开或重开，这个等式当天就破——发票账与结算账每天对一次。");

        System.out.println();
        System.out.println("【5. 抬头税号校验：开票前的最后一道人工闸】");
        String[] candidates = {"91110108MA01X7AB2X", "91110108ma01x7ab2x", "123"};
        for (String taxNo : candidates) {
            boolean ok = validTaxNo(taxNo);
            System.out.printf("  %-20s（%d 位）-> %s%n", taxNo, taxNo.length(),
                    ok ? "格式合法，可开票" : "拒绝：位数不符或含小写/非法字符，先改后开");
        }
        System.out.println("  票开出去再红冲重开的成本，远高于开票前 10 毫秒的正则校验。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把售后红冲金额改成 50（超过原票 2.40），说明一张红票不能超过原票金额，超额部分该怎么处理。
 * 2. 给税号校验加「统一社会信用代码第 9~10 位是机关核发代码」的强校验，设计两组合法/非法样本验证。
 * 3. 思考题：商家要求「佣金和手续费分开两张票」——科目与票一一对应的原则下这算合理拆分还是口径混乱？怎么判？
 * ============================================================
 */
