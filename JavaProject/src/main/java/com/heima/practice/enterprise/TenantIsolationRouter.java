/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 55-01
 * 课名：多租户隔离方案路由
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】为三档租户（小、中、大）分别选择共享表、独立库、独立部署三种隔离方案，按租户画像路由到对应资源，并演示共享表漏带 tenant_id 会造成跨租户越权。
 *   - 【考核点】枚举 + record 建模、switch 穷举、路由函数设计、越权风险说明
 *   - 【易错点】所有租户用一套方案；路由只拼字符串不校验；共享表查询漏 tenant_id
 *   - 【提示】用 switch 表达式分别拼出三种资源标识；共享表必须把 tenant_id 作为查询条件的一部分
 * ============================================================
 */

package com.heima.practice.enterprise;

// ==================== 示例代码 ====================

import java.util.List;

public class TenantIsolationRouter {
    enum Plan {
        SHARED, DEDICATED_DB, DEDICATED_DEPLOY
    }

    record Tenant(String id, int users, Plan plan) {
    }

    static String route(Tenant t) {
        return switch (t.plan()) {
            case SHARED -> "public_db/shared_tables(tenant_id=" + t.id() + ")";
            case DEDICATED_DB -> "tenant_db_" + t.id();
            case DEDICATED_DEPLOY -> "https://" + t.id() + ".saas.local";
        };
    }

    public static void main(String[] args) {
        List<Tenant> tenants = List.of(
                new Tenant("t-small", 30, Plan.SHARED),
                new Tenant("t-mid", 800, Plan.DEDICATED_DB),
                new Tenant("t-bank", 20000, Plan.DEDICATED_DEPLOY));
        for (Tenant t : tenants) {
            System.out.printf("%-8s users=%-6d %-18s -> %s%n", t.id(), t.users(), t.plan(), route(t));
        }

        boolean sqlHasTenant = false;
        String sql = "select * from orders where order_no = ?";
        System.out.println("共享表 SQL：" + sql + "，是否带 tenant_id：" + sqlHasTenant);
        System.out.println("后果：A 租户用 B 租户的订单号能查到 B 的数据，属于跨租户越权");
        System.out.println("修复：tenant_id 只从登录上下文取，查询条件必须是 tenant_id = ? and order_no = ?");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 补自动升级判定：users 超过 500 从 SHARED 迁到 DEDICATED_DB、超过 10000 迁到 DEDICATED_DEPLOY，输出每个租户的迁移步骤与回退条件。
 * 2. 给路由加“必须注入 tenant_id”的校验，写出漏注入时的越权测试用例（同订单号跨租户查询应返回 404）。
 * 3. 挑战：对比三种方案的连接数占用（1000 租户、每租户 5 连接），给出独立库方案的连接池治理要点（懒加载、上限、LRU 淘汰）。
 * ============================================================
 */
