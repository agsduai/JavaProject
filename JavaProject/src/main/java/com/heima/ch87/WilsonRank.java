/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：87-03
 * 课名：评价排序：Wilson 下界
 * ------------------------------------------------------------
 * 知识点：
 *   - **按好评率排序会被小样本骗**：**2 好评 100% 压过 500 好评 92%**——**好评率是点估计，没有回答「这个比例有多可信」**。
 *   - **Wilson 下界是「置信区间下沿」**：**score = (p̂ + z²/2n − z·√((p̂(1−p̂) + z²/4n)/n)) / (1 + z²/n)**，**z 取 1.96（95% 置信）**——**样本越小、下界被压得越低**，**排序天然偏向「样本多且好评高」的商品**。
 *   - **全 5 好评的小样本下界只有 0.57**：**n=5、好评率 100% 的商品排在 n=540、92.6% 之后**——**这不是不公平，是统计上诚实的表现**。
 *   - **Wilson 是「排序用」，不是「展示用」**：**详情页仍展示真实好评率**，**排序权重用下界**——**两份数据各有用途，混用会同时欺骗用户和运营**。
 *   - **z 是可调的置信参数**：**z=1.28（80%）压得轻、z=2.58（99%）压得狠**——**z 越大越保守，新品越难冲进头部**，**按品类评价量级定 z**。
 *   - 易错点：好评率排序不做最小样本过滤就上线；Wilson 分展示给用户（用户看不懂 0.57）；z 拍脑袋全品类一刀切；只算好评不算追评；样本变化不重算排序。
 * ============================================================
 */

package com.heima.ch87;

import java.util.List;

public class WilsonRank {
    static final double Z = 1.96;              // 95% 置信

    record Product(String id, String name, long good, long bad) {
        long total() {
            return good + bad;
        }

        double rate() {
            return good * 100.0 / total();
        }

        double wilson() {
            double n = total();
            double p = good / n;
            double z = Z;
            double z2 = z * z;
            double centre = p + z2 / (2 * n);
            double spread = z * Math.sqrt((p * (1 - p) + z2 / (4 * n)) / n);
            return (centre - spread) / (1 + z2 / n);
        }
    }

    public static void main(String[] args) {
        List<Product> products = List.of(
                new Product("A", "新品（刚上架）", 5, 0),
                new Product("B", "爆款（成熟期）", 500, 40),
                new Product("C", "老品（稳定期）", 50, 5),
                new Product("D", "次新品（爬坡中）", 9, 1));

        System.out.println("【1. 四个商品的好评率：按这个排序会出大问题】");
        System.out.printf("  %-4s %-14s %8s %8s %10s%n", "商品", "名称", "好评", "差评", "好评率");
        for (Product p : products) {
            System.out.printf("  %-4s %-14s %8d %8d %9.1f%%%n", p.id(), p.name(), p.good(), p.bad(), p.rate());
        }
        System.out.println("  A 只有 5 条评价却 100% 好评——按好评率它排第一，可 5 条样本说明不了什么。");

        System.out.println();
        System.out.println("【2. Wilson 下界：给每个好评率打上「可信度折扣」】");
        System.out.printf("  %-4s %-14s %8s %9s %10s%n", "商品", "名称", "好评率", "Wilson下界", "排名变化");
        Product[] byRate = products.stream()
                .sorted((a, b) -> Double.compare(b.rate(), a.rate())).toArray(Product[]::new);
        java.util.Map<String, Integer> rateRank = new java.util.LinkedHashMap<>();
        for (int i = 0; i < byRate.length; i++) {
            rateRank.put(byRate[i].id(), i + 1);
        }
        Product[] byWilson = products.stream()
                .sorted((a, b) -> Double.compare(b.wilson(), a.wilson())).toArray(Product[]::new);
        for (int i = 0; i < byWilson.length; i++) {
            Product p = byWilson[i];
            System.out.printf("  %-4s %-14s %7.1f%% %10.4f   %d -> %d%s%n",
                    p.id(), p.name(), p.rate(), p.wilson(), rateRank.get(p.id()), i + 1,
                    rateRank.get(p.id()) != i + 1 ? "  ←" : "");
        }

        System.out.println();
        System.out.println("【3. 为什么 A 的 100% 只值 0.5655】");
        Product a = products.get(0);
        System.out.printf("  n=5、p̂=1.0：分子 = 1.0 + %.4f - %.4f = %.4f；分母 = 1 + %.4f = %.4f%n",
                Z * Z / (2 * a.total()), Z * Math.sqrt((0 + Z * Z / (4 * a.total())) / a.total()),
                a.wilson() * (1 + Z * Z / a.total()), Z * Z / a.total(),
                1 + Z * Z / a.total());
        System.out.printf("  Wilson 下界 %.4f：5 条 100%% 好评在 95%% 置信下只能说「真实好评率至少约 57%%」%n", a.wilson());
        Product b = products.get(1);
        System.out.printf("  B 的 n=540、p̂=%.1f%%：下界 %.4f，与真实好评率只差 %.4f——样本越大折扣越小%n",
                b.rate(), b.wilson(), b.rate() / 100 - b.wilson());

        System.out.println();
        System.out.println("【4. z 的取值：置信度越高越保守】");
        String[] labels = {"80%（z=1.28）", "95%（z=1.96）", "99%（z=2.58）"};
        double[] zs = {1.28, 1.96, 2.58};
        for (int i = 0; i < zs.length; i++) {
            System.out.printf("  置信 %s -> A 的下界 %.4f%n", labels[i], wilsonWith(a.good(), a.bad(), zs[i]));
        }
        System.out.println("  z 越大下界越低：新品冲榜越难。评价量大的品类可以用大 z，评价稀少的品类用小 z。");
        System.out.println("  铁律：Wilson 只进排序权重，详情页仍展示真实好评率——两份数据各有用途，混用两头都骗。");
    }

    static double wilsonWith(long good, long bad, double z) {
        double n = good + bad;
        double p = good / n;
        double z2 = z * z;
        double centre = p + z2 / (2 * n);
        double spread = z * Math.sqrt((p * (1 - p) + z2 / (4 * n)) / n);
        return (centre - spread) / (1 + z2 / n);
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把 A 的评价数从 5 条涨到 100 条（好评率保持 100%），重算 Wilson 下界，验证「样本越大折扣越小」。
 * 2. 给排序权重加「时效衰减」（90 天内 ×1.0、90~180 天 ×0.8），设计一个好评率高但评价很老的商品被挤下榜的样例。
 * 3. 思考题：商家要求「不足 10 条评价的商品不参与排序」——这条规则和 Wilson 下界解决的是同一个问题吗？谁更公平？
 * ============================================================
 */
