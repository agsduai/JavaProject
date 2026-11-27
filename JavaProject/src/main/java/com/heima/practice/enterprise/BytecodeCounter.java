/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 66-01
 * 课名：字节码视角的类结构统计
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】用反射统计一个类的字段数、方法数、修饰符与签名，并估算“方法首尾各插一次埋点”会新增多少调用点，理解 Agent 增强的落点。
 *   - 【考核点】反射读取成员、修饰符解析、埋点数量估算
 *   - 【易错点】只统计 public 成员；把构造器算进普通方法；忽略静态字段
 *   - 【提示】用 getDeclaredFields/Methods 拿到全部成员；Modifier.toString 输出修饰符；埋点数 = 方法数 × 2
 * ============================================================
 */

package com.heima.practice.enterprise;

// ==================== 示例代码 ====================

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

public class BytecodeCounter {
    static class EntDemo {
        private int a;
        protected String b;
        public static final long C = 1L;

        void x() {
        }

        int y(int value) {
            return value;
        }

        @Override
        public String toString() {
            return "EntDemo";
        }
    }

    public static void main(String[] args) {
        Class<?> type = EntDemo.class;
        Field[] fields = type.getDeclaredFields();
        Method[] methods = type.getDeclaredMethods();

        System.out.println("类：" + type.getName());
        System.out.println("字段数：" + fields.length + "，方法数：" + methods.length);
        for (Field field : fields) {
            System.out.printf("  字段 %-6s 类型 %-8s 修饰符 %s%n",
                    field.getName(), field.getType().getSimpleName(),
                    Modifier.toString(field.getModifiers()));
        }
        for (Method method : methods) {
            System.out.printf("  方法 %-10s 参数 %d 返回 %s%n",
                    method.getName(), method.getParameterCount(),
                    method.getReturnType().getSimpleName());
        }
        System.out.println("埋点估算：首尾各插一次，新增调用点约 " + methods.length * 2 + " 处");
        System.out.println("Agent 边界：只能改方法体入口/出口，不能凭空增加新方法语义");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 统计一个接口/枚举/record 的成员差异，说明 record 为什么没有 setter，以及字节码层面多出哪些方法。
 * 2. 给统计器加“按修饰符过滤”（只看 static/final），输出筛选后的字段与方法清单。
 * 3. 挑战：设计一份“增强安全检查清单”：哪些方法不能增强（构造器、native、类初始化），为什么；并说明增强失败时如何降级为原样加载。
 * ============================================================
 */
