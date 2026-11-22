/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：88-05
 * 课名：智能客服与机器人分流
 * ------------------------------------------------------------
 * 知识点：
 *   - **机器人分流的目标是「解决率」，不是「转人工率最低」**：**查物流/退款进度/开发票三类自助率天然高**——**把该机器人的做满，比把复杂问题硬留在机器人手里有价值得多**。
 *   - **直转与逼转是两种转人工**：**投诉/舆情关键词直转（P1，尊重情绪）**；**机器人连续答不上被用户逼转（愤怒值累计）**——**逼转的每一条都是机器人知识库的欠账**。
 *   - **愤怒值是强制升级的扳机**：**同一会话机器人未解决一次 +1，愤怒 >= 2 强制转人工并打「情绪标」**——**坐席看到情绪标先安抚，别上来就念话术**。
 *   - **意图识别本期用关键词组**：**命中组即定意图**，**未命中走「兜底话术 + 追问一次」**——**与 87-05 标签抽取同一套规则机制，升级成模型不改架构**。
 *   - **机器人会话也要进质检**：**答非所问的对话是知识库缺陷清单**——**机器人的「未解决」比人工的更值得分析，因为它是可批量修复的**。
 *   - 易错点：投诉关键词直转做成机器人先拦一遍（火上浇油）；愤怒值没有上限强制升级；机器人会话不进质检；知识库更新无版本；分流率当 KPI 而解决率没人看。
 * ============================================================
 */

package com.heima.ch88;

import java.util.ArrayList;
import java.util.List;

public class BotTriage {
    record Intent(String name, List<String> keywords, boolean botResolvable, boolean directTransfer) {
    }

    record SessionResult(String id, String path, int anger, String outcome) {
    }

    static final int ANGER_LIMIT = 2;

    static boolean containsAny(String text, List<String> keywords) {
        for (String k : keywords) {
            if (text.contains(k)) {
                return true;
            }
        }
        return false;
    }

    public static void main(String[] args) {
        List<Intent> intents = List.of(
                new Intent("退款进度", List.of("退款", "到账"), true, false),
                new Intent("查物流", List.of("物流", "到哪", "发货"), true, false),
                new Intent("开发票", List.of("发票"), true, false),
                new Intent("投诉舆情", List.of("投诉", "假货", "举报"), false, true));

        String[][] sessions = {
                {"S1", "我的物流到哪了", "我的物流到哪了"},
                {"S2", "退款什么时候到账", "退款什么时候到账"},
                {"S3", "订单能开发票吗", "订单能开发票吗"},
                {"S4", "物流太慢了，我要投诉", "物流太慢了，我要投诉"},
                {"S5", "这东西是假货，我要举报", "这东西是假货，我要举报"},
                {"S6", "为什么我的优惠没生效", "我说了优惠没生效，听不懂吗"},
                {"S7", "退换货可以上门取件吗", "到底能不能上门取件，说清楚"},
                {"S8", "物流单号帮我查下", "物流单号帮我查下"},
                {"S9", "退款到哪里了", "退款到哪里了"},
                {"S10", "我要举报这个店", "我要举报这个店"}};

        System.out.println("【1. 意图规则表（关键词组 -> 机器人/直转）】");
        for (Intent it : intents) {
            System.out.printf("  %-6s <- %-22s 机器人可解 %s，投诉类直转 %s%n",
                    it.name(), String.join("/", it.keywords()),
                    it.botResolvable() ? "是" : "否", it.directTransfer() ? "是" : "否");
        }
        System.out.println("  愤怒值机制：机器人未解决一次 +1，愤怒 >= " + ANGER_LIMIT + " 强制转人工并打「情绪标」");

        System.out.println();
        System.out.println("【2. 十个会话逐个分流】");
        int botSolved = 0;
        int direct = 0;
        int forced = 0;
        for (String[] s : sessions) {
            String first = s[1];
            // 直转类意图优先匹配：投诉/舆情不能被「物流」「退款」等词抢先拦截
            Intent hit = null;
            for (Intent it : intents) {
                if (it.directTransfer() && containsAny(first, it.keywords())) {
                    hit = it;
                    break;
                }
            }
            if (hit == null) {
                for (Intent it : intents) {
                    if (containsAny(first, it.keywords())) {
                        hit = it;
                        break;
                    }
                }
            }
            SessionResult r;
            if (hit != null && hit.directTransfer()) {
                direct++;
                r = new SessionResult(s[0], "直转人工", 0, "P1 工单，尊重情绪先转");
            } else if (hit != null && hit.botResolvable()) {
                botSolved++;
                r = new SessionResult(s[0], "机器人自助", 0, "命中意图「" + hit.name() + "」，自助解决");
            } else {
                // 未命中意图：机器人兜底话术，用户重复追问愤怒值累加
                int anger = 1;
                boolean hitLater = false;
                for (int u = 2; u < s.length; u++) {
                    for (Intent it : intents) {
                        for (String k : it.keywords()) {
                            if (s[u].contains(k) && it.botResolvable()) {
                                hitLater = true;
                            }
                        }
                    }
                    if (!hitLater) {
                        anger++;
                    }
                }
                forced++;
                r = new SessionResult(s[0], "逼转人工", anger,
                        anger >= ANGER_LIMIT ? "愤怒 " + anger + " 强制转人工 + 情绪标" : "转人工");
            }
            System.out.printf("  %-4s 首句「%s」-> %-6s 愤怒 %d  %s%n",
                    r.id(), first, r.path(), r.anger(), r.outcome());
        }

        System.out.println();
        System.out.println("【3. 分流统计：转人工率不是唯一 KPI】");
        System.out.printf("  机器人解决 %d、直转 %d、逼转 %d -> 转人工率 %d%%（直转 %d + 逼转 %d）%n",
                botSolved, direct, forced, (direct + forced) * 100 / 10, direct, forced);
        System.out.println("  直转 3 条都是投诉/舆情（应该的）；逼转 2 条是知识库欠账——把「上门取件规则」补进知识库，");
        System.out.println("  S7 就能被机器人接住。分流的目标是解决率，转人工率只是它的影子。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给机器人加「转人工按钮出现时机」规则（愤怒 >=1 即展示按钮），重演 S6/S7，观察用户是点了按钮还是继续打字。
 * 2. 新增意图「催发货」（关键词：催发货/几天了还没），验证它与「查物流」的命中顺序会不会冲突。
 * 3. 思考题：机器人解决率从 55% 提到 70%，人工坐席反而忙不过来——留下来的人工会话有什么特征？怎么排班应对？
 * ============================================================
 */
