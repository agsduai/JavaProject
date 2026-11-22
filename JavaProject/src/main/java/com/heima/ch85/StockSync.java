/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：85-02
 * 课名：库存同步与账实一致
 * ------------------------------------------------------------
 * 知识点：
 *   - **账实一致靠「增量推送 + 全量校准」双保险**：**WMS 每次变动推一条带版本号的快照**，**库存中心按版本号单调合并**——**这与第 84 章轨迹合并是同一思想，只是比的是版本不是节点等级**。
 *   - **旧版本与重复必须丢弃并留痕**：**网络重发、乱序到达是常态**，**旧版本覆盖新版本会让库存瞬间「复活」**——**丢弃也要计数，丢弃率是链路健康度**。
 *   - **版本空洞是丢失信号**：**连续缺口 ≥ 2 或超时未同步就触发全量校准**，**单缺口只留痕**——**校准是兜底不是常态，校准频率异常说明推送链路坏了**。
 *   - **全量校准以 WMS 快照为准**：**版本相同但数量不同 = 推送链路丢了内容**，**按快照修正并把差异记入校准账**——**差异账要能追溯到丢失的那几笔**。
 *   - **校准后可售联动重算**：**实物账修正，可售跟着重算**，**不联动可售的校准等于没校准**——**两本账是联动的，不是各改各的**。
 *   - 易错点：按到达顺序覆盖（旧版本复活库存）；校准直接覆盖不留差异账；空洞不触发校准硬扛；校准频率没有告警；校准用了单 SKU 全量却漏了联动可售。
 * ============================================================
 */

package com.heima.ch85;

import java.util.ArrayList;
import java.util.List;

public class StockSync {
    // WMS 推送消息：SKU + 版本号 + 该版本的全量实物快照
    record Push(int version, long physical) {
    }

    // 库存中心一侧：按版本单调合并 + 缺口检测 + 全量校准
    static class Center {
        int version = 2;
        long physical = 100;
        int gap = 0;                       // 当前连续缺口数
        final List<String> diffLedger = new ArrayList<>();   // 校准差异账
        long adjusted = 0;                 // 累计校准修正量
        int accepted = 0;
        int rejectedOld = 0;
        int rejectedDup = 0;
        int calibrated = 0;

        String receive(Push p) {
            if (p.version() == version) {
                rejectedDup++;
                return "重复推送：版本 " + p.version() + " 已在库，丢弃并计数";
            }
            if (p.version() < version) {
                rejectedOld++;
                return "旧版本：收到 v" + p.version() + " 但已在 v" + version
                        + "，丢弃（旧版本覆盖会让库存复活）";
            }
            gap = p.version() - version - 1;
            version = p.version();
            physical = p.physical();
            accepted++;
            if (gap >= 2) {
                return "接受 v" + p.version() + "@" + p.physical()
                        + "，发现连续缺口 " + gap + " 个版本 -> 触发全量校准";
            }
            if (gap == 1) {
                return "接受 v" + p.version() + "@" + p.physical() + "，缺口 1 个版本 -> 留痕观察";
            }
            return "接受 v" + p.version() + "@" + p.physical() + "，无缝衔接";
        }

        // 全量校准：拉 WMS 当前快照，版本相同但数量不同 -> 以快照为准
        String calibrate(Push snapshot) {
            calibrated++;
            long diff = snapshot.physical() - physical;
            String line = "校准 v" + snapshot.version() + "：中心 " + physical
                    + " vs WMS 快照 " + snapshot.physical() + "，差异 " + (diff >= 0 ? "+" + diff : diff)
                    + " 件（推送链路丢了内容，以快照为准）";
            diffLedger.add(line);
            adjusted += diff;
            version = snapshot.version();
            physical = snapshot.physical();
            gap = 0;
            return line;
        }
    }

    public static void main(String[] args) {
        System.out.println("【1. 同步模型：增量推送为主，全量校准兜底】");
        System.out.println("  WMS 每次变动 -> 推送 {版本号, 全量实物快照}");
        System.out.println("  库存中心：版本单调合并（只接受更新版本）+ 缺口检测 + 定期/触发式全量校准");
        System.out.println("  期初：中心 v2@100（上次盘点后双方一致）");

        Center center = new Center();
        List<Push> pushes = List.of(
                new Push(3, 98),
                new Push(5, 95),
                new Push(4, 96),
                new Push(5, 95),
                new Push(7, 93),
                new Push(10, 90));
        System.out.println();
        System.out.println("【2. 逐条消息合并（乱序、重复、丢失都可能出现）】");
        for (Push p : pushes) {
            System.out.println("  " + center.receive(p));
        }
        System.out.printf("  汇总：接受 %d 条，旧版本丢弃 %d 条，重复丢弃 %d 条%n",
                center.accepted, center.rejectedOld, center.rejectedDup);
        System.out.println("  v4/v6 单缺口只留痕；v8/v9 连续缺口 2 个 -> 按规则必须全量校准。");

        System.out.println();
        System.out.println("【3. 全量校准：版本相同、数量不同 = 推送丢了内容】");
        String line = center.calibrate(new Push(10, 88));
        System.out.println("  " + line);
        for (String d : center.diffLedger) {
            System.out.println("  差异账：- " + d);
        }
        System.out.println("  v8/v9 里那笔 -2 的扣减没推过来：不校准，中心永远多记 2 件实物。");

        System.out.println();
        System.out.println("【4. 校准之后的增量恢复正常】");
        String note = center.receive(new Push(11, 87));
        System.out.println("  " + note);
        System.out.printf("  最终：中心 v%d@%d == WMS v%d@%d -> %s%n",
                center.version, center.physical, 11, 87,
                center.version == 11 && center.physical == 87 ? "账实一致" : "不一致");
        System.out.printf("  本轮统计：接受 %d、旧版本丢 %d、重复丢 %d、校准 %d 次、累计修正 %s 件%n",
                center.accepted, center.rejectedOld, center.rejectedDup, center.calibrated,
                center.adjusted >= 0 ? "+" + center.adjusted : String.valueOf(center.adjusted));

        System.out.println();
        System.out.println("【5. 校准必须联动可售】");
        long reserved = 12;
        long outboundHold = 5;
        long wrongAvailable = 90 - reserved - outboundHold;
        long rightAvailable = center.physical - reserved - outboundHold;
        System.out.printf("  实物账修正 90 -> %d 后：可售 = %d - %d - %d = %d 件%n",
                center.physical, center.physical, reserved, outboundHold, rightAvailable);
        System.out.printf("  若校准不联动可售，前台还会按 %d 件卖 -> 超卖 %d 件%n",
                wrongAvailable, wrongAvailable - rightAvailable);
        System.out.println("  校准只改实物账不改可售，等于只做了一半——两本账必须同一次事务里联动。");

        System.out.println();
        System.out.println("【6. 触发规则表：什么时候必须校准】");
        String[][] rules = {
                {"连续缺口 >= 2 个版本", "必须校准", "本例 v8/v9 触发"},
                {"距上次校准 > 24 小时", "必须校准", "定时兜底，防止静默丢失"},
                {"缺口 == 1 个版本", "留痕观察", "单笔丢失概率低，重推或下次校准覆盖"},
                {"校准频率突增", "告警", "推送链路故障的信号，先修链路再谈数据"}};
        for (String[] r : rules) {
            System.out.printf("  %-20s %-8s %s%n", r[0], r[1], r[2]);
        }
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把推送流改成「v3@98、v6@95、v6@95、v9@92」四条消息，手推合并结果，说明两个缺口为何都不会触发校准。
 * 2. 给 Center 增加「校准频率统计」（最近 1 小时校准次数 > 3 就告警），设计触发场景并验证。
 * 3. 思考题：全量校准和增量推送如果并发执行（校准拉快照时又来了新推送），会不会把新数据覆盖回去？怎么避免？
 * ============================================================
 */
