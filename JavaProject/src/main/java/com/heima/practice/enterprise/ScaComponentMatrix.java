/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 53-01
 * 课名：阿里生态组件选位矩阵
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】为一张能力清单（注册发现、配置中心、限流熔断、RPC、分布式事务、网关、链路追踪）分别标出 Spring Cloud 与 Spring Cloud Alibaba 的对应组件，输出覆盖缺口，并给出你项目的选位结论。
 *   - 【考核点】能力矩阵建模、Map 分组统计、集合遍历与缺口检测
 *   - 【易错点】把“组件同名”当成“能力等价”；缺口只报数量不指出具体能力；选位不考虑迁移成本
 *   - 【提示】先按能力分组，再判断每组是否包含 SCA 组件；缺口用列表输出而不是只给数字
 * ============================================================
 */

package com.heima.practice.enterprise;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

record EntScaComponent(String name, String capability, String family) {
}

public class ScaComponentMatrix {
    public static void main(String[] args) {
        List<EntScaComponent> all = List.of(
                new EntScaComponent("Nacos", "注册发现", "SCA"),
                new EntScaComponent("Eureka", "注册发现", "SC"),
                new EntScaComponent("Nacos Config", "配置中心", "SCA"),
                new EntScaComponent("Spring Cloud Config", "配置中心", "SC"),
                new EntScaComponent("Sentinel", "限流熔断", "SCA"),
                new EntScaComponent("Resilience4j", "限流熔断", "SC"),
                new EntScaComponent("Dubbo", "RPC", "SCA"),
                new EntScaComponent("OpenFeign", "RPC", "SC"),
                new EntScaComponent("Seata", "分布式事务", "SCA"),
                new EntScaComponent("Spring Cloud Gateway", "网关", "SC"),
                new EntScaComponent("SkyWalking", "链路追踪", "SCA"));

        Map<String, List<String>> byCapability = new LinkedHashMap<>();
        for (EntScaComponent c : all) {
            byCapability.computeIfAbsent(c.capability(), k -> new ArrayList<>())
                    .add(c.family() + ":" + c.name());
        }

        List<String> missing = new ArrayList<>();
        for (Map.Entry<String, List<String>> e : byCapability.entrySet()) {
            boolean hasSca = false;
            for (String item : e.getValue()) {
                if (item.startsWith("SCA:")) {
                    hasSca = true;
                }
            }
            if (!hasSca) {
                missing.add(e.getKey());
            }
            System.out.printf("%-12s %-4s %s%n", e.getKey(), hasSca ? "OK" : "缺", e.getValue());
        }
        System.out.println("SCA 未覆盖能力：" + missing);
        System.out.println("选位结论：注册/配置/限流/事务走 SCA，网关与链路可保留 SC 组合，迁移成本最低");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给能力矩阵加“替换成本”三列（学习成本、运维成本、迁移风险各 1~5 分），输出总成本最低的一套组合，并说明为什么不能只看功能覆盖。
 * 2. 增加“混用两套注册中心”的检查：输入组件清单，若同时出现 Nacos 与 Eureka 就告警，并说明服务发现出现两个事实源时的排障困难。
 * 3. 挑战：把矩阵改造成可读配置（从字符串解析），支持新增能力而不改代码，并写一条“新增能力未覆盖”时的失败用例。
 * ============================================================
 */
