/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：87-04
 * 课名：评分均值：贝叶斯平均
 * ------------------------------------------------------------
 * 知识点：
 *   - **简单均值会被小样本拉偏**：**2 条评价全 5 分就是 5.0 满分**，**与 300 条评价的 4.5 并排展示就是误导**——**均值没有回答「这 2 条有多可信」**。
 *   - **贝叶斯平均 = (C·m + Σr) / (C + n)**：**C 是先验权重（相当于「虚拟的 C 条评价」）**，**m 是全局平均分**——**样本越小越被拉向全局均值，样本越大越接近真实均值**。
 *   - **C 是「保守程度」旋钮**：**C=5 轻度保守、C=50 强保守**，**C=0 退化为简单均值**——**按品类评价量级调 C，新品多的品类用大 C**。
 *   - **m 必须周期性重算**：**全局均值漂移（大促差评多）后旧 m 会系统性偏移**——**m 是统计口径，不是常量**。
 *   - **与 Wilson 分工明确**：**Wilson 管好评率的排序（87-03）**，**贝叶斯管评分均值的展示**——**好评率看比例，评分看水平，两个口径别混用**。
 *   - 易错点：用简单均值排序展示；C=0（等于没做）；m 写死三年不更新；小样本商品与头部商品同屏对比均值；把贝叶斯均值又拿去当好评率。
 * ============================================================
 */

package com.heima.ch87;

import java.util.Arrays;
import java.util.List;

public class BayesianAverage {
    static final double PRIOR_C = 10;         // 先验权重：相当于 10 条虚拟评价
    static final double GLOBAL_M = 4.2;       // 全局平均分（周期性重算）

    record Product(String id, String name, int[] ratings) {
        double plainMean() {
            return Arrays.stream(ratings).average().orElse(0);
        }

        double bayesian(double c, double m) {
            double sum = 0;
            for (int r : ratings) {
                sum += r;
            }
            return (c * m + sum) / (c + ratings.length);
        }
    }

    public static void main(String[] args) {
        List<Product> products = List.of(
                new Product("X", "新品（3 条评价）", new int[]{5, 5, 4}),
                new Product("Y", "爆款（300 条评价，均值 4.5）", mock300(4.5)),
                new Product("Z", "刚上架（2 条评价）", new int[]{5, 5}));

        System.out.println("【1. 简单均值的陷阱】");
        for (Product p : products) {
            System.out.printf("  %-28s 简单均值 %.2f（n=%d）%n", p.name(), p.plainMean(), p.ratings.length);
        }
        System.out.println("  Z 只有 2 条评价就 5.00 满分，与 Y 的 4.50 同屏展示——用户以为 Z 更好，其实只是样本少。");

        System.out.println();
        System.out.printf("【2. 贝叶斯平均 = (C·m + Σr) / (C + n)，C=%.0f、m=%.1f（全局均值）】%n", PRIOR_C, GLOBAL_M);
        System.out.printf("  先验的含义：默认每个商品「自带」%.0f 条 %.1f 分的虚拟评价%n", PRIOR_C, GLOBAL_M);
        for (Product p : products) {
            double sum = 0;
            for (int r : p.ratings()) {
                sum += r;
            }
            double bayes = p.bayesian(PRIOR_C, GLOBAL_M);
            System.out.printf("  %-28s (%.0f×%.1f + %.0f) / (%.0f + %d) = %.2f%n",
                    p.name(), PRIOR_C, GLOBAL_M, sum, PRIOR_C, p.ratings.length, bayes);
        }

        System.out.println();
        System.out.println("【3. 对比：排名在两种口径下完全不同】");
        System.out.printf("  %-4s %-26s %10s %10s%n", "商品", "名称", "简单均值", "贝叶斯均值");
        Product[] byPlain = products.stream()
                .sorted((a, b) -> Double.compare(b.plainMean(), a.plainMean())).toArray(Product[]::new);
        for (Product p : byPlain) {
            System.out.printf("  %-4s %-26s %10.2f %10.2f%n", p.id(), p.name(), p.plainMean(),
                    p.bayesian(PRIOR_C, GLOBAL_M));
        }
        System.out.println("  简单均值排序：Z(5.00) > X(4.67) > Y(4.50)；贝叶斯排序：Y(4.49) > Z(4.33) > X(4.31)——");
        System.out.println("  小样本被拉向全局均值 4.2，爆款几乎不动：贝叶斯让「样本少的商品」先证明自己再上榜。");

        System.out.println();
        System.out.println("【4. 先验 C 是保守程度旋钮（以 X 为例）】");
        Product x = products.get(0);
        for (double c : new double[]{0, 5, 10, 50}) {
            System.out.printf("  C=%.0f -> X 的贝叶斯均值 %.2f%s%n", c, x.bayesian(c, GLOBAL_M),
                    c == 0 ? "（退化为简单均值）" : c == 50 ? "（强保守，几乎贴着全局均值）" : "");
        }
        System.out.println("  C=50 时 X 被拉到 4.23：新品多的品类用大 C，评价充足的品类用小 C。");

        System.out.println();
        System.out.println("【5. 与 Wilson 的分工】");
        System.out.println("  Wilson 下界（87-03）：管「好评率」的排序，比例口径");
        System.out.println("  贝叶斯平均（本课）：管「评分均值」的展示与排序，水平口径");
        System.out.println("  两个口径解决两个问题：好评率高不等于评分高，评分高不等于可信——分开算、分开用、别互相顶替。");
    }

    // 构造 300 条、均值恰为 4.5 的模拟评价：150 条 5 分 + 150 条 4 分 = 1350 分
    static int[] mock300(double mean) {
        int[] r = new int[300];
        for (int i = 0; i < 300; i++) {
            r[i] = i < 150 ? 5 : 4;
        }
        return r;
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把全局均值 m 从 4.2 改成 4.6（大促后好评下滑），重算三个商品的贝叶斯均值，观察谁的排名变了。
 * 2. 新增一个 1000 条评价、均值 4.3 的商品 W，验证贝叶斯均值几乎等于简单均值，说明 C 对大样本的影响趋于零。
 * 3. 思考题：详情页展示贝叶斯均值还是简单均值？用户发现「3 条评价 4.31 分」与自己心算不一致会不会投诉？怎么解释？
 * ============================================================
 */
