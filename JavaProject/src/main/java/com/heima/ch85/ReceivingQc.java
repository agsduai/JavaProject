/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：85-08
 * 课名：收货质检与上架
 * ------------------------------------------------------------
 * 知识点：
 *   - **收货先过「三单匹配」**：**采购单（PO）、发货通知（ASN）、实收数**，**三方对齐才入账**——**任何一方对不上都是差异单，不能先收后说**。
 *   - **全检不可能，抽样是唯一现实方案**：**按批量查抽样表（GB/T 2828.1 思想）得到样本量 n 与判定数 Ac/Re**——**批越大样本占比越低，这是统计学给的成本曲线**。
 *   - **Ac/Re 是「接收/拒收」的硬线**：**样本不良数 ≤ Ac 接收整批；≥ Re 拒收整批转全检**——**拒收不是退回去，是「全检挑不良 + 索赔」，好货照样上架**。
 *   - **短溢装要有阈值**：**≤2% 记档放行，>2% 差异单 + 部分交货**——**阈值太紧差异单淹没团队，太松库存账悄悄失真**。
 *   - **入账是三处联动**：**实物 + 上架数、可售 + 上架数、PO 未关闭量 − 上架数**，**三处一次事务完成**——**漏一处，85-01 的恒等式就断了**。
 *   - 易错点：实收直接按 ASN 抄（ASN 是供应商说的不是实际）；抽样检出不良只退不良件不整批判定；拒收整批退货（好货也被退）；入账漏了 PO 联动导致重复补货。
 * ============================================================
 */

package com.heima.ch85;

public class ReceivingQc {
    // 简化抽样表（AQL 1.0，正常检查一般 II 水平的常用三档）
    record Plan(long lotMin, long lotMax, int sample, int accept, int reject) {
        boolean matches(long lot) {
            return lot >= lotMin && lot <= lotMax;
        }
    }

    static final Plan[] PLANS = {
            new Plan(121, 320, 32, 0, 1),
            new Plan(321, 500, 50, 1, 2),
            new Plan(501, 1200, 80, 2, 3),
            new Plan(1201, 3200, 125, 3, 4)};

    static Plan planFor(long lot) {
        for (Plan p : PLANS) {
            if (p.matches(lot)) {
                return p;
            }
        }
        return PLANS[PLANS.length - 1];
    }

    public static void main(String[] args) {
        System.out.println("【1. 三单匹配：PO / ASN / 实收，三方对齐才入账】");
        match("PO-1", 500, 480, 480);
        match("PO-3", 300, 300, 295);
        System.out.println("  PO-1 的 20 件短装在 85-07 已提前发现：收货前就知道，索赔与补单都来得及。");

        System.out.println();
        System.out.println("【2. 抽样方案：按批量查表得到 n 与 Ac/Re】");
        System.out.printf("  %-12s %8s %8s %8s %8s%n", "批量区间", "样本量n", "Ac接收", "Re拒收", "样本占比");
        for (Plan p : PLANS) {
            System.out.printf("  %4d~%-8d %8d %8d %8d %7.1f%%%n",
                    p.lotMin(), p.lotMax() + 1, p.sample(), p.accept(), p.reject(),
                    p.sample() * 100.0 / ((p.lotMin() + p.lotMax()) / 2.0));
        }
        System.out.println("  批越大样本占比越低：最大档只抽 5.7%，最小档要抽 14.5%——全检的成本是抽样表帮省下的。");

        System.out.println();
        System.out.println("【3. 两次质检：同样查表，两种结局】");
        qc("PO-3", 295, 0);
        qc("PO-4", 1000, 3);

        System.out.println();
        System.out.println("【4. 拒收不是退回去，是「全检挑不良 + 索赔」】");
        System.out.printf("  PO-4 全检 %d 件：挑出 9 件不良 -> %d 件合格上架，9 件退供应商 + 按合同索赔%n",
                1000, 991);
        System.out.printf("  不良率 9/%d = %.2f%%，超过 AQL 1.0 的约定 -> 索赔有据%n", 1000, 9 * 100.0 / 1000);
        System.out.println("  整批退回等于把 991 件好货也拒之门外——断货的代价远比挑拣的人工贵。");

        System.out.println();
        System.out.println("【5. 入账三处联动：实物 / 可售 / PO 未关闭量】");
        long physicalBefore = 3200;
        long physicalAfter = physicalBefore + 991;
        System.out.printf("  实物账：%d + %d = %d 件（WMS 同步推送 v+1，见 85-02）%n",
                physicalBefore, 991, physicalAfter);
        System.out.printf("  可售账：+ %d 件（无预占占用，上架即可卖）%n", 991);
        System.out.printf("  PO-4 未关闭量：1000 - 991(上架) - 9(退供) = %d -> 状态转 DONE，停止补货触发%n",
                1000 - 991 - 9);
        System.out.printf("  校验：991 + 9 == 1000 -> %s；三处联动一次事务完成，漏一处恒等式就断%n",
                991 + 9 == 1000 ? "对得上" : "对不上");
    }

    static void match(String po, long poQty, long asnQty, long received) {
        long asnGap = poQty - asnQty;
        long recvGap = asnQty - received;
        String asnVerdict = Math.abs(asnGap) * 100.0 / poQty > 2
                ? "ASN 短装超 2% -> 差异单，PO 转部分交货" : "ASN 与 PO 一致";
        String recvVerdict = Math.abs(recvGap) * 100.0 / asnQty > 2
                ? "实收差超 2% -> 差异单" : "实收差 <= 2%，记档放行";
        System.out.printf("  %s：PO %d / ASN %d / 实收 %d -> %s；%s -> %s%n",
                po, poQty, asnQty, received, asnVerdict, "ASN vs 实收差 " + Math.abs(recvGap) + " 件", recvVerdict);
    }

    static void qc(String po, long lot, int defects) {
        Plan p = planFor(lot);
        String verdict;
        if (defects >= p.reject()) {
            verdict = String.format("%d >= Re %d -> 拒收整批，转全检", defects, p.reject());
        } else if (defects <= p.accept()) {
            verdict = String.format("%d <= Ac %d -> 接收整批", defects, p.accept());
        } else {
            verdict = "介于 Ac/Re 之间，加严复查";
        }
        System.out.printf("  %s：批 %d 件 -> n=%d，Ac=%d，Re=%d；抽检不良 %d 件：%.1f%% -> %s%n",
                po, lot, p.sample(), p.accept(), p.reject(), defects,
                defects * 100.0 / p.sample(), verdict);
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给 PO-3 的实收改成 290（差 10 件，3.3%），重走三单匹配，说明这 10 件该由谁承担、库存账怎么处理。
 * 2. 把抽样表加一档「1201~3200 -> n=125, Ac=5, Re=6」，验证批 2000 件检出 5 件的判定会从拒收变接收，说明 Ac 放宽的风险。
 * 3. 思考题：全检挑出的 9 件不良里，质检员漏检了 3 件流到了上架货里——抽检方案再准也防不了漏检，靠什么兜底？
 * ============================================================
 */
