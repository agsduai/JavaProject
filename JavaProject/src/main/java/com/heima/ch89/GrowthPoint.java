/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：89-02
 * 课名：成长值算法与保级
 * ------------------------------------------------------------
 * 知识点：
 *   - **成长值来源 = 消费主项 + 行为辅项**：**消费 1 元 = 1 分（不封顶）**，**评价带图 +20、签到 +5、互动 +2 等行为分按日封顶 50**——**封顶防「刷行为涨等级」，不封顶防不住**。
 *   - **封顶是「按日」不是「按笔」**：**一天 10 条带图评价也只计 50 分**——**行为分的天花板要压在消费分之下**，**等级的主驱动永远是真实消费**。
 *   - **滚动 12 个月而不是累计**：**窗口滑动，去年的成长值自然滑出**——**累计制会让十年老用户躺着升钻石**，**滚动制让等级始终反映「最近一年的价值」**。
 *   - **保级观察期是降级的缓冲带**：**观察期内达标即保级**，**同时给「冲刺包」（消费翻倍成长值）**——**降级成本高，挽留成本低，先挽留**。
 *   - **大促冲刺是天然的等级杠杆**：**活动期成长值 ×2**，**只对「差一点达标」的人群定向开放**——**全员翻倍等于通货膨胀**。
 *   - 易错点：行为分不封顶（刷子冲钻石）；成长值与积分混为一谈；滚动窗口没实现（只增不减）；保级规则不公示；翻倍活动无人群定向。
 * ============================================================
 */

package com.heima.ch89;

public class GrowthPoint {
    static final int DAILY_BEHAVIOR_CAP = 50;      // 行为分每日封顶
    static final int GOLD_THRESHOLD = 5_000;

    record Month(int consumeFen, int behaviorPoints) {
    }

    static String yuan(long fen) {
        return String.format("%.2f", fen / 100.0);
    }

    public static void main(String[] args) {
        // 12 个月滚动窗口：消费分不封顶，行为分按日封顶 50
        Month[] months = {
                new Month(80_000, 60), new Month(45_000, 50), new Month(120_000, 62),
                new Month(30_000, 45), new Month(66_000, 55), new Month(88_000, 58),
                new Month(52_000, 48), new Month(90_000, 60), new Month(35_000, 52),
                new Month(70_000, 56), new Month(150_000, 65), new Month(24_000, 44)};

        long consumeGrowth = 0;
        long behaviorRaw = 0;
        long behaviorCapped = 0;
        System.out.println("【1. 12 个月滚动成长值：消费 1 元 = 1 分，行为分按日封顶 50】");
        for (int i = 0; i < months.length; i++) {
            Month m = months[i];
            long consume = m.consumeFen() / 100;
            long behavior = Math.min(m.behaviorPoints(), DAILY_BEHAVIOR_CAP);
            consumeGrowth += consume;
            behaviorRaw += m.behaviorPoints();
            behaviorCapped += behavior;
            System.out.printf("  第 %2d 月：消费 %10s -> %4d 分；行为 %2d 分（封顶计 %2d）%n",
                    i + 1, yuan(m.consumeFen()), consume, m.behaviorPoints(), behavior);
        }
        long total = consumeGrowth + behaviorCapped;
        System.out.printf("  合计：消费 %d 分 + 行为 %d 分（原始 %d，封顶掉 %d）= 成长值 %d 分 -> %s%n",
                consumeGrowth, behaviorCapped, behaviorRaw, behaviorRaw - behaviorCapped, total,
                total >= GOLD_THRESHOLD ? "金卡" : "银卡");

        System.out.println();
        System.out.println("【2. 滚动窗口：去年的成长值自然滑出】");
        System.out.printf("  第 1 月滑出窗口：消费 %d 分 + 行为 %d 分离开累计 -> 成长值 %d -> %d%n",
                months[0].consumeFen() / 100, DAILY_BEHAVIOR_CAP, total, total - 800 - 50);
        System.out.println("  滚动制下「躺着升钻石」不可能：等级永远反映最近一年的价值贡献。");

        System.out.println();
        System.out.println("【3. 保级观察期：金卡到期差 200 分】");
        long expiring = GOLD_THRESHOLD - 200;
        long sprintBonus = 40000;                  // 冲刺包：活动期消费成长值 ×2
        long consumeNeeded = 200;
        long sprintConsume = consumeNeeded / 2;    // 翻倍后只需消费一半
        System.out.printf("  到期成长值 %d（差 %d 分）-> 保级观察期 3 个月，冲刺包：消费成长值 ×2%n",
                expiring, GOLD_THRESHOLD - expiring);
        System.out.printf("  原需消费 %d 元，冲刺包内只需 %d 元 -> 保级成功率显著提升，且只对差一点的人群开放%n",
                consumeNeeded, sprintConsume);
        System.out.println("  全员成长值翻倍 = 通货膨胀；定向冲刺包 = 用最小成本保住最接近的用户。");

        System.out.println();
        System.out.println("【4. 成长值与积分的边界】");
        System.out.println("  成长值：只增不减（滚动窗口），决定身份与权益，不可消费；");
        System.out.println("  积分（89-04）：可获取可消耗可过期，是「可花的钱」——两者混账，等级系统必被薅穿。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把行为分每日封顶从 50 提到 200，重算 12 个月成长值，观察刷行为用户的等级会不会越级。
 * 2. 新增「负向成长值」（退款扣回对应成长值），设计 12 个月含 2 笔退款的序列并验证滚动计算。
 * 3. 思考题：冲刺包只对「差一点达标」人群开放——「差一点」的阈值怎么定？定宽了有什么通货膨胀风险？
 * ============================================================
 */
