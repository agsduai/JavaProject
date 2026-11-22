/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：92-02
 * 课名：标签元数据与枚举字典
 * ------------------------------------------------------------
 * 知识点：
 *   - **标签字典是画像的 schema**：**标签名、类型（枚举/数值/布尔）、口径、版本、枚举值白名单**——**字典没定义，标签就是不可信的字符串**。
 *   - **枚举标签要白名单校验**：**值必须在枚举集合里**，**否则脏数据直接拦下**（与 91-01 埋点 schema 白名单同源）——**空值与未知值分列统计**。
 *   - **数值标签要范围校验**：**年龄 0~120、金额 >= 0**——**越界不是「打个日志」而是「拦截 + 告警」**。
 *   - **标签要版本化**：**口径改了版本 +1，旧值带版本可回放**——**diff 变更清单让口径变更可审计**（与 57 章 record、64 章契约同源）。
 *   - **口径三要素**：**定义（怎么算）、来源（哪张表/哪个事件）、新鲜度（T+1 还是实时）**——**缺一个就没法对平**。
 *   - 易错点：枚举标签不校验；数值标签不设范围；口径改了不改版本；字典与加工逻辑漂移。
 * ============================================================
 */

package com.heima.ch92;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class TagMeta {
    enum TagType { ENUM, NUMERIC, BOOLEAN }

    record Meta(String name, TagType type, String definition, String source, String freshness,
                int version, Set<String> enumValues, double min, double max) {
    }

    record Validated(String name, boolean pass, List<String> violations) {
    }

    public static void main(String[] args) {
        Meta gender = new Meta("gender", TagType.ENUM, "性别", "实名认证", "永久", 3,
                Set.of("男", "女", "未知"), 0, 0);
        Meta age = new Meta("age", TagType.NUMERIC, "年龄", "行为推断", "T+1", 1,
                Set.of(), 0, 120);
        Meta highActive = new Meta("is_high_active", TagType.BOOLEAN, "近30天下单>=3", "订单", "实时", 2,
                Set.of("true", "false"), 0, 0);

        System.out.println("【1. 枚举标签白名单校验】");
        System.out.println("  gender=男 -> " + status(validate(gender, "男")));
        System.out.println("  gender=男性 -> " + status(validate(gender, "男性")));
        System.out.println("  gender=null -> " + status(validate(gender, null)));

        System.out.println();
        System.out.println("【2. 数值标签范围校验】");
        System.out.println("  age=28 -> " + status(validate(age, "28")));
        System.out.println("  age=999 -> " + status(validate(age, "999")));

        System.out.println();
        System.out.println("【3. 布尔标签】");
        System.out.println("  is_high_active=true -> " + status(validate(highActive, "true")));
        System.out.println("  is_high_active=yes -> " + status(validate(highActive, "yes")));

        System.out.println();
        System.out.println("【4. 版本化：口径改了版本 +1，diff 可审计】");
        Meta genderV4 = new Meta("gender", TagType.ENUM, "性别(含保密)", "实名认证", "永久", 4,
                Set.of("男", "女", "保密", "未知"), 0, 0);
        System.out.println("  gender v3 枚举=" + gender.enumValues());
        System.out.println("  gender v4 枚举=" + genderV4.enumValues());
        System.out.println("  变更：新增枚举值 [保密]，版本 3 -> 4 —— 旧数据带 v3 可回放，新数据按 v4 校验。");
    }

    static String status(Validated v) {
        return v.pass() ? "通过" : "拦截 " + v.violations();
    }

    static Validated validate(Meta m, String value) {
        List<String> violations = new ArrayList<>();
        if (value == null || value.isEmpty()) {
            violations.add("值为空");
        } else if (m.type() == TagType.ENUM && !m.enumValues().contains(value)) {
            violations.add("枚举值不在白名单: " + value);
        } else if (m.type() == TagType.BOOLEAN && !m.enumValues().contains(value)) {
            violations.add("布尔值非法: " + value);
        } else if (m.type() == TagType.NUMERIC) {
            try {
                double d = Double.parseDouble(value);
                if (d < m.min() || d > m.max()) {
                    violations.add("数值越界 [" + m.min() + "," + m.max() + "]: " + value);
                }
            } catch (NumberFormatException e) {
                violations.add("非数值: " + value);
            }
        }
        return new Validated(m.name(), violations.isEmpty(), violations);
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给「city」标签建字典：枚举白名单（省市两级）、口径、来源、版本，并校验「朝阳区」与「北京朝阳区」两个值。
 * 2. 给「近30天消费金额」标签设数值范围（>=0），写一个越界拦截的例子。
 * 3. 思考题：枚举值需要增删改时，如何设计版本化与迁移，才能让「已打的历史标签」不被破坏？
 * ============================================================
 */
