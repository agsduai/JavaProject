/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：85-06
 * 课名：采购单与供应商协同
 * ------------------------------------------------------------
 * 知识点：
 *   - **采购单是一个状态机**：**草稿 → 已审批 → 已下单 → 部分到货 → 完成**，**旁支取消**，**用白名单迁移表拒绝非法跳转**——**与第 83 章券状态机同一套写法**。
 *   - **供应商评分不是唯低价**：**准时率 40% + 合格率 40% + 价格分 20%**，**价格分 = 最低价/该家报价**——**便宜的供应商如果老迟到，总分照样垫底**。
 *   - **份额上限防「一家独大」**：**评分最高的供应商最多拿 70%**，**供应链单点风险必须摊开**——**份额是采购的治理规则，不是算法结果**。
 *   - **MOQ 是硬约束**：**剩余需求凑不满任何一家的最小起订量时，要么破例并单（审批）要么并入下期（承担缺口风险）**——**算法给出选项，人来拍板**。
 *   - **账期是采购的隐藏成本**：**30 天账期 = 供应商借给平台一笔无息资金**，**比价时要把账期一起算**，**不能只看单价**。
 *   - 易错点：状态机用 if 链漏掉取消路径；评分权重写死不按品类调（生鲜准时率权重应更高）；份额上限没给审批通道；MOQ 校验放在下单后而不是分配前。
 * ============================================================
 */

package com.heima.ch85;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class PurchaseOrder {
    enum State {DRAFT, APPROVED, ORDERED, PARTIAL, DONE, CANCELLED}

    // 白名单迁移表：只允许列出的边
    static final Map<State, Set<State>> ALLOWED = new EnumMap<>(Map.of(
            State.DRAFT, EnumSet.of(State.APPROVED, State.CANCELLED),
            State.APPROVED, EnumSet.of(State.ORDERED, State.CANCELLED),
            State.ORDERED, EnumSet.of(State.PARTIAL, State.DONE, State.CANCELLED),
            State.PARTIAL, EnumSet.of(State.DONE, State.CANCELLED),
            State.DONE, EnumSet.noneOf(State.class),
            State.CANCELLED, EnumSet.noneOf(State.class)));

    record Supplier(String id, String name, double onTimeRate, double qualityRate,
                    double unitPrice, long moq, int paymentDays) {
        double priceScore(double lowest) {
            return lowest / unitPrice * 100;
        }

        double totalScore(double lowest) {
            return onTimeRate * 0.4 + qualityRate * 0.4 + priceScore(lowest) * 0.2;
        }
    }

    public static void main(String[] args) {
        System.out.println("【1. 采购单状态机：合法迁移矩阵】");
        for (State from : State.values()) {
            List<String> to = ALLOWED.get(from).stream().map(Enum::name).sorted().toList();
            System.out.printf("  %-9s -> %s%n", from,
                    to.isEmpty() ? "（终态，不可再变）" : String.join(", ", to));
        }

        System.out.println();
        System.out.println("【2. 非法迁移被白名单拒绝】");
        System.out.printf("  已完成 -> 再下单：%s（完成是终态，追加采购要新建单）%n",
                ALLOWED.get(State.DONE).contains(State.ORDERED) ? "允许（错！）" : "拒绝");
        System.out.printf("  已取消 -> 再下单：%s（取消是终态，重开要新建采购单留下完整轨迹）%n",
                ALLOWED.get(State.CANCELLED).contains(State.ORDERED) ? "允许（错！）" : "拒绝");
        System.out.printf("  草稿 -> 直接完成：%s（必须先审批再下单，一步都不能跳）%n",
                ALLOWED.get(State.DRAFT).contains(State.DONE) ? "允许（错！）" : "拒绝");

        System.out.println();
        System.out.println("【3. 供应商评分：准时率 40% + 合格率 40% + 价格分 20%】");
        List<Supplier> suppliers = List.of(
                new Supplier("S1", "华东乳业", 96, 99, 9.5, 300, 30),
                new Supplier("S2", "南方牧场", 88, 97, 9.2, 200, 15),
                new Supplier("S3", "北岭牧场", 99, 99.5, 9.8, 100, 30));
        double lowest = suppliers.stream().mapToDouble(Supplier::unitPrice).min().orElse(0);
        for (Supplier s : suppliers) {
            System.out.printf("  %-3s %-6s 准时 %.0f%%（贡献 %.2f） 合格 %.1f%%（贡献 %.2f） 报价 %.2f（价格分 %.1f）-> 总分 %.2f%n",
                    s.id(), s.name(), s.onTimeRate(), s.onTimeRate() * 0.4,
                    s.qualityRate(), s.qualityRate() * 0.4,
                    s.unitPrice(), s.priceScore(lowest), s.totalScore(lowest));
        }
        Supplier best = suppliers.get(2);
        Supplier cheapest = suppliers.get(1);
        System.out.printf("  评分最高 %s %.2f 分，最便宜 %s %.2f 分 -> 选 %s：准时率好 %d 个百分点，值 %.2f 元差价%n",
                best.id(), best.totalScore(lowest), cheapest.id(), cheapest.totalScore(lowest), best.id(),
                (long) (best.onTimeRate() - cheapest.onTimeRate()),
                best.unitPrice() - cheapest.unitPrice());

        System.out.println();
        System.out.println("【4. MOQ 与份额分配：需求 312 件（85-05 的 SKU-A 补货量）】");
        long demand = 312;
        long shareCap = (long) Math.floor(demand * 0.7);       // 评分最高者份额 ≤70%
        System.out.printf("  %s MOQ %d，份额上限 70%% = %d 件 -> 分 %d 件（>= MOQ，可行）%n",
                best.id(), best.moq(), shareCap, shareCap);
        long left = demand - shareCap;
        for (Supplier s : List.of(suppliers.get(1), suppliers.get(0))) {
            if (s == best) {
                continue;
            }
            if (left >= s.moq()) {
                System.out.printf("  剩 %d 件 -> %s（MOQ %d）可接%n", left, s.id(), s.moq());
            } else {
                System.out.printf("  剩 %d 件 -> %s（MOQ %d）接不了，%s（MOQ %d）也接不了%n",
                        left, s.id(), s.moq(),
                        suppliers.get(0).id(), suppliers.get(0).moq());
                break;
            }
        }
        System.out.println("  方案一：S3 破例吃满 312 件（份额 100% 超上限，需采购总监审批），金额 312 × 9.80 = 3057.60 元");
        System.out.println("  方案二：本期只订 218 件，剩 94 件并入下期（94 ÷ 日均 40 = 2.35 天的量，缺口风险自担）");
        System.out.println("  算法给出两个可行解与代价，拍板留给采购——MOQ、份额、缺口三者必然打架，别指望一个公式全解。");

        System.out.println();
        System.out.println("【5. 下单与账期：应付挂账 30 天】");
        System.out.printf("  采购单 PO-20261124-01：%s，%d 件 × %.2f = %.2f 元，账期 %d 天%n",
                best.id(), 312, best.unitPrice(), 312 * best.unitPrice(), best.paymentDays());
        System.out.printf("  账期价值：%.2f 元在仓库里多转 30 天，相当于一笔无息资金%n",
                312 * best.unitPrice());
        System.out.printf("  状态推进：DRAFT -> APPROVED -> ORDERED%s%n",
                "（下一站 PARTIAL 分批到货，接 85-07 在途）");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给生鲜品类单独调权重（准时率 60%、合格率 30%、价格 10%），重算排名，说明为什么权重必须按品类分。
 * 2. 把需求改成 900 件，重算份额分配，验证三家中两家能凑满 MOQ、方案不再需要破例。
 * 3. 思考题：S3 份额超上限吃满 312 件后，如果这家供应商当天出质量事故，断货风险有多大？份额上限到底是防什么？
 * ============================================================
 */
