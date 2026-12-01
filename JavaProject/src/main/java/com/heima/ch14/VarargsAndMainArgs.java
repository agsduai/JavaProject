/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：14-11
 * 课名：可变参数与main方法的args
 * ------------------------------------------------------------
 * 知识点：
 *   - 可变参数（varargs）：`修饰符 返回值类型 方法名(参数类型... 参数名)`，本质就是**数组**；调用方可以传 0~n 个实参，方法体内按数组遍历。
 *   - 两条硬规则：**可变参数必须是参数列表的最后一个**；一个方法**只能有一个**可变参数。
 *   - 与重载的匹配顺序：先精确匹配**固定参数**版本，匹配不上才走可变参数版本——`sum(int, int)` 与 `sum(int...)` 同时存在时，传两个 int 走前者。
 *   - 数组可以直接传给可变参数形参；传 `null` 有歧义（既可当空数组也可当缺失元素），要么强转类型，要么干脆避免。
 *   - "至少要有一个"的写法：固定参数在前 + 可变参数在后，如 `max(int first, int... rest)`——把空参检查从运行时提前到编译期。
 *   - main 的 `String[] args` 接收**命令行参数**：`java Demo 张三 18` → `args[0]="张三"`、`args[1]="18"`；IDE 里在 Run Configuration 的 Program arguments 填写，效果相同。
 *   - args 可能为空（不传参数时长度是 0），**取 `args[0]` 前必须先判长度**，否则 `ArrayIndexOutOfBoundsException`。
 *   - 泛型可变参数会有"堆污染"警告（`@SafeVarargs`），学完第 15 章泛型再回头看。
 *   - 易错：可变参数后面再写别的参数（编译报错）；同时存在固定版本与可变版本造成调用歧义；对 args 不判空直接下标访问。
 * ============================================================
 */

package com.heima.ch14;

import java.util.Arrays;

// ==================== 示例代码 ====================

public class VarargsAndMainArgs {
    public static void main(String[] args) {
        // 1) 可变参数：0~n 个实参都能接收
        System.out.println("sum()        = " + sum());
        System.out.println("sum(1,2,3,4) = " + sum(1, 2, 3, 4));
        int[] batch = {10, 20, 30};
        System.out.println("sum(数组)    = " + sum(batch));   // 数组直接传给可变参数

        // 2) 固定参数在前 + 可变参数在后
        report("语文成绩", 88, 92, 75);

        // 3) 重载匹配：sum(1,2) 命中固定版本 sum(int,int)，返回 (1+2)*100
        System.out.println("sum(1,2) 走固定版本 = " + sum(1, 2));

        // 4) main 的 args：可能为空，先判长度再取值
        System.out.println("命令行参数个数：" + args.length);
        if (args.length == 0) {
            System.out.println("（没有命令行参数。运行时试试：java com.heima.ch14.VarargsAndMainArgs 张三 18）");
        } else {
            System.out.println("参数内容：" + Arrays.toString(args));
            if (args.length >= 2) {
                System.out.println("姓名=" + args[0] + "，明年 " + (Integer.parseInt(args[1]) + 1) + " 岁");
            }
        }
    }

    /** 固定版本：故意返回不同结果，证明 sum(1,2) 优先匹配它而不是 sum(int...) */
    static int sum(int a, int b) {
        return (a + b) * 100;
    }

    /** 可变参数求和：方法体内就是数组 */
    static int sum(int... nums) {
        int total = 0;
        for (int n : nums) {
            total += n;
        }
        return total;
    }

    /** 固定参数在前，可变参数必须是最后一个 */
    static void report(String title, int... values) {
        System.out.println(title + " 共 " + values.length + " 门：" + Arrays.toString(values));
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 写方法 `max(int first, int... rest)`：至少要有一个参数，返回其中的最大值；解释为什么用"固定参数 + 可变参数"比纯 `max(int... nums)` 更好（空参检查从运行时提前到编译期）。
 * 2. 写方法 `join(String sep, Object... items)`：用给定分隔符拼接元素，null 元素输出字面量 "null"；分别用 `join("-", "a", null, "c")` 和 `join(",", new String[]{})` 验证边界。
 * 3. 挑战：写一个"命令行计算器"：`java Calc add 1 2 3` 输出 6，`java Calc max 4 9 2` 输出 9；args 不足、第一个词不是 add/max 时打印用法说明，且空 args 运行不能崩溃（提示：main(String[] args) 里先判长度，逻辑放在一个接收 String[] 的方法里便于测试）。
 * ============================================================
 */

/*
 * ============================================================
 * 本章综合练习（无参考答案）
 * ------------------------------------------------------------
 * 【场景】
 * 做一个小型分期计算器 v2：本金、期数、年利率由用户输入，输出每期应还、总利息、总还款；用 BigDecimal 算钱、用 LocalDate 生成还款日历、用正则初筛录入、用工具类与可变参数收口统计。
 * 【任务】
 * 1. 用 BigDecimal 实现等额本息每期还款额计算，结果保留两位小数并指定 HALF_UP 舍入，说明为什么不能用 double。
 * 2. 用 Math 实现四舍五入到分、向上取整到元，对比 Math.round 与 BigDecimal.setScale 的差异；用 Integer 包装类写出 null 拆箱导致 NullPointerException 的例子及修复；用 BigInteger 计算 50! 并说明 long 从哪个阶乘开始溢出。
 * 3. 用 try-catch + 正则让录入健壮：金额用 `\d+(\.\d{1,2})?` 初筛格式，期数、利率非法（非数字、0 期、负利率）都要提示并重新录入，程序不崩溃；finally 里打印"本次录入结束"。
 * 4. 用 LocalDate 生成还款日历：放款日为当月 X 日，逐期 plusMonths(1)，验证月末自动修正（1 月 31 日放款、2 月顺延到月末），用 DateTimeFormatter 按 "yyyy年MM月dd日" 输出每期还款日。
 * 5. 自定义函数式接口 `MoneyFormatter { String format(BigDecimal amount); }`，用 lambda 实现"元.分"两位输出，再用 lambda 把每期还款额按金额降序排序后打印。
 * 6. 用可变参数实现 `totalOf(BigDecimal first, BigDecimal... rest)` 汇总所有期数金额，与逐期累加的结果对比，说明两者必须完全一致。
 * 【验收清单】
 * [ ] 分期结果与手工计算误差不超过 0.01 元，每期金额之和等于总还款额。
 * [ ] 本金为 0、期数为 0、利率为 0、金额格式非法（如 12.345、abc）四种边界都有明确处理。
 * [ ] null 拆箱的异常能被复现，修复后不再出现；long 版 50! 的溢出位置与 BigInteger 版对比清楚。
 * [ ] 还款日历期数与输入期数一致，1 月 31 日放款在 2 月自动顺延到月末，输出格式统一。
 * [ ] 正则初筛能拦住非法格式，不合法输入不会让程序崩溃，能重新录入并给出明确提示。
 * [ ] 可变参数汇总与 BigDecimal 逐期累加结果完全一致；MoneyFormatter 只有一个抽象方法。
 * ============================================================
 */
