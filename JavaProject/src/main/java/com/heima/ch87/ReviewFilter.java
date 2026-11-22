/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：87-02
 * 课名：评价文本质量过滤
 * ------------------------------------------------------------
 * 知识点：
 *   - **文本过滤是「规则打分」不是「关键词一票否决」**：**过短 +30、非汉字占比高 +25、模板复用 +35**，**敏感词一票拦截**——**与 84-08/86-07 同一套打分哲学**。
 *   - **判级三档：通过 / 机审 / 拦截**：**>=60 拦截、30~59 进机审队列、<30 直接展示**——**机审是规则与人工之间的缓冲带，拦截必须能给出命中规则**。
 *   - **模板复用检测用「最长公共子串」**：**与历史评价连续重复 6 字以上即视为模板**——**水军靠模板复制走量，复用率是他们的命门**，**动态规划 O(n×m) 纯 JDK 可算**。
 *   - **历史库只收「通过」的文本**：**拦截与机审不进库**，**同模板第二条会漏检（漏斗效应）**——**固有盲区要靠 87-06 行为识别补位，不能指望文本规则包打天下**。
 *   - **敏感词是一票拦截不是打分**：**涉「假货/退款给我」等投诉性词汇直接进人工**——**打分体系处理质量问题，一票体系处理合规问题，两者不混**。
 *   - 易错点：长度阈值按字符算 emoji 算多字；复制检测拿「本单评价」互比（要拿历史库）；敏感词表不放版本；机审队列没有超时回流；拦截不给理由导致申诉全是糊涂账。
 * ============================================================
 */

package com.heima.ch87;

import java.util.ArrayList;
import java.util.List;

public class ReviewFilter {
    static final int R_SHORT = 30;        // R1 长度 < 10 字符
    static final int R_NON_HANZI = 25;    // R2 非汉字占比 > 60%
    static final int R_TEMPLATE = 35;     // R3 与历史评价最长公共子串 >= 6
    static final int BLOCK_THRESHOLD = 60;
    static final int MANUAL_THRESHOLD = 30;
    static final int LCS_MIN = 6;

    record Filtered(String id, String text, int score, List<String> hits, String grade) {
    }

    static String gradeOf(int score, boolean sensitive) {
        if (sensitive || score >= BLOCK_THRESHOLD) {
            return "拦截";
        }
        if (score >= MANUAL_THRESHOLD) {
            return "机审";
        }
        return "通过";
    }

    static int hanziCount(String s) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x4E00 && c <= 0x9FFF) {
                n++;
            }
        }
        return n;
    }

    // 最长公共子串（连续），动态规划
    static int lcs(String a, String b) {
        int[][] dp = new int[a.length() + 1][b.length() + 1];
        int best = 0;
        for (int i = 1; i <= a.length(); i++) {
            for (int j = 1; j <= b.length(); j++) {
                if (a.charAt(i - 1) == b.charAt(j - 1)) {
                    dp[i][j] = dp[i - 1][j - 1] + 1;
                    best = Math.max(best, dp[i][j]);
                }
            }
        }
        return best;
    }

    public static void main(String[] args) {
        String[] texts = {
                "质量很好，物流也快，包装严实，值得回购！",   // T1
                "好",                                     // T2
                "!!!!!!",                                 // T3
                "质量很好，物流也快，包装严实，值得回购！",   // T4（复制 T1）
                "质量不错，物流很快，第二次回购了！",         // T5
                "这店卖假货，大家小心",                     // T6
                "质量很好，物流也",                         // T7（T1 的截断复制）
                "😂😂😂哈哈哈"};                          // T8
        List<String> history = new ArrayList<>();
        String[] sensitiveWords = {"假货", "退款给我", "举报"};

        System.out.println("【1. 规则表：打分项与阈值】");
        System.out.println("  R1 长度 < 10 字符 +30   R2 非汉字占比 > 60% +25");
        System.out.println("  R3 模板复用（与历史 LCS >= 6）+35");
        System.out.println("  R4 敏感词（假货/退款给我/举报）-> 一票拦截");
        System.out.println("  判级：<30 通过；30~59 机审；>=60 拦截");

        System.out.println();
        System.out.println("【2. 八条评价逐条打分（历史库随处理滚动追加）】");
        int pass = 0;
        int manual = 0;
        int block = 0;
        for (int i = 0; i < texts.length; i++) {
            String t = texts[i];
            int score = 0;
            List<String> hits = new ArrayList<>();
            boolean sensitive = false;
            if (t.length() < 10) {
                score += R_SHORT;
                hits.add("R1过短+30");
            }
            int hz = hanziCount(t);
            if ((t.length() - hz) * 100 / t.length() > 60) {
                score += R_NON_HANZI;
                hits.add("R2非汉字+25");
            }
            int bestLcs = 0;
            for (String h : history) {
                bestLcs = Math.max(bestLcs, lcs(t, h));
            }
            if (bestLcs >= LCS_MIN) {
                score += R_TEMPLATE;
                hits.add("R3模板复用+35(LCS=" + bestLcs + ")");
            }
            for (String w : sensitiveWords) {
                if (t.contains(w)) {
                    sensitive = true;
                    hits.add("R4敏感词[" + w + "]一票拦截");
                }
            }
            String grade = gradeOf(score, sensitive);
            if (grade.equals("通过")) {
                pass++;
            } else if (grade.equals("机审")) {
                manual++;
            } else {
                block++;
            }
            System.out.printf("  T%d「%s」-> %3d 分 [%s] -> %s%n",
                    i + 1, t.length() > 16 ? t.substring(0, 16) + "…" : t,
                    sensitive ? 100 : score, String.join(" ", hits), grade);
            if (grade.equals("通过")) {
                history.add(t);              // 只有通过的进历史库，供后续模板比对
            }
        }

        System.out.println();
        System.out.println("【3. 判级统计与两点教训】");
        System.out.printf("  通过 %d 条、机审 %d 条、拦截 %d 条（共 %d 条）%n", pass, manual, block, texts.length);
        System.out.println("  T4 与 T1 全文相同但只得了 35 分进机审：单靠文本规则拦不死水军，还要靠 87-06 的行为特征；");
        System.out.println("  T7 是 T1 的截断复制，过短 30 分叠加模板复用 35 分才过拦截线——多规则叠加才可靠。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把 R1 的阈值从 10 字符改成 20 字符，重算八条的判级，观察哪些正常评价被误伤、误伤率怎么算。
 * 2. 新增规则「与历史评价两两相似度（LCS/较长文本）> 60% +30」，验证 T4 会从机审升级到拦截。
 * 3. 思考题：只有通过的文本进历史库——如果水军文本先被拦截，同模板的第二条反而检测不到，这个「漏斗效应」怎么补？
 * ============================================================
 */
