/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：84-07
 * 课名：轨迹回传与节点合并
 * ------------------------------------------------------------
 * 知识点：
 *   - **轨迹节点必须是「有等级的」，不只是「有时间的」**：**回传乱序、重复、迟到是承运商接口的常态**，**按时间排序只能解决「展示」**，**按等级单调推进才能解决「状态」**。
 *   - **权威状态与展示时间线必须分离**：**权威状态只允许单调前进（等级 ≥ 当前才接受）**，**时间线按时间排序、迟到轨迹补录进去**——**两份数据职责不同，混在一起必出乱序 bug**。
 *   - **幂等去重靠「节点 + 时间戳」**：**同一事件重推多少次只算 1 次**；**同节点不同时间戳保留首见并留痕，不覆盖**。
 *   - **跳级是异常信号，不一定是异常事实**：**干线回传慢、派送回传快，就会出现「揽收直接跳签收」的假跳级**；**迟到节点把缺口补上就解除嫌疑**，**补不上才是虚假签收嫌疑**。
 *   - **迟到轨迹留痕不推进**：**干线回传晚了 6 小时，包裹已经派送**——**补进时间线**，**权威状态不动**，**SLA 也不能按迟到数据重算**。
 *   - 易错点：按到达顺序覆盖状态导致状态回退；去重只用节点不用时间戳（把真实更新误杀）；跳级一律拒绝导致真签收进不了系统；展示时间线直接读权威状态漏掉迟到节点。
 * ============================================================
 */

package com.heima.ch84;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

public class TrackMerge {
    record Node(int level, String name) {
    }

    static final Node[] NODES = {
            new Node(10, "下单"),
            new Node(20, "出库"),
            new Node(30, "揽收"),
            new Node(40, "干线到达"),
            new Node(50, "派送"),
            new Node(60, "签收")};

    record Event(int level, String time) {
    }

    // 合并器：权威状态 current 单调前进；时间线独立记录；missing 跟踪跳级缺口
    static class Merger {
        int current = 10;
        boolean hadGap = false;
        final TreeSet<Integer> missing = new TreeSet<>();
        final Set<String> seen = new LinkedHashSet<>();
        final List<String[]> timeline = new ArrayList<>();
        final List<String> trace = new ArrayList<>();

        void receive(Event e) {
            String name = nameOf(e.level());
            String key = e.level() + "|" + e.time();
            if (seen.contains(key)) {
                trace.add(String.format("收到 %s(%d)@%s -> 幂等去重（节点+时间戳已存在），状态不动",
                        name, e.level(), e.time()));
                return;
            }
            if (e.level() < current) {
                seen.add(key);
                timeline.add(new String[]{e.time(), name, "迟到补录"});
                boolean filled = missing.remove(e.level());
                trace.add(String.format("收到 %s(%d)@%s -> 迟到轨迹：权威状态不动，补进展示时间线",
                        name, e.level(), e.time()));
                if (filled && missing.isEmpty()) {
                    hadGap = false;
                    trace.add("缺口补齐：跳级嫌疑解除（干线回传慢导致，不是虚假签收）");
                }
                return;
            }
            if (e.level() == current) {
                seen.add(key);
                trace.add(String.format("收到 %s(%d)@%s -> 同级重推：保留首见时刻，本次留痕不覆盖",
                        name, e.level(), e.time()));
                return;
            }
            seen.add(key);
            if (e.level() == current + 10) {
                current = e.level();
                timeline.add(new String[]{e.time(), name, "正常推进"});
                trace.add(String.format("收到 %s(%d)@%s -> 下一节点，接受推进，当前 %s(%d)",
                        name, e.level(), e.time(), name, current));
            } else {
                for (int lv = current + 10; lv < e.level(); lv += 10) {
                    missing.add(lv);
                }
                hadGap = true;
                current = e.level();
                timeline.add(new String[]{e.time(), name, "跳级推进"});
                StringBuilder gap = new StringBuilder();
                for (int lv : missing) {
                    if (gap.length() > 0) {
                        gap.append("、");
                    }
                    gap.append(nameOf(lv));
                }
                trace.add(String.format("收到 %s(%d)@%s -> 跳过 %s，接受推进，缺口 {%s} 待补，暂列「跳级嫌疑」",
                        name, e.level(), e.time(), gap, gap));
            }
        }
    }

    static String nameOf(int level) {
        for (Node n : NODES) {
            if (n.level() == level) {
                return n.name();
            }
        }
        return "未知";
    }

    public static void main(String[] args) {
        System.out.println("【1. 履约节点等级表：状态推进只认等级，不认到达顺序】");
        for (Node n : NODES) {
            System.out.printf("  %d  %s%n", n.level(), n.name());
        }
        System.out.println("  等级间隔 10 是为「中间插节点」留余地；合并规则只看等级差，不看谁先到。");

        System.out.println();
        System.out.println("【2. 乱序合并：干线的轨迹比派送晚到 6 小时】");
        Merger m = new Merger();
        m.timeline.add(new String[]{"11-20 15:30", "下单", "正常推进"});
        List<Event> events = List.of(
                new Event(20, "11-20 16:00"),
                new Event(30, "11-20 19:32"),
                new Event(50, "11-22 08:10"),
                new Event(40, "11-21 14:00"),
                new Event(60, "11-22 18:05"),
                new Event(40, "11-21 20:15"));
        for (Event e : events) {
            m.receive(e);
        }
        for (String t : m.trace) {
            System.out.println("  " + t);
        }

        System.out.println();
        System.out.println("【3. 权威状态 vs 展示时间线】");
        System.out.printf("  权威状态：%s(%d) —— 只允许单调前进%n", nameOf(m.current), m.current);
        List<String[]> shown = new ArrayList<>(m.timeline);
        shown.sort(Comparator.comparing(a -> a[0]));
        System.out.println("  展示时间线（按时间排序，含迟到补录）：");
        for (String[] row : shown) {
            System.out.printf("    %s  %-6s  %s%n", row[0], row[1], row[2]);
        }
        System.out.println("  两份数据职责不同：客服看时间线还原过程，SLA 只看权威状态——混用必出乱序 bug。");

        System.out.println();
        System.out.println("【4. 幂等：同一事件重推 3 次只算 1 次】");
        Merger m2 = new Merger();
        m2.timeline.add(new String[]{"11-20 15:30", "下单", "正常推进"});
        m2.receive(new Event(20, "11-20 16:00"));      // 先推进到出库，避免把 30 当成跳级
        m2.trace.clear();
        Event push = new Event(30, "11-20 19:32");
        for (int i = 1; i <= 3; i++) {
            int before = m2.current;
            m2.receive(push);
            System.out.printf("  第 %d 次推送 -> 当前状态 %s(%d)%s%n",
                    i, nameOf(m2.current), m2.current, m2.current == before ? "（重复，跳过）" : "（接受）");
        }
        System.out.println("  承运商重试、网关重发、人工补录都会造成重推——去重键必须是「节点 + 时间戳」二元组。");

        System.out.println();
        System.out.println("【5. 跳级签收：缺口补不上才是虚假签收嫌疑】");
        Merger m3 = new Merger();
        m3.timeline.add(new String[]{"11-20 15:30", "下单", "正常推进"});
        m3.receive(new Event(20, "11-21 16:00"));
        m3.receive(new Event(30, "11-21 19:00"));
        m3.receive(new Event(60, "11-21 19:30"));
        for (String t : m3.trace) {
            System.out.println("  " + t);
        }
        System.out.printf("  最终：权威状态 %s(%d)，缺口 {%s} 未补 -> 虚假签收嫌疑，转人工与签收验证（84-08）%n",
                nameOf(m3.current), m3.current, "干线到达、派送");
        System.out.println("  与第 2 段的「假跳级」对比：同样跳级，迟到轨迹能补齐的是回传延迟，补不齐的才要人工裁决。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把等级改成 enum 并用 ordinal 比较，说明与 int 常量相比的重构收益与风险（enum 能插中间值吗？）。
 * 2. 承运商回传时间戳比服务端接收时间早 2 小时（时钟不同步），展示时间线该用哪个时间排序？说明理由。
 * 3. 思考题：如果「派送」节点永远丢失（揽收后直接签收且无迟到补录），SLA 扫描会把这单算在哪个节点超时？怎么修？
 * ============================================================
 */
