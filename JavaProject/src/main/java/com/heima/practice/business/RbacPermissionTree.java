/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 74-01
 * 课名：RBAC 权限树与越权校验
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】用用户-角色-权限三层模型构建权限树，输出每个用户的最终权限集合，并校验“无权限用户不能退款”；再说明角色继承与权限缓存的注意点。
 *   - 【考核点】三层模型建模、权限合并、树形输出、校验逻辑
 *   - 【易错点】直接给用户挂权限不走角色；多个角色权限取交集；权限缓存不随角色变更失效
 *   - 【提示】用户权限 = 所有角色权限的并集；树按 parent 分组输出；校验用 contains 判断
 * ============================================================
 */

package com.heima.practice.business;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class RbacPermissionTree {
    record EntPermission(String code, String name, String parent) {
    }

    public static void main(String[] args) {
        List<EntPermission> permissions = List.of(
                new EntPermission("order:read", "查看订单", "order"),
                new EntPermission("order:write", "编辑订单", "order"),
                new EntPermission("order:refund", "退款", "order"),
                new EntPermission("user:read", "查看用户", "user"),
                new EntPermission("system:config", "系统配置", "system"));

        Map<String, List<String>> tree = new LinkedHashMap<>();
        for (EntPermission p : permissions) {
            tree.computeIfAbsent(p.parent(), k -> new ArrayList<>())
                    .add(p.code() + "(" + p.name() + ")");
        }
        System.out.println("权限树：");
        for (Map.Entry<String, List<String>> e : tree.entrySet()) {
            System.out.println("  " + e.getKey() + " -> " + e.getValue());
        }

        Map<String, List<String>> userRoles = Map.of(
                "u1", List.of("admin"),
                "u2", List.of("operator"),
                "u3", List.of("viewer"));
        Map<String, List<String>> rolePermissions = Map.of(
                "admin", List.of("order:read", "order:write", "order:refund", "user:read", "system:config"),
                "operator", List.of("order:read", "order:write", "order:refund"),
                "viewer", List.of("order:read"));

        for (Map.Entry<String, List<String>> e : userRoles.entrySet()) {
            List<String> codes = new ArrayList<>();
            for (String role : e.getValue()) {
                codes.addAll(rolePermissions.getOrDefault(role, List.of()));
            }
            System.out.println(e.getKey() + " 角色 " + e.getValue() + " -> 权限 " + codes);
        }

        System.out.println("u2 能退款？" + rolePermissions.get("operator").contains("order:refund"));
        System.out.println("u3 能退款？" + rolePermissions.get("viewer").contains("order:refund"));
        System.out.println("易错：权限缓存必须随角色变更失效，否则回收权限后用户仍是旧权限");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 加“数据权限”：u2 只能看自己负责的商家订单，写出“功能权限 + 数据范围”两层校验的思路。
 * 2. 实现角色继承（operator 继承 viewer），权限取并集，验证继承后不出现权限放大。
 * 3. 挑战：设计权限变更审计：记录谁在什么时间给谁加了哪个权限，说明为什么审计要 append-only。
 * ============================================================
 */
