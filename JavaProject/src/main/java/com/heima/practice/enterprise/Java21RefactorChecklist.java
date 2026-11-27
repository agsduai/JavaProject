/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 57-01
 * 课名：Java 21 重构清单与状态机
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】用 record 表达订单状态、用 sealed 约束状态集合、用 switch 模式匹配穷举处理，新增状态时让编译器指出所有待改点，并输出一份重构清单完成度。
 *   - 【考核点】record/sealed/switch 模式、穷举性验证、重构清单量化
 *   - 【易错点】用普通 switch 忘 default 导致漏状态；record 里塞可变字段；把 sealed 当性能优化
 *   - 【提示】sealed interface + permits 后，switch 不写 default 也能穷举；新增状态会直接编译失败
 * ============================================================
 */

package com.heima.practice.enterprise;

// ==================== 示例代码 ====================

import java.util.List;

sealed interface EntOrderState permits EntCreated, EntPaid, EntShipped, EntClosed {
}

record EntCreated(String orderNo) implements EntOrderState {
}

record EntPaid(String orderNo, long paidFen) implements EntOrderState {
}

record EntShipped(String orderNo, String waybill) implements EntOrderState {
}

record EntClosed(String orderNo, String reason) implements EntOrderState {
}

public class Java21RefactorChecklist {
    static String describe(EntOrderState state) {
        return switch (state) {
            case EntCreated c -> "待支付：" + c.orderNo();
            case EntPaid p -> "已支付：" + p.paidFen() + " 分";
            case EntShipped s -> "已发货：" + s.waybill();
            case EntClosed c -> "已关闭：" + c.reason();
        };
    }

    public static void main(String[] args) {
        List<EntOrderState> flow = List.of(
                new EntCreated("A1001"),
                new EntPaid("A1001", 9900),
                new EntShipped("A1001", "SF1234567890"),
                new EntClosed("A1001", "签收完成"));
        int step = 0;
        for (EntOrderState state : flow) {
            System.out.println(++step + ". " + describe(state));
        }

        int total = 5;
        int done = 4;
        System.out.println("重构清单：" + done + "/" + total + " 完成，剩余 " + (total - done) + " 项（SequencedCollection 未用）");
        System.out.println("新增 Refunding 状态时：permits 与所有 switch 都会编译报错，漏改无处可藏");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给状态机补 Refunding、Refunded 两个状态，先故意不改 switch，记录编译错误，再补全分支使编译通过。
 * 2. 用记录模式在 switch 中直接解构 `EntPaid(String orderNo, long paidFen)`，打印订单号与金额，并说明嵌套解构的写法。
 * 3. 挑战：列一份你项目的 Java 21 重构清单（record、sealed、switch 模式、文本块、var、SequencedCollection），逐项标注收益、风险与回退方式。
 * ============================================================
 */
