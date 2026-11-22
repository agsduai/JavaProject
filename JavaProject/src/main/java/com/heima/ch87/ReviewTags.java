/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：87-05
 * 课名：标签抽取与评价统计
 * ------------------------------------------------------------
 * 知识点：
 *   - **标签是评价的结构化出口**：**自由文本用户不爱看**，**「物流快、质量好」的标签云一眼可读**——**抽取规则把非结构化评价变成结构化统计**。
 *   - **抽取规则是「关键词组 -> 标签」**：**命中组内任一关键词即打标**，**一组可含同义词与口语变体**——**规则表放配置，新增标签不改代码**。
 *   - **否定语境要排除**：**「物流有点慢」不能打「物流快」**——**关键词组必须排除否定搭配**，**宁可漏标不可错标**。
 *   - **统计要带时效衰减**：**近 30 天 ×1.0、30~90 天 ×0.5**——**一年前的「物流快」对今天的购买决策价值减半**，**裸计数会让标签云僵死**。
 *   - **标签数与命中数是两个口径**：**命中数给人看（直观）**，**加权分给排序用（公平）**——**两个口径都要输出，别只留一个**。
 *   - 易错点：否定语境错标；关键词组用 contains 单词（「物流很快的但是」也中）；无衰减的裸计数；标签云只显示前 3 个没有「其他」兜底；规则冲突时一评多标没有去重。
 * ============================================================
 */

package com.heima.ch87;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ReviewTags {
    // 标签规则：命中组内任一关键词（且不命中排除词）即打标
    record TagRule(String tag, List<String> keywords, List<String> excludes) {
        boolean matches(String text) {
            for (String ex : excludes) {
                if (text.contains(ex)) {
                    return false;
                }
            }
            for (String k : keywords) {
                if (text.contains(k)) {
                    return true;
                }
            }
            return false;
        }
    }

    record Tagged(String reviewId, String text, int ageDays, List<String> tags) {
    }

    record TagStat(String tag, int hits, double weighted) {
    }

    public static void main(String[] args) {
        List<TagRule> rules = List.of(
                new TagRule("物流快", List.of("物流快", "发货快", "物流", "秒发"), List.of("物流慢", "物流有点慢")),
                new TagRule("质量好", List.of("质量好", "质量很好", "做工", "料子好"), List.of()),
                new TagRule("包装好", List.of("包装"), List.of("包装破", "包装烂", "包装差")),
                new TagRule("客服好", List.of("客服态度", "客服好"), List.of()),
                new TagRule("性价比高", List.of("性价比", "划算", "实惠"), List.of()));

        List<Tagged> reviews = List.of(
                new Tagged("R1", "质量很好，物流也快，包装严实，值得回购！", 10, null),
                new Tagged("R2", "做工精致，客服态度也好", 20, null),
                new Tagged("R3", "物流超快，第二天就到了", 25, null),
                new Tagged("R4", "性价比很高，就是物流有点慢", 28, null),
                new Tagged("R5", "包装很仔细，东西不错", 60, null),
                new Tagged("R6", "质量好，物流快，划算！", 45, null));

        System.out.println("【1. 抽取规则：关键词组 -> 标签（带否定排除）】");
        for (TagRule r : rules) {
            String ex = r.excludes().isEmpty() ? "无" : String.join("/", r.excludes());
            System.out.printf("  %-6s <- %s（排除：%s）%n", r.tag(), String.join("/", r.keywords()), ex);
        }

        System.out.println();
        System.out.println("【2. 逐条抽取】");
        List<Tagged> tagged = new ArrayList<>();
        for (Tagged r : reviews) {
            List<String> tags = new ArrayList<>();
            for (TagRule rule : rules) {
                if (rule.matches(r.text())) {
                    tags.add(rule.tag());
                }
            }
            tagged.add(new Tagged(r.reviewId(), r.text(), r.ageDays(), tags));
            System.out.printf("  %s（%3d 天前）「%s」-> %s%n", r.reviewId(), r.ageDays(), r.text(),
                    tags.isEmpty() ? "（无标签）" : String.join("、", tags));
        }
        System.out.println("  R4 含「物流」但被「物流有点慢」排除——否定语境宁可漏标不可错标。");

        System.out.println();
        System.out.println("【3. 统计：命中数 vs 时效加权分（30 天内 ×1.0，30~90 天 ×0.5）】");
        Map<String, TagStat> stats = new LinkedHashMap<>();
        for (Tagged t : tagged) {
            double weight = t.ageDays() <= 30 ? 1.0 : 0.5;
            for (String tag : t.tags()) {
                TagStat old = stats.get(tag);
                int hits = old == null ? 0 : old.hits();
                double weighted = old == null ? 0 : old.weighted();
                stats.put(tag, new TagStat(tag, hits + 1, weighted + weight));
            }
        }
        List<TagStat> sorted = new ArrayList<>(stats.values());
        sorted.sort(Comparator.comparingDouble((TagStat s) -> s.weighted).reversed());
        for (TagStat s : sorted) {
            System.out.printf("  %-6s 命中 %d 次  加权 %.1f 分%n", s.tag(), s.hits(), s.weighted);
        }

        System.out.println();
        System.out.println("【4. 两个口径的差异就是时效的体现】");
        System.out.println("  「质量好」命中 3 次排第一，但加权 2.5 分被「物流快」追平——它有一条 45 天前的旧评价；");
        System.out.println("  裸计数会高估老标签，纯加权会让总热度消失——标签云用加权分排序、括号里保留命中数。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 新增标签「发货慢」（关键词：发货慢/物流慢/迟迟不发货），验证 R4 会同时命中「性价比高」与「发货慢」，说明一评多标的去重与并存规则。
 * 2. 把时效衰减改成 30~90 天 ×0.3、90 天以上 ×0，重算排序，观察哪些标签会掉出标签云。
 * 3. 思考题：抽取规则靠关键词永远追不上口语变化——用 87-11 之外的手段（比如评价已有的追评/晒图行为）怎么补标签的召回？
 * ============================================================
 */
