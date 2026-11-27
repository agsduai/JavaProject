/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 62-01
 * 课名：分区日志、段与 offset 定位
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】实现分区 append-only 日志：按固定大小切段、维护段起始 offset，给定 offset 定位到“段 + 段内位置”，验证查任意 offset 只需读一个段。
 *   - 【考核点】分段模型、offset 映射、边界处理、查找效率说明
 *   - 【易错点】offset 与数组下标混用；段边界（baseOffset）算错；越界 offset 未处理
 *   - 【提示】段内位置 = offset - baseOffset；先找最后一个 baseOffset <= offset 的段，再判断是否落在该段范围内
 * ============================================================
 */

package com.heima.practice.enterprise;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.List;

public class KafkaPartitionLog {
    static final int SEGMENT_SIZE = 5;

    record EntSegment(int baseOffset, List<String> records) {
    }

    public static void main(String[] args) {
        List<EntSegment> segments = new ArrayList<>();
        for (int base = 0; base < 20; base += SEGMENT_SIZE) {
            List<String> records = new ArrayList<>();
            for (int i = 0; i < SEGMENT_SIZE; i++) {
                records.add("msg-" + (base + i));
            }
            segments.add(new EntSegment(base, records));
        }
        System.out.println("段数量：" + segments.size() + "，每段 " + SEGMENT_SIZE + " 条，共 20 条");

        int[] probes = {0, 3, 13, 19, 20};
        for (int offset : probes) {
            EntSegment target = null;
            for (EntSegment candidate : segments) {
                if (offset >= candidate.baseOffset()) {
                    target = candidate;
                }
            }
            if (target == null || offset >= target.baseOffset() + target.records().size()) {
                System.out.println("offset " + offset + " -> 不存在（超出末尾）");
                continue;
            }
            int index = offset - target.baseOffset();
            System.out.printf("offset %-3d -> 段 base=%d，段内位置 %d，内容 %s%n",
                    offset, target.baseOffset(), index, target.records().get(index));
        }
        System.out.println("结论：先定位段、再段内顺序扫，最坏只读 " + SEGMENT_SIZE + " 条，不需要全量扫描");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把 SEGMENT_SIZE 改成 10 重跑探测，说明索引粒度（段大小）对查找次数与内存占用的影响。
 * 2. 实现按大小的保留策略：删除 baseOffset 最小的段，输出删除后仍可读的最小 offset，并说明会丢哪些数据。
 * 3. 挑战：写一个从指定 offset 起连续读 N 条的迭代器（处理跨段），再说明消费者为什么只能读到 HW 之前的消息。
 * ============================================================
 */
