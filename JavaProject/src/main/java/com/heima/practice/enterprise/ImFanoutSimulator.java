/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 65-01
 * 课名：群聊扇出：写扩散与读扩散
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】对比写扩散与读扩散在群聊场景的写入/读取次数：给定群成员数、消息数、活跃读者数，算出两种方案的代价并给出选型结论；再算 5000 人大群的比值。
 *   - 【考核点】扇出量计算、方案权衡、边界场景（超大群）
 *   - 【易错点】只算写入不算读取；忽略活跃度；对超大群仍用写扩散
 *   - 【提示】写扩散写入 = 成员数 × 消息数；读扩散读取 = 消息数 × 活跃读者数；比值决定选型
 * ============================================================
 */

package com.heima.practice.enterprise;

// ==================== 示例代码 ====================

public class ImFanoutSimulator {
    public static void main(String[] args) {
        int groupMembers = 500;
        int messages = 1000;
        int activeReaders = 50;

        long writeFanout = (long) groupMembers * messages;
        long readFanout = (long) messages * activeReaders;
        System.out.printf("群成员 %d，消息 %d，活跃读者 %d%n", groupMembers, messages, activeReaders);
        System.out.printf("写扩散：每条消息写 %d 份，共 %d 次写入%n", groupMembers, writeFanout);
        System.out.printf("读扩散：每个读者拉 %d 条，共 %d 次读取%n", messages, readFanout);
        System.out.println("选型：" + (writeFanout > readFanout ? "读多写少，写扩散更划算" : "写多读少，读扩散更划算"));

        int bigMembers = 5000;
        long bigWrite = (long) bigMembers * messages;
        System.out.printf("5000 人大群：写扩散 %d 次 vs 读扩散 %d 次，比值 %.1f%n",
                bigWrite, readFanout, (double) bigWrite / readFanout);
        System.out.println("超大群结论：写扩散会让一条消息写上万次，通常改成读扩散 + 活跃度过滤");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 引入“在线成员比例”（30%）重算写扩散量，说明在线过滤能省多少写入，以及离线用户如何补齐。
 * 2. 给读扩散加“分页拉取”（每页 20 条、100 个读者），统计总读取次数并说明翻页对存储的压力。
 * 3. 挑战：设计一套混合方案：小群写扩散、大群读扩散，写出判定阈值与迁移时的消息补齐步骤。
 * ============================================================
 */
