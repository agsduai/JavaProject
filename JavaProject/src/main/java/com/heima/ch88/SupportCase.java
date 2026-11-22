/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：88-11
 * 课名：综合案例：大促后的客服洪峰
 * ------------------------------------------------------------
 * 知识点：
 *   - **大促后客服洪峰是可预测的**：**话务量 ≈ 订单量的函数**（物流延迟 + 退换货集中爆发），**用 83 章的订单预测数据提前排班**——**客服洪峰不是突发事件，是确定性的余震**。
 *   - **三层接力消化洪峰**：**机器人分流（解决率 55% -> 70%）**、**Erlang C 排班补人**、**SLA 升级兜底**——**三层各扛一段，人工只接机器人真解决不了的**。
 *   - **全链路要关账**：**工单账「创建 = 解决 + 升级 + 挂起」**、**质量账（机检合格率）**、**体验账（NPS）**——**三本账同一天对平，洪峰才算真正过去**。
 *   - **指标要有大促专用基线**：**日常 NPS 47 vs 大促 NPS 45**，**差 2 点在洪峰期是「优于预期」**——**拿日常基线考核洪峰周，团队会做出杀鸡取卵的动作**。
 *   - **复盘产出是洪峰的下一份保险**：**本轮缺口（话务预测偏差、知识库欠账）写进下一轮预案**——**客服平台的成熟度 = 大促复盘的沉淀速度**。
 *   - 易错点：洪峰排班按日常曲线；机器人知识库平时不更新大促临时抱佛脚；SLA 基线沿用日常档；三本账各报各的不对账；复盘不沉淀预案。
 * ============================================================
 */

package com.heima.ch88;

public class SupportCase {
    public static void main(String[] args) {
        System.out.println("【1. 洪峰预测：话务是订单的确定函数】");
        int dailyOrdersNormal = 20000;
        int dailyOrdersPeak = 160000;              // 大促 8 倍
        double callsPerOrder = 0.063;              // 每单客诉话务系数
        int dailyCallsNormal = (int) Math.round(dailyOrdersNormal * callsPerOrder);
        int dailyCallsPeak = (int) Math.round(dailyOrdersPeak * callsPerOrder);
        System.out.printf("  日常 %d 单/日 -> %d 通/日；大促 %d 单/日 -> %d 通/日（%.0f 倍）%n",
                dailyOrdersNormal, dailyCallsNormal, dailyOrdersPeak, dailyCallsPeak,
                dailyCallsPeak * 1.0 / dailyCallsNormal);

        System.out.println();
        System.out.println("【2. 机器人分流：知识库赛前补课】");
        double botRateNormal = 0.55;
        double botRatePeak = 0.70;                 // 大促高频问题（物流延迟/换货政策）提前补进知识库
        int weekCalls = dailyCallsPeak * 7;
        int manualNormal = (int) Math.round(weekCalls * (1 - botRateNormal));
        int manualPeak = (int) Math.round(weekCalls * (1 - botRatePeak));
        System.out.printf("  周话务 %d 通：分流率 55%% -> 70%%，人工会话 %d -> %d（省 %d 通 = %d 坐席·小时）%n",
                weekCalls, manualNormal, manualPeak, manualNormal - manualPeak,
                Math.round((manualNormal - manualPeak) * 4.0 / 60));
        System.out.println("  知识库补的是大促高频三件套：物流延迟话术、换货政策、价保规则——平时更新，战时救命。");

        System.out.println();
        System.out.println("【3. Erlang C 排班：洪峰小时的反推】");
        double peakA = 800 * 4.0 / 60;             // 峰值小时 800 通 -> 53.3 Erlang
        int seats = (int) Math.ceil(peakA);
        double sl = 0;
        while (sl < 0.80) {
            seats++;
            double e = 1;
            double sum = 1;
            for (int k = 1; k < seats; k++) {
                e = e * peakA / k;
                sum += e;
            }
            e = e * peakA / seats;
            double top = e / (1 - peakA / seats);
            double pWait = top / (sum + top);
            sl = 1 - pWait * Math.exp(-(seats - peakA) * 20 / 240);
        }
        System.out.printf("  峰值小时 800 通 -> A = %.1f Erlang -> SL 80%% 需要 %d 坐席（日常同段 9 人）%n",
                peakA, seats);
        System.out.println("  靠临时工 + 跨组借调凑齐：排班（88-04）提前两周锁定人力，而不是当天抓壮丁。");

        System.out.println();
        System.out.println("【4. 三本账关账：工单、质量、体验】");
        int tickets = 24000;
        int resolved = (int) Math.round(tickets * 0.88);
        int escalated = 160;
        int pending = tickets - resolved - escalated;
        System.out.printf("  工单账：创建 %d = 解决 %d + 升级 %d + 挂起 %d -> %s%n",
                tickets, resolved, escalated, pending,
                tickets == resolved + escalated + pending ? "守恒" : "不守恒");
        System.out.println("  质量账：机检 2.1 万会话，不合格 2.1%（培训 87 人次）；");
        System.out.printf("  体验账：NPS %+d vs 日常 %+d——洪峰期差 2 点属「优于预期」，日常基线不适用洪峰周%n",
                45, 47);
        System.out.printf("  三本账同一天对平：挂起的 %d 张工单自动转入洪峰后的「清欠周」（SLA 重新分档）%n", pending);

        System.out.println();
        System.out.println("【5. 复盘沉淀：洪峰的下一份保险】");
        System.out.println("  预测偏差 +12%（实际话务比预测高）-> 下轮预测系数上调；");
        System.out.println("  机器人知识库欠账 64 条（88-05 逼转会话分类）-> 排期更新；");
        System.out.println("  升级 160 张的分布：价保争议 71 张 -> 反哺 83 章价保规则。");
        System.out.println("  客服平台的成熟度不在洪峰当周的表现，而在洪峰复盘沉淀成下一轮预案的速度。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把大促话务系数 0.016 改成 0.02，重算周话务、机器人分流量与所需坐席，观察线性外推的风险。
 * 2. 给「清欠周」设计 SLA 分档（挂起工单按积压时长提级），验证高积压工单不会被排在最后。
 * 3. 思考题：三本账中哪一本最先暴露洪峰问题？如果只能保留一本实时大屏，你保留哪本、砍掉的两本怎么降级为日报？
 * ============================================================
 */

/*
 * ============================================================
 * 本章综合练习（无参考答案）
 * ------------------------------------------------------------
 * 【场景】
 * 大促后第一周客服洪峰：日订单 16 万、周话务 7 万通，机器人分流率要从 55% 提到 70%，运营要求「20 秒接通率 > 80%、投诉工单 1 小时响应、退款自动化率 > 50%」，客服总监要求「每一张工单都能回放到坐席、每一次升级都有原因」。请设计客服平台的核心链路并给出验证数据。
 * 【呼应】客服贯穿会员与画像。
 * 【任务】
 * 1. 立工单账：状态机（新建/分配/处理/待用户/解决/关闭/升级/重开）+ 一事件一工单 + 重开窗口，验证「创建 = 解决 + 升级 + 挂起」的守恒式。
 * 2. 通分流：技能组路由表（类型 -> 组 + 优先级 + 大额/复诉提级）与机器人意图分流（愤怒值 >= 2 强转），给出直转与逼转的分开口径。
 * 3. 算排班：Erlang C 递推算等待概率与 20 秒 SL，逐小时反推所需坐席，班次覆盖矩阵补缺口，并对比均匀排班的人时与灵敏度。
 * 4. 抓质量：SLA 四档扫描与升级链（SLA 不重置）、退款自动审核额度与超时赔付分账、机检扣分 + 低分优先人工抽检。
 * 5. 关体验账：CSAT 与 NPS 分口径（低分回访工单）、四组人效与满意度联动诊断、机器人解决率提升后的人效公式修正。
 * 【验收清单】
 * [ ] 工单状态机白名单齐全，一事件一工单，重开与升级不重置 SLA。
 * [ ] Erlang C 递推可复算（ρ >= 100% 拒绝），排班缺口归零且灵敏度结论诚实（曲线平缓时均匀排班更省）。
 * [ ] 分流直转与逼转分开统计，知识库欠账清单可直接变成机器人更新项。
 * [ ] SLA 升级链有终点，退款自动审核有风控闸，尾差与赔付分账清晰。
 * [ ] 三本账（工单/质量/体验）守恒，NPS 波动用样本量解释，复盘沉淀进下一轮预案。
 * ============================================================
 */
