/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：85-10
 * 课名：库存持有成本与补货预算
 * ------------------------------------------------------------
 * 知识点：
 *   - **持有成本由三件套构成**：**资金占用 8% + 仓储 6% + 折损 4% = 18%/年**——**压在货架上不动，每年悄悄吃掉 18% 的货值**。
 *   - **持有成本与缺货成本是一对**：**安全库存多 1 件花持有成本，少 1 件冒缺货损失**——**平衡点就是 85-04 的服务水平档位，两边都要算成钱才能比**。
 *   - **周转次数 = 年出货成本 / 平均库存金额**：**周转天数 = 365 / 次数**——**它与 85-03 的周转天数同一口径，一个是次数一个是天数**。
 *   - **补货预算要按「优先分」分配而不是先到先得**：**优先分 = ABC 权重 + 断货加急**，**按分排序累加到预算为止**——**砍掉的永远是 C 类不紧急的大批量**。
 *   - **现金流视角**：**库存每多转一次，钱就多回笼一次**；**周转 9.7 次/年意味着同样资金能做 9.7 轮生意**——**压库存不是省钱，是把钱冻在仓库里**。
 *   - 易错点：持有成本只算资金不算仓储折损；缺货成本只算毛利不算客诉；预算按申请先后而不是优先分；周转用售价算（应按出货成本）；预算落选的 C 类单下月自动复活不复审。
 * ============================================================
 */

package com.heima.ch85;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class InventoryCost {
    // 资金占用 8% + 仓储 6% + 折损 4%
    static final double CAPITAL = 0.08;
    static final double STORAGE = 0.06;
    static final double SHRINK = 0.04;
    static final double HOLD_RATE = CAPITAL + STORAGE + SHRINK;

    record ReplenishReq(String id, String sku, String tier, boolean urgent, double amountWan) {
        int tierWeight() {
            return switch (tier) {
                case "A" -> 3;
                case "B" -> 2;
                default -> 1;
            };
        }

        int score() {
            return tierWeight() + (urgent ? 2 : 0);
        }
    }

    public static void main(String[] args) {
        System.out.println("【1. 持有成本三件套】");
        System.out.printf("  资金占用 %.0f%% + 仓储 %.0f%% + 折损 %.0f%% = %.0f%%/年%n",
                CAPITAL * 100, STORAGE * 100, SHRINK * 100, HOLD_RATE * 100);
        System.out.println("  货值 100 元的库存放一年，仅持有成本就吃掉 18 元——压库存不是省钱。");

        System.out.println();
        System.out.println("【2. 单 SKU 年持有成本与周转（SKU-A 冷鲜牛乳）】");
        double unitValue = 12;        // 货值口径
        double unitCost = 9;          // 进价口径（算周转用成本）
        double avgStock = 1500;
        double daily = 40;
        double grossPerUnit = 5;
        double holdingPerYear = avgStock * unitValue * HOLD_RATE;
        System.out.printf("  平均库存 %.0f 件 × 货值 %.0f 元 × %.0f%% = %.0f 元/年%n",
                avgStock, unitValue, HOLD_RATE * 100, holdingPerYear);
        double annualCost = daily * 365 * unitCost;
        double turns = annualCost / (avgStock * unitCost);
        System.out.printf("  年出货成本 %.0f × 365 × %.0f = %.0f 元；周转次数 = %.0f / %.0f = %.1f 次/年（%.1f 天）%n",
                daily, unitCost, annualCost, annualCost, avgStock * unitCost, turns, 365 / turns);
        System.out.println("  同样的钱一年能做 9.7 轮生意：周转越快，现金流越好。");

        System.out.println();
        System.out.println("【3. SS 三档的价格 vs 缺货的代价】");
        int[] ss = {12, 15, 19};
        for (int i = 0; i < ss.length; i++) {
            System.out.printf("  服务水平 %s：SS %d 件 -> 年持有 %.0f 元%n",
                    i == 0 ? "90%" : i == 1 ? "95%" : "98%", ss[i], ss[i] * unitValue * HOLD_RATE);
        }
        double holdStep = (ss[2] - ss[1]) * unitValue * HOLD_RATE;
        System.out.printf("  95%% -> 98%% 多压 %d 件，年持有只多 %.0f 元；一次缺货 %d 件就损失 %d 元毛利 -> 加一档划算%n",
                ss[2] - ss[1], holdStep, 100, 100 * (long) grossPerUnit);
        System.out.println("  但 98% 档通常还配套更大采购批量（EOQ），持有成本要连批量一起算——单独比 SS 会低估。");

        System.out.println();
        System.out.println("【4. 补货预算分配：优先分 = ABC 权重 + 断货加急】");
        List<ReplenishReq> reqs = List.of(
                new ReplenishReq("R1", "冷鲜牛乳", "A", true, 5.5),
                new ReplenishReq("R2", "实木书桌", "A", false, 7.6),
                new ReplenishReq("R3", "保温杯", "B", true, 3.2),
                new ReplenishReq("R4", "常温酸奶", "B", false, 2.4),
                new ReplenishReq("R5", "手机壳", "C", true, 1.1),
                new ReplenishReq("R6", "羽绒被", "C", false, 45.2));
        double totalAsk = 0;
        for (ReplenishReq r : reqs) {
            totalAsk += r.amountWan();
        }
        double budget = 18;
        System.out.printf("  本月补货预算 %.1f 万，候选 6 张单合计 %.1f 万 -> 必须砍 %.1f 万%n",
                budget, totalAsk, totalAsk - budget);
        List<ReplenishReq> sorted = new ArrayList<>(reqs);
        sorted.sort(Comparator.comparingInt(ReplenishReq::score).reversed()
                .thenComparingDouble(ReplenishReq::amountWan));
        double spent = 0;
        List<ReplenishReq> approved = new ArrayList<>();
        List<ReplenishReq> rejected = new ArrayList<>();
        for (ReplenishReq r : sorted) {
            if (spent + r.amountWan() <= budget) {
                approved.add(r);
                spent += r.amountWan();
                System.out.printf("  批准 %-4s %-6s %s类%s 优先分 %d，金额 %.1f 万（累计 %.1f 万）%n",
                        r.id(), r.sku(), r.tier(), r.urgent() ? "+加急" : "  ",
                        r.score(), r.amountWan(), spent);
            } else {
                rejected.add(r);
            }
        }
        System.out.println("  落选清单：");
        for (ReplenishReq r : rejected) {
            System.out.printf("    %-4s %-6s %s类 优先分 %d，金额 %.1f 万 -> 下月复审，不自动复活%n",
                    r.id(), r.sku(), r.tier(), r.score(), r.amountWan());
        }
        System.out.printf("  砍掉的 %.1f 万里 C 类占 %.1f 万：ABC 分层在预算上的意义就是把长尾的大批量往后放%n",
                totalAsk - spent, 45.2);

        System.out.println();
        System.out.println("【5. 汇总：库存账上的三个钱】");
        System.out.printf("  持有成本 %.0f 元/年（SKU-A 一家）——是压库存的利息%n", holdingPerYear);
        System.out.printf("  缺货成本 %d 元/百件——是断货的代价，服务水平在两者之间找平衡%n", 100 * (long) grossPerUnit);
        System.out.printf("  补货预算 %.1f 万/月——是花钱的闸门，优先分决定钱先流向 A 类加急单%n", budget);
        System.out.println("  三个钱都对得上，85-01 到 85-09 的账才算真正闭环。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把折损率从 4% 改成 12%（生鲜），重算持有成本与 98% 档是否还划算，说明生鲜为什么倾向小批量高频次。
 * 2. 给预算分配加「同分时 A 类优先于 C 类」的规则，重算 R2/R5 的顺序，说明这个 tie-break 会保护谁。
 * 3. 思考题：预算砍掉 C 类 45.2 万的大批量后，这家 C 类供应商以涨价 3% 威胁最小起订量——接还是不接？算给谁看？
 * ============================================================
 */
