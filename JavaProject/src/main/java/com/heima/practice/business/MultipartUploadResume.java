/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 73-01
 * 课名：分片上传与断点续传
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】给定文件大小与分片大小，计算总分片与最后一片字节数；模拟已上传分片集合，算出需续传的分片；再按内容 hash 演示秒传命中。
 *   - 【考核点】分片数计算、最后一片边界、集合差集、秒传逻辑
 *   - 【易错点】最后一片按整片大小算；续传时重传已上传分片；秒传不校验文件 hash
 *   - 【提示】总分片 = ceil(文件大小 / 分片大小)；最后一片 = 总大小 - (总分片-1) × 片大小；续传 = 未上传分片集合
 * ============================================================
 */

package com.heima.practice.business;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class MultipartUploadResume {
    static final int CHUNK_SIZE = 1024 * 1024;

    public static void main(String[] args) {
        long fileSize = 7L * 1024 * 1024 + 512 * 1024;
        int totalChunks = (int) Math.ceil((double) fileSize / CHUNK_SIZE);
        System.out.println("文件大小 " + fileSize + " B，分片 " + CHUNK_SIZE + " B，总分片 " + totalChunks);

        Set<Integer> uploaded = new LinkedHashSet<>(Set.of(0, 1, 2, 4));
        List<Integer> missing = new ArrayList<>();
        for (int i = 0; i < totalChunks; i++) {
            if (!uploaded.contains(i)) {
                missing.add(i);
            }
        }
        System.out.println("已上传分片：" + uploaded);
        System.out.println("需续传分片：" + missing + "，数量 " + missing.size());

        String contentHash = "sha256-demo";
        Set<String> existingHash = Set.of("sha256-demo");
        System.out.println("秒传命中？" + existingHash.contains(contentHash) + "（命中直接返回已有文件 ID）");

        long lastChunkSize = fileSize - (long) (totalChunks - 1) * CHUNK_SIZE;
        System.out.println("最后一片大小：" + lastChunkSize + " B（不能按整片计算）");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把分片大小改成 512KB，重算总分片与最后一片大小，说明分片变大/变小的取舍（并发度 vs 重传成本）。
 * 2. 实现“分片校验”：每个分片上传后返回 md5，合并前逐个比对，任一片不符则重传该片。
 * 3. 挑战：设计“合并失败”的兜底：合并时检测缺失分片并返回缺失列表，客户端补齐后再合并，说明为什么不能直接覆盖。
 * ============================================================
 */
