/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：87-10
 * 课名：评价数据的产品化应用
 * ------------------------------------------------------------
 * 知识点：
 *   - **同一份评价数据有三个出口**：**搜索排序权重（Wilson 下界 × 时效衰减）、详情页展示（真实好评率 + 标签云）、商家经营分（好评率 + 售后率）**——**三出口共用一份数据，口径必须同源**。
 *   - **每个出口用不同的「正确口径」**：**排序用 Wilson 下界（防小样本）**、**展示用真实好评率（用户看得懂）**、**经营分用原始好评率（给商家自己看）**——**口径不同不是 bug，是各取所需**。
 *   - **时效衰减让评价有保质期**：**90 天内 ×1.0、90~180 天 ×0.8、更老 ×0.6**——**三年前的「质量好」对今天的决策价值很低**，**衰减系数全出口共用**。
 *   - **三出口不一致 = 口径漂移事故**：**搜索用的好评数与详情页展示的对不上，用户与运营同时发现**——**同源数据 + 统一重算任务，是三出口一致性的唯一保证**。
 *   - **出口变更要灰度**：**排序权重公式改动影响全站流量分配**，**先小流量验证 CTR 再全量**——**评价数据出口的变更是流量事故的高发区**。
 *   - 易错点：三出口各查各的库（数据漂移）；排序展示同一个值（用户看不懂 0.57）；衰减只加在排序没加在标签云；经营分用 Wilson（商家看不懂自己的分）；权重改动没有灰度。
 * ============================================================
 */

package com.heima.ch87;

import java.util.List;

public class ReviewReuse {
    static final double Z = 1.96;

    record ProductReview(String id, String name, long good, long bad, int avgAgeDays) {
        double rate() {
            return good * 100.0 / (good + bad);
        }

        double wilson() {
            double n = good + bad;
            double p = good / n;
            double z2 = Z * Z;
            double centre = p + z2 / (2 * n);
            double spread = Z * Math.sqrt((p * (1 - p) + z2 / (4 * n)) / n);
            return (centre - spread) / (1 + z2 / n);
        }

        double decay() {
            if (avgAgeDays <= 90) {
                return 1.0;
            }
            if (avgAgeDays <= 180) {
                return 0.8;
            }
            return 0.6;
        }

        double searchWeight() {
            return wilson() * decay();
        }
    }

    public static void main(String[] args) {
        List<ProductReview> products = List.of(
                new ProductReview("A", "新品（5 条全好评）", 5, 0, 10),
                new ProductReview("B", "爆款（样本充足）", 500, 40, 20),
                new ProductReview("E", "老品（评价陈旧）", 100, 50, 120));

        System.out.println("【1. 三出口共用一份数据，各用各的口径】");
        System.out.println("  出口 1 搜索排序：Wilson 下界 × 时效衰减（防小样本 + 防陈旧）");
        System.out.println("  出口 2 详情页：真实好评率 + 标签云（用户看得懂）");
        System.out.println("  出口 3 商家经营分：原始好评率 + 售后率（给商家自己看）");

        System.out.println();
        System.out.println("【2. 三出口实测】");
        for (ProductReview p : products) {
            System.out.printf("  %s %-16s 好评率 %5.1f%%  Wilson %.4f × 衰减 %.1f = 排序权重 %.3f%n",
                    p.id(), p.name(), p.rate(), p.wilson(), p.decay(), p.searchWeight());
        }
        System.out.println("  A 展示 100% 好评但排序权重只有 0.5655：展示归展示、排序归排序，两份数据各说各的实话。");
        System.out.println("  E 的 Wilson 0.588 不低，但评价平均 120 天，衰减 0.8 后权重只剩 0.470——陈旧评价没有保质期豁免。");

        System.out.println();
        System.out.println("【3. 口径一致性：三出口必须能互相核对】");
        long sumGood = 0;
        long sumBad = 0;
        for (ProductReview p : products) {
            sumGood += p.good();
            sumBad += p.bad();
        }
        long detailGood = 605;      // 详情页缓存里的累计好评数
        long detailBad = 90;
        boolean consistent = sumGood == detailGood && sumBad == detailBad;
        System.out.printf("  源数据好评 %d / 差评 %d；详情页缓存好评 %d / 差评 %d -> %s%n",
                sumGood, sumBad, detailGood, detailBad,
                consistent ? "一致" : "不一致（重算任务缺失或缓存未失效）");
        System.out.println("  一致性校验每天跑：三个出口各自缓存，缓存与源数据的差就是「重算任务」的漏单清单。");

        System.out.println();
        System.out.println("【4. 出口变更要灰度：排序公式是流量分配权】");
        System.out.printf("  若把衰减改成 90 天内 ×0.9：B 的权重 %.4f -> %.4f，全站排序会系统性变化%n",
                products.get(1).searchWeight(), products.get(1).wilson() * 0.9);
        System.out.println("  权重公式变更 = 全站流量重新分配：先 5% 流量验证 CTR 与转化，再全量——评价中台改参数像发布一样严肃（第 82 章）。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给商家经营分出口也加时效衰减，说明这会把商家历史差评「洗掉」，经营分该不该有保质期。
 * 2. 新增出口 4「客服话术推荐」（差评关键词推荐给客服），设计这个出口需要的额外字段与口径。
 * 3. 思考题：三出口一致性校验发现详情页缓存落后 2 小时——正常延迟还是事故？判据是什么？
 * ============================================================
 */
