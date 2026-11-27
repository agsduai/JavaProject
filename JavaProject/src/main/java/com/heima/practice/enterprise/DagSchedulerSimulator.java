/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 61-01
 * 课名：DAG 调度与关键路径
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】给定任务依赖图与每个任务的耗时，做拓扑排序、计算最早开始/结束时间，输出关键路径长度，并指出哪条链路决定整体完成时间。
 *   - 【考核点】入度统计、拓扑排序、最长路径（关键路径）、并行分支合并
 *   - 【易错点】把任务耗时当边权导致算法错；多依赖节点取 min 而不是 max；忘了没有后继的节点也要计入 makespan
 *   - 【提示】节点最早开始 = max(所有前驱的最早结束)；makespan = max(所有节点的最早结束)
 * ============================================================
 */

package com.heima.practice.enterprise;

// ==================== 示例代码 ====================

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DagSchedulerSimulator {
    record EntTask(String name, int costSec, List<String> deps) {
    }

    public static void main(String[] args) {
        List<EntTask> tasks = List.of(
                new EntTask("extract", 30, List.of()),
                new EntTask("clean", 20, List.of("extract")),
                new EntTask("dim-join", 15, List.of("clean")),
                new EntTask("agg", 25, List.of("dim-join")),
                new EntTask("export", 10, List.of("agg")),
                new EntTask("audit", 45, List.of("clean")));

        Map<String, Integer> indegree = new LinkedHashMap<>();
        Map<String, List<String>> next = new LinkedHashMap<>();
        Map<String, Integer> cost = new LinkedHashMap<>();
        for (EntTask t : tasks) {
            indegree.putIfAbsent(t.name(), 0);
            cost.put(t.name(), t.costSec());
            for (String dep : t.deps()) {
                next.computeIfAbsent(dep, k -> new ArrayList<>()).add(t.name());
                indegree.merge(t.name(), 1, Integer::sum);
            }
        }

        Map<String, Integer> start = new LinkedHashMap<>();
        Deque<String> queue = new ArrayDeque<>();
        for (Map.Entry<String, Integer> e : indegree.entrySet()) {
            if (e.getValue() == 0) {
                queue.add(e.getKey());
                start.put(e.getKey(), 0);
            }
        }

        List<String> order = new ArrayList<>();
        while (!queue.isEmpty()) {
            String current = queue.poll();
            order.add(current);
            int finish = start.get(current) + cost.get(current);
            for (String nx : next.getOrDefault(current, List.of())) {
                start.merge(nx, finish, Math::max);
                int left = indegree.merge(nx, -1, Integer::sum);
                if (left == 0) {
                    queue.add(nx);
                }
            }
        }

        int makespan = 0;
        for (String name : order) {
            System.out.printf("%-10s 最早开始 %3ds，最早结束 %3ds%n",
                    name, start.get(name), start.get(name) + cost.get(name));
            makespan = Math.max(makespan, start.get(name) + cost.get(name));
        }
        System.out.println("拓扑序：" + order);
        System.out.println("关键路径长度（整体最短完成时间）：" + makespan + "s");
        System.out.println("审计链 30+20+45=95s 与主链 100s 并行，主链决定整体时间");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给 DAG 加一个耗时 40s 的节点依赖 clean，重算 makespan，说明瓶颈是否转移到新节点。
 * 2. 实现并行度上限为 2 的调度模拟，输出每轮可运行任务集合与总完成时间。
 * 3. 挑战：把主链上的 agg（25s）拆成 4 个可并行的 10s 子任务，重算 makespan，说明拆分的收益边界（受前驱与并行度限制）。
 * ============================================================
 */
