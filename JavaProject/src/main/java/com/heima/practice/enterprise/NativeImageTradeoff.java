/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 72-01
 * 课名：原生镜像的启动与吞吐权衡
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】用启动耗时、预热请求数、稳定期单请求耗时，计算不同请求量下 JVM 与 native 的总耗时，找出临界点，并说明构建与调试代价。
 *   - 【考核点】分段成本模型、临界点计算、代价权衡
 *   - 【易错点】只比启动时间不比吞吐；忽略预热期；把 native 峰值性能当成一定更好
 *   - 【提示】总耗时 = 启动 + 预热期 + 稳定期；请求量越大，JIT 的稳态优势越明显
 * ============================================================
 */

package com.heima.practice.enterprise;

// ==================== 示例代码 ====================

public class NativeImageTradeoff {
    public static void main(String[] args) {
        double jvmStartMs = 2500;
        double nativeStartMs = 80;
        double jvmWarmupRequests = 3000;
        double jvmColdMs = 6.0;
        double jvmSteadyMs = 2.0;
        double nativeSteadyMs = 2.6;

        int[] volumes = {100, 1000, 10000, 100000};
        for (int volume : volumes) {
            double jvm = jvmStartMs;
            double warmed = Math.min(volume, jvmWarmupRequests);
            jvm += warmed * (jvmColdMs + jvmSteadyMs) / 2;
            jvm += Math.max(0, volume - jvmWarmupRequests) * jvmSteadyMs;

            double nativeTotal = nativeStartMs + volume * nativeSteadyMs;
            System.out.printf("请求量 %-6d JVM %9.0fms  native %9.0fms  %s%n",
                    volume, jvm, nativeTotal, nativeTotal < jvm ? "native 更省" : "JVM 更省");
        }
        System.out.println("结论：短生命周期、低请求量 native 占优；长时间高吞吐 JVM 靠 JIT 反超");
        System.out.println("代价：native 构建 5~10 分钟、调试困难、反射/资源需配置，峰值性能可能更低");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把预热请求数从 3000 改成 10000，重算临界点，说明预热时间对选型的影响。
 * 2. 假设 native 单请求比 JVM 慢 20%，重算四个请求量下的对比，说明“吞吐换启动”的适用边界。
 * 3. 挑战：写一份迁移评估表（启动、内存、峰值 QPS、构建耗时、反射配置量、回退难度），给出你团队服务的迁移结论。
 * ============================================================
 */
