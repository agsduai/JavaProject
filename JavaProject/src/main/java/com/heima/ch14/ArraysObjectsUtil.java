/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：14-10
 * 课名：Arrays与Objects工具类
 * ------------------------------------------------------------
 * 知识点：
 *   - `Arrays`（java.util）常用方法：`toString` 打印数组、`sort` 排序、`binarySearch` 二分查找、`copyOf` / `copyOfRange` 复制、`fill` 填充、`asList` 转固定长度列表。
 *   - `sort` 对基本类型用双轴快速排序；对对象数组要求元素实现 `Comparable`，否则抛 `ClassCastException`（自定义比较器版本第 15 章细讲）。
 *   - `binarySearch` **必须先有序**：对无序数组结果无意义（返回负数，不报错）；找不到返回 `-(插入点) - 1`，可据此知道该插在哪。
 *   - 扩容套路：`Arrays.copyOf(arr, arr.length * 2)`——复制到指定长度的新数组，原数组不变；ArrayList 的自动扩容就是这个思想。
 *   - `Arrays.asList(...)` 返回**定长列表**：`add`/`remove` 抛 `UnsupportedOperationException`；且对 `int[]` 这类基本类型数组会把整个数组当成**一个元素**，要用 `Integer[]`。
 *   - `Objects`（java.util）空安全工具：`equals(a, b)` 内部先判 null 再比较，等价于 `a == b || (a != null && a.equals(b))`；`hash(...)` 一行算多字段哈希；`isNull` / `nonNull` 判空。
 *   - `requireNonNull(obj, "提示")`：参数为 null 时抛带提示的 NPE——"快速失败"，把错误暴露在入口而不是深处的莫名其妙处。
 *   - 写 `equals` / `hashCode` 时配套用 `Objects.equals` / `Objects.hash`，可以少写一堆 null 判断（第 15 章 HashSet 去重会直接用到）。
 *   - 易错：`binarySearch` 前忘 `sort`；`asList` 之后试图增删元素；`Arrays.equals(a, b)` 比`==`才是逐元素比较。
 * ============================================================
 */

package com.heima.ch14;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

// ==================== 示例代码 ====================

public class ArraysObjectsUtil {
    public static void main(String[] args) {
        // 1) toString / sort / binarySearch
        int[] scores = {88, 73, 95, 61, 88};
        System.out.println("原始：" + Arrays.toString(scores));
        Arrays.sort(scores);
        System.out.println("排序后：" + Arrays.toString(scores));
        int idx = Arrays.binarySearch(scores, 88);   // 已有序，可二分
        System.out.println("88 的下标：" + idx);
        System.out.println("查 70（不存在）：" + Arrays.binarySearch(scores, 70)
                + "（负数 = -(插入点)-1）");

        // 2) copyOf 扩容：原数组不变
        int[] grown = Arrays.copyOf(scores, scores.length * 2);
        System.out.println("扩容后长度=" + grown.length + "，内容=" + Arrays.toString(grown));

        // 3) fill
        int[] canvas = new int[5];
        Arrays.fill(canvas, 7);
        System.out.println("fill 后：" + Arrays.toString(canvas));

        // 4) Objects 空安全工具
        System.out.println("Objects.equals(null, \"x\") = " + Objects.equals(null, "x"));
        System.out.println("Objects.equals(\"a\", \"a\") = " + Objects.equals("a", "a"));
        System.out.println("Objects.isNull(null) = " + Objects.isNull(null)
                + "，nonNull(\"a\") = " + Objects.nonNull("a"));
        System.out.println("Objects.toString(null, \"空\") = " + Objects.toString(null, "空"));

        // 5) requireNonNull：入口快速失败
        try {
            printName(null);
        } catch (NullPointerException e) {
            System.out.println("参数校验拦截：" + e.getMessage());
        }
        printName("张三");

        // 6) asList 的两个坑：定长 + 基本类型数组
        List<String> fixed = Arrays.asList("A", "B", "C");
        try {
            fixed.add("D");
        } catch (UnsupportedOperationException e) {
            System.out.println("asList 是定长列表：add 抛 " + e.getClass().getSimpleName());
        }
        int[] primitive = {1, 2, 3};
        System.out.println("asList(int[]) 会把整个数组当 1 个元素：size = "
                + Arrays.asList(primitive).size() + "（应为 3 就要用 Integer[]）");
    }

    static void printName(String name) {
        String safe = Objects.requireNonNull(name, "姓名不能为 null");
        System.out.println("姓名：" + safe);
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 用 `Arrays.copyOf` 实现方法 `int[] grow(int[] arr, int minCapacity)`：当长度不足 minCapacity 时扩容到 `max(原长*2, minCapacity)` 并保留原数据，测试扩容前后的内容与长度。
 * 2. 写方法 `safeCompare(String a, String b)`：全程不出现 NPE——相等判断用 `Objects.equals`，打印用 `Objects.toString(a, "空")`，必传参数用 `requireNonNull` 校验；分别用 null 实参验证每个环节的行为。
 * 3. 挑战：对一个 10 万元素的随机 int 数组，先 `sort` 再用 `binarySearch` 查 1000 个目标值并计时；改成线性遍历查找同样 1000 个并计时，输出两种方式的耗时差，总结"排序一次、二分多次"什么时候才划算。
 * ============================================================
 */
