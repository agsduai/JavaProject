/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：87-01
 * 课名：评价全景与生命周期
 * ------------------------------------------------------------
 * 知识点：
 *   - **评价是信任的原料，链路有五段**：**提交 -> 过滤（87-02）-> 刷单识别（87-06/07）-> 排序（87-03/04）-> 信任分（87-08）**，**本章按这条链讲**——**评价体系不是一张表，是一条流水线**。
 *   - **评价有生命周期状态机**：**已提交 -> 待审核 -> 已展示 -> 折叠/删除**，**旁支驳回与申诉**——**与 83-05/86-05 同一套白名单迁移写法**。
 *   - **评价必须绑定已成交订单**：**订单状态未到「已成交」不能评**，**一单一评**，**追评只有一次且在确认收货 90 天内**——**没有这些约束，评价量可以无限刷**。
 *   - **折叠不是删除**：**折叠的评仍留在商家可见的账里**，**删除才是物理下线**——**用户申诉成立要能从折叠恢复**，**数据不能丢**。
 *   - **商家可以申诉但不能改评**：**申诉走人工裁决**，**裁决期间该评进「申诉中」对用户隐藏**——**商家无权让差评消失，只能走程序**。
 *   - 易错点：未成交订单能评价；追评生成新评价（统计翻倍）；折叠与删除混用导致申诉无法恢复；申诉期间差评继续展示（商家炸）或直接消失（用户炸）。
 *   - 关联：承接第68章 隐私、第36章 安全、第58章 风控；为第89章 会员、第91章 增长铺路。
 * ============================================================
 */

package com.heima.ch87;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ReviewLifecycle {
    enum State {SUBMITTED, PENDING, DISPLAYED, FOLDED, DELETED, REJECTED, APPEALING}

    static final Map<State, Set<State>> ALLOWED = new EnumMap<>(Map.of(
            State.SUBMITTED, EnumSet.of(State.PENDING),
            State.PENDING, EnumSet.of(State.DISPLAYED, State.REJECTED),
            State.DISPLAYED, EnumSet.of(State.FOLDED, State.DELETED, State.APPEALING),
            State.FOLDED, EnumSet.of(State.DISPLAYED, State.DELETED),
            State.APPEALING, EnumSet.of(State.DISPLAYED, State.DELETED),
            State.REJECTED, EnumSet.noneOf(State.class),
            State.DELETED, EnumSet.noneOf(State.class)));

    record Review(String id, String orderId, State state, LocalDate confirmDate, boolean hasAppend) {
    }

    static final DateTimeFormatter D = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    static final long APPEND_WINDOW_DAYS = 90;

    public static void main(String[] args) {
        System.out.println("【1. 评价全景：信任流水线的五段】");
        System.out.println("  提交 -> 文本过滤（87-02）-> 行为/团伙识别（87-06/07）-> 排序与均值（87-03/04）");
        System.out.println("  -> 评价数据三出口（87-10）-> 商家信任分（87-08）-> 差评预警（87-09）");
        System.out.println("  每一段的输出都是下一段的输入，本课先立生命周期的规矩。");

        System.out.println();
        System.out.println("【2. 评价状态机：合法迁移矩阵】");
        for (State from : State.values()) {
            List<String> to = ALLOWED.get(from).stream().map(Enum::name).sorted().toList();
            System.out.printf("  %-10s -> %s%n", from, to.isEmpty() ? "（终态）" : String.join(", ", to));
        }

        System.out.println();
        System.out.println("【3. 非法迁移被白名单拒绝】");
        System.out.printf("  已提交 -> 直接展示：%s（必须过审核，跳过审核等于没有过滤）%n",
                ALLOWED.get(State.SUBMITTED).contains(State.DISPLAYED) ? "允许（错！）" : "拒绝");
        System.out.printf("  已折叠 -> 申诉中：%s（申诉只能由展示态发起，折叠是系统动作）%n",
                ALLOWED.get(State.FOLDED).contains(State.APPEALING) ? "允许（错！）" : "拒绝");
        System.out.printf("  已删除 -> 恢复展示：%s（删除是终态；折叠才能恢复，数据分级保留）%n",
                ALLOWED.get(State.DELETED).contains(State.DISPLAYED) ? "允许（错！）" : "拒绝");

        System.out.println();
        System.out.println("【4. 提交前置校验：已成交、一单一评、追评 90 天窗口】");
        Review ok = new Review("R1", "O-1001", State.SUBMITTED,
                LocalDate.of(2026, 11, 1), false);
        Review notDone = new Review("R2", "O-1002", State.SUBMITTED, null, false);
        System.out.printf("  R1：订单已确认收货（%s）-> 允许提交%n", D.format(ok.confirmDate()));
        System.out.printf("  R2：订单未成交 -> 拒绝提交（没有成交就没有评价权）%n");
        LocalDate deadline = ok.confirmDate().plusDays(APPEND_WINDOW_DAYS);
        System.out.printf("  R1 追评窗口：确认收货 %s + 90 天 = %s，一单最多一次追评、追评不生成新评价%n",
                D.format(ok.confirmDate()), D.format(deadline));

        System.out.println();
        System.out.println("【5. 三条评价的生命周期流转】");
        Review r1 = new Review("R1", "O-1001", State.PENDING, ok.confirmDate(), false);
        Review r2 = new Review("R3", "O-1003", State.PENDING, LocalDate.of(2026, 11, 3), false);
        Review r3 = new Review("R4", "O-1004", State.PENDING, LocalDate.of(2026, 11, 4), false);
        System.out.printf("  %s：待审核 -> 已展示（机审通过）-> 商家申诉 -> 维持展示（差评合法）%n", r1.id());
        System.out.printf("  %s：待审核 -> 驳回（87-02 过滤判死：复制粘贴水军文本）%n", r2.id());
        System.out.printf("  %s：待审核 -> 已展示 -> 折叠（87-06 刷单嫌疑）-> 用户无感知，商家端仍可见%n", r3.id());
        System.out.println("  折叠/删除分级的意义：申诉成立从折叠恢复展示；删除是物理下线、不参与任何统计。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给状态机加「用户删除自己的评价」路径（DISPLAYED -> DELETED，需二次确认），说明它与商家侧删除的区别。
 * 2. 把追评窗口从 90 天改成 30 天，重算 R1 的追评截止日，说明窗口长短对追评率的影响怎么量化。
 * 3. 思考题：申诉期间的差评「对用户隐藏」，商品页好评率会不会因此被抬高？这个口径该怎么定义才公平？
 * ============================================================
 */
