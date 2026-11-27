/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 79-01
 * 课名：流水线阶段与关键路径
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】给定流水线各阶段耗时与可并行关系，计算串行总时长与并行后的关键路径，找出瓶颈阶段并给出优化优先级。
 *   - 【考核点】阶段分组、并行取最大值、关键路径、瓶颈识别
 *   - 【易错点】并行段把耗时相加；忽略阶段间依赖；只优化非瓶颈阶段
 *   - 【提示】同一并行组取最大值；关键路径 = 各组耗时之和；优化瓶颈才有整体收益
 * ============================================================
 */

package com.heima.practice.business;

// ==================== 示例代码 ====================

public class PipelineCriticalPath {
    record EntStage(String name, int minutes, boolean parallelWithPrevious) {
    }

    public static void main(String[] args) {
        EntStage[] stages = {
                new EntStage("compile", 5, false),
                new EntStage("unit-test", 8, true),
                new EntStage("static-check", 6, true),
                new EntStage("package", 3, false),
                new EntStage("deploy-test", 4, false),
                new EntStage("regression", 12, false),
                new EntStage("canary", 10, false)};
        int serial = 0;
        int committed = 0;
        int groupMax = 0;
        for (EntStage stage : stages) {
            serial += stage.minutes();
            if (!stage.parallelWithPrevious()) {
                committed += groupMax;
                groupMax = stage.minutes();
            } else {
                groupMax = Math.max(groupMax, stage.minutes());
            }
        }
        committed += groupMax;

        System.out.println("串行总时长：" + serial + " 分钟");
        System.out.println("并行后关键路径：" + committed + " 分钟（并行组取最长）");
        System.out.println("节省：" + (serial - committed) + " 分钟");
        System.out.println("瓶颈：regression 12 分钟，压缩它比优化 compile 更有效");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把 regression 拆成两个 6 分钟并行用例集，重算关键路径，说明拆分需要满足什么条件才真正有效。
 * 2. 给流水线加“缓存命中”场景：compile 从 5 分钟降到 1 分钟，重算关键路径与瓶颈是否转移。
 * 3. 挑战：设计一条“失败即停 + 快速反馈”的流水线：把单测提前、重活后置，说明为什么反馈速度比总时长更重要。
 * ============================================================
 */
