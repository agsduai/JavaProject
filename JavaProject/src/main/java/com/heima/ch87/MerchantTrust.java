/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：87-08
 * 课名：商家信任分与处罚联动
 * ------------------------------------------------------------
 * 知识点：
 *   - **信任分是商家行为扣分的累计账**：**满分 100 起步**，**刷单确认 -10/次、差评率超阈值 -5/周、投诉成立 -8/起、虚假宣传 -15/次**——**扣分规则进配置，每次扣分留凭证**。
 *   - **等级四档对应处罚**：**>=90 优秀、70~89 正常、40~69 观察（搜索降权）、<40 高危（限流 + 冻结提现）**——**处罚联动 86-09 的冻结闸，信任分是那个闸的输入**。
 *   - **分数要能回放**：**每个扣分项带事件单号与凭证**，**商家申诉扣分可逆**——**只有当前分数没有流水，申诉一来就抓瞎**。
 *   - **恢复机制给改正留门**：**连续 30 天无违规每周 +2**——**信任分一扣到底的体系，商家会破罐破摔**，**恢复慢但要有**。
 *   - **打击团伙要连坐**（87-07 的团伙账号绑定同一商家）：**团伙刷单按团伙涉案次数扣，不是按账号数扣**——**打击规模而不是打击人数**。
 *   - 易错点：扣分没有凭证与流水；等级阈值写死不按类目调；处罚直接清退没有观察档；恢复机制缺失；连坐把误伤账号一起封。
 * ============================================================
 */

package com.heima.ch87;

public class MerchantTrust {
    static final int START = 100;
    static final int EXCELLENT = 90;
    static final int WATCH = 40;

    enum Grade {
        EXCELLENT("优秀（流量倾斜）"), NORMAL("正常"), OBSERVE("观察（搜索降权）"), HIGH_RISK("高危（限流 + 冻结提现）");

        final String action;

        Grade(String action) {
            this.action = action;
        }
    }

    static Grade gradeOf(int score) {
        if (score >= EXCELLENT) {
            return Grade.EXCELLENT;
        }
        if (score >= 70) {
            return Grade.NORMAL;
        }
        if (score >= WATCH) {
            return Grade.OBSERVE;
        }
        return Grade.HIGH_RISK;
    }

    record Penalty(String event, String reason, int delta) {
    }

    public static void main(String[] args) {
        Penalty[] penalties = {
                new Penalty("EV-01", "刷单确认（87-07 团伙涉案第 1 次）", -10),
                new Penalty("EV-02", "刷单确认（团伙涉案第 2 次）", -10),
                new Penalty("EV-03", "差评率 9% 超阈值 8%（周检）", -5),
                new Penalty("EV-04", "投诉成立（发货不符）", -8),
                new Penalty("EV-05", "虚假宣传（活动图与实物不符）", -15),
                new Penalty("EV-06", "刷单确认（团伙涉案第 3 次，87-07 团伙整体立案）", -10),
                new Penalty("EV-07", "刷单确认（团伙涉案第 4 次）", -10),
                new Penalty("EV-08", "刷单确认（团伙涉案第 5 次）", -10)};

        System.out.println("【1. 扣分规则表】");
        System.out.println("  刷单确认 -10/次   差评率超阈值 -5/周   投诉成立 -8/起   虚假宣传 -15/次");
        System.out.println("  等级：>=90 优秀  70~89 正常  40~69 观察（搜索降权）  <40 高危（限流+冻结提现）");

        System.out.println();
        System.out.println("【2. 商家 X 的扣分流水：每一笔都能回放】");
        int score = START;
        for (Penalty p : penalties) {
            score += p.delta();
            Grade g = gradeOf(score);
            System.out.printf("  %-5s %-32s %+3d -> %3d 分（%s）%n",
                    p.event(), p.reason(), p.delta(), score, g.action);
        }

        System.out.println();
        System.out.println("【3. 处罚联动：等级变化触发的动作】");
        System.out.println("  67 分进入观察档：搜索结果降权、活动报名受限——商家第一次收到「黄牌」，仍有改正空间；");
        System.out.println("  22 分进入高危档：搜索限流 + 冻结提现（联动 86-09 的冻结闸）+ 保证金预警——清退只留给屡教不改者。");

        System.out.println();
        System.out.println("【4. 恢复机制：给改正留门】");
        int recovered = score;
        int weeks = 0;
        while (recovered < WATCH && weeks < 12) {
            recovered += 2;
            weeks++;
        }
        System.out.printf("  连续 30 天无违规每周 +2：从 %d 分回到观察线 %d 分需要 %d 周%n", score, WATCH, weeks);
        System.out.println("  恢复慢是有意的：信任的重建比崩塌慢一个量级——但门必须开着，破罐破摔对平台没有任何好处。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 新增规则「差评率连续 3 周超阈值翻倍扣分（-5、-10、-20）」，设计流水并观察商家会不会一学期滑到高危。
 * 2. 把恢复速率改成每周 +5，重算回到 70 分（正常档）需要几周，说明恢复太快会被「养号套现」钻空子。
 * 3. 思考题：团伙连坐扣分后，团伙里唯一有正常真实订单的老账号申诉成立——扣分回滚到团伙其他人吗？设计回滚规则。
 * ============================================================
 */
