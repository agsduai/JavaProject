/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 75-01
 * 课名：GraphQL 选择集与 N+1 治理
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】从一段查询里取出顶层选择集字段，按需映射到数据库列；统计一次列表查询的 N+1 请求次数，并演示批量加载（DataLoader 思路）后的次数下降。
 *   - 【考核点】字符串解析、选择集提取、N+1 计算、批处理对比
 *   - 【易错点】把全部列都查出来；N+1 不统计明细查询；把嵌套字段当顶层字段
 *   - 【提示】用花括号截取首层选择集；N+1 = 1 + N；批量加载 = 2 次（列表 + 批量明细）
 * ============================================================
 */

package com.heima.practice.business;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.List;

public class GraphqlFieldPlanner {
    static List<String> topLevelFields(String query) {
        int start = query.indexOf('{');
        int end = query.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return List.of();
        }
        String body = query.substring(start + 1, end);
        List<String> fields = new ArrayList<>();
        for (String token : body.split("[\\s,]+")) {
            String value = token.trim();
            if (!value.isEmpty() && !value.equals("{") && !value.startsWith("(")) {
                fields.add(value);
            }
        }
        return fields;
    }

    public static void main(String[] args) {
        String query = "{ order(id: \"A1001\") { orderNo amountFen items { sku qty } } }";
        List<String> fields = topLevelFields(query);
        System.out.println("查询：" + query);
        System.out.println("顶层选择集：" + fields);

        int orders = 10;
        System.out.println("N+1 请求次数：" + (orders + 1) + "（列表 1 次 + 每个订单明细 1 次）");
        System.out.println("DataLoader 批量后：2 次（列表 1 次 + 批量明细 1 次）");

        List<String> neededColumns = new ArrayList<>();
        for (String field : fields) {
            if (field.endsWith("No") || field.endsWith("Fen") || field.equals("qty")) {
                neededColumns.add(field);
            }
        }
        System.out.println("按需查列：" + neededColumns);
        System.out.println("结论：选择集决定查哪些列、Batch 决定查几次，两者共同决定 N+1 治理效果");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给解析器加“嵌套字段识别”（items 下还有 sku/qty），说明为什么选择集要按树而不是按行切分。
 * 2. 实现“深度限制”：查询嵌套超过 5 层直接拒绝，并给出一个恶意深查询的例子。
 * 3. 挑战：对比 GraphQL 与 REST 在“字段裁剪”和“N+1”上的差异，给出 BFF 场景下的选型建议。
 * ============================================================
 */
