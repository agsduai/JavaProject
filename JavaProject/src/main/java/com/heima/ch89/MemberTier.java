/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：89-01
 * 课名：会员体系全景与等级模型
 * ------------------------------------------------------------
 * 知识点：
 *   - **会员体系是「分层运营」的骨架**：**83 章的券是活动工具**，**会员等级是长期身份**——**等级决定权益，权益决定留存，留存决定 LTV**。
 *   - **等级由「滚动 12 个月成长值」决定**：**普通 -> 银卡 1000 -> 金卡 5000 -> 铂金 20000 -> 钻石 50000**——**成长值是积分，不是钱：积分可花，成长值只涨不跌**。
 *   - **降级要有缓冲**：**到期成长值不足不立刻降级**，**给 3 个月保级观察期**——**一夜降级是最伤忠诚的动作**，**降级通知比降级本身重要**。
 *   - **等级是入口不是终点**：**等级解锁权益（89-03）、积分倍率（89-04）、触达优先级（89-08）**——**没有权益支撑的等级就是一张空头名片**。
 *   - **会员身份单一事实来源**：**等级判定只认成长值服务**，**页面、券系统、客服各自缓存**——**等级不一致的客诉是最难解释的一类**。
 *   - 易错点：成长值与积分混用（积分能扣、成长值不能）；降级无缓冲；权益与等级脱节（高等级没权益）；等级缓存各处各算；保级规则不公示。
 * ============================================================
 */

package com.heima.ch89;

public class MemberTier {
    record Tier(String name, long threshold, String keyBenefit) {
    }

    static final Tier[] TIERS = {
            new Tier("普通", 0, "注册礼"),
            new Tier("银卡", 1_000, "每月 1 次免邮"),
            new Tier("金卡", 5_000, "每月 3 次免邮 + 积分 1.2 倍"),
            new Tier("铂金", 20_000, "每月 5 次免邮 + 95 折"),
            new Tier("钻石", 50_000, "每月 8 次免邮 + 92 折 + 专属客服")};

    static Tier tierOf(long growth) {
        Tier result = TIERS[0];
        for (Tier t : TIERS) {
            if (growth >= t.threshold()) {
                result = t;
            }
        }
        return result;
    }

    public static void main(String[] args) {
        System.out.println("【1. 等级阶梯与核心权益】");
        for (Tier t : TIERS) {
            System.out.printf("  %-4s 门槛成长值 %6d  核心权益：%s%n", t.name(), t.threshold(), t.keyBenefit());
        }
        System.out.println("  权益随等级单调递增且不可回退——等级的承诺必须兑现，否则等级就是负资产。");

        System.out.println();
        System.out.println("【2. 四个用户的等级判定（滚动 12 个月成长值）】");
        long[] growth = {600, 6800, 23500, 52000};
        for (long g : growth) {
            Tier t = tierOf(g);
            Tier next = null;
            for (Tier cand : TIERS) {
                if (cand.threshold() > g) {
                    next = cand;
                    break;
                }
            }
            System.out.printf("  成长值 %6d -> %-4s%s%n", g, t.name(),
                    next == null ? "（已是最高等级）"
                            : "，距 " + next.name() + " 还差 " + (next.threshold() - g) + " 分");
        }
        System.out.println("  「还差多少」必须展示给用户：成长值进度条是会员体系最强的活跃抓手。");

        System.out.println();
        System.out.println("【3. 保级缓冲：降级不发生在到期日】");
        long expiringGrowth = 4800;
        Tier current = tierOf(5000);
        Tier after = tierOf(expiringGrowth);
        System.out.printf("  金卡用户到期时成长值 %d（差 %d 分）-> %s%n",
                expiringGrowth, 5000 - expiringGrowth, after.name());
        System.out.println("  规则：不立刻降级，进入 3 个月保级观察期，期间成长值达标则保级成功；");
        System.out.println("  观察期结束仍不足 -> 降级并全额补偿通知（优惠券 + 明确的重新升级路径）。");

        System.out.println();
        System.out.println("【4. 单一事实来源：等级只认成长值服务】");
        System.out.println("  页面展示、券系统核销、客服查询三处缓存同一份等级快照 + 版本号；");
        System.out.println("  升降级事件广播刷新缓存（与 85-02 同步同机制）——等级不一致的客诉最难解释，宁可缓存短暂旧值。");

        System.out.println();
        System.out.println("【5. 本章链路总览】");
        System.out.println("  成长值（89-02）-> 等级判定（本课）-> 权益矩阵（89-03）-> 积分三本账（89-04）");
        System.out.println("  -> RFM 分层（89-05）-> 生命周期（89-06）-> 流失预警（89-07）-> 触达频控（89-08）");
        System.out.println("  -> 效果评估（89-09）-> 价值报表（89-10）-> 大促冲刺案例（89-11）");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 新增等级「至尊（门槛 100000）」，重算 52000 分用户「还差多少」，说明阶梯加一层对上层用户动力的正反作用。
 * 2. 把保级观察期从 3 个月改成 1 个月，模拟一个「差 200 分、月消费 300 元」的用户能否保级。
 * 3. 思考题：等级快照用「版本号 + 广播刷新」，如果广播丢了（85-02 的场景），页面与券系统的等级不一致会持续多久？兜底是什么？
 * ============================================================
 */
