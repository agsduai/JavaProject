/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 71-01
 * 课名：元数据驱动的表单与校验
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】用元数据（字段名、类型、是否必填、最大长度）驱动表单渲染与校验，输入合法与非法两组数据，输出全部错误信息而不是遇到第一条就返回。
 *   - 【考核点】元数据建模、动态渲染字段、批量校验、错误收集
 *   - 【易错点】校验遇错即返回；必填与格式校验混在一起；类型转换不捕获异常
 *   - 【提示】遍历字段元数据逐项校验，把错误 add 进列表；数字类型用 parseInt 并捕获 NumberFormatException
 * ============================================================
 */

package com.heima.practice.enterprise;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MetadataFormEngine {
    record EntFieldMeta(String name, String type, boolean required, int maxLength) {
    }

    record EntFormMeta(String name, List<EntFieldMeta> fields) {
    }

    static List<String> validate(EntFormMeta form, Map<String, String> input) {
        List<String> errors = new ArrayList<>();
        for (EntFieldMeta field : form.fields()) {
            String value = input.get(field.name());
            if (field.required() && (value == null || value.isBlank())) {
                errors.add(field.name() + " 必填");
                continue;
            }
            if (value == null) {
                continue;
            }
            if ("string".equals(field.type()) && value.length() > field.maxLength()) {
                errors.add(field.name() + " 超过 " + field.maxLength() + " 字");
            }
            if ("int".equals(field.type())) {
                try {
                    Integer.parseInt(value);
                } catch (NumberFormatException e) {
                    errors.add(field.name() + " 必须是整数");
                }
            }
        }
        return errors;
    }

    public static void main(String[] args) {
        EntFormMeta form = new EntFormMeta("退款申请", List.of(
                new EntFieldMeta("orderNo", "string", true, 20),
                new EntFieldMeta("amountFen", "int", true, 0),
                new EntFieldMeta("reason", "string", false, 100)));

        Map<String, String> good = new LinkedHashMap<>();
        good.put("orderNo", "A1001");
        good.put("amountFen", "9900");
        good.put("reason", "质量问题");

        Map<String, String> bad = new LinkedHashMap<>();
        bad.put("orderNo", "");
        bad.put("amountFen", "99.9");
        bad.put("reason", "很长的理由".repeat(60));

        System.out.println("表单字段：" + form.fields().stream()
                .map(f -> f.name() + (f.required() ? "*" : "")).toList());
        System.out.println("合法输入错误：" + validate(form, good));
        System.out.println("非法输入错误：" + validate(form, bad));
        System.out.println("结论：一次收集全部错误，前端才能逐字段标红；元数据变更不需要改校验代码");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给元数据加“正则/枚举”校验（如 status 只能取 PAID/SHIPPED），并写一条非法值用例。
 * 2. 实现“动态表单渲染”：按字段类型输出 input/select/number 的伪 HTML，说明渲染与校验如何共用同一份元数据。
 * 3. 挑战：讨论低代码平台的边界：哪些需求适合元数据驱动、哪些必须写代码；举一个“元数据勉强支持但维护成本失控”的例子。
 * ============================================================
 */
