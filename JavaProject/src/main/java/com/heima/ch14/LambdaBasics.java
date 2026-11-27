/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：14-06
 * 课名：Lambda 与函数式接口入门
 * ------------------------------------------------------------
 * 知识点：
 *   - 函数式接口：只声明**一个抽象方法**的接口（SAM）。`@FunctionalInterface` 只是让编译器帮你检查"只能有一个抽象方法"，不是使用 lambda 的前提。
 *   - Lambda 语法：`(参数) -> 表达式` 或 `(参数) -> { 语句块; return ...; }`；参数类型可省略，由**目标类型**推断。
 *   - Lambda 必须有目标类型：能赋给函数式接口变量、能作为函数式接口参数；不能直接赋给 `Object`。
 *   - 方法引用 `类::静态方法`、`对象::实例方法`、`类::实例方法`、`构造器::new` 是 lambda 的简写，前提是参数顺序与返回类型对得上。
 *   - JDK 内置四大接口：`Function<T,R>` 转换、`Consumer<T>` 消费、`Supplier<T>` 供给、`Predicate<T>` 判断；变体有 `BiFunction`、`UnaryOperator` 等。
 *   - 变量捕获：lambda 只能读 **effectively final** 的局部变量（与匿名内部类同一规则）；要"累加"就用数组或 `AtomicInteger` 这类容器。
 *   - 常见落点：`Comparator.comparing(...).reversed()`、`List.sort`、`forEach`、`Map.computeIfAbsent`、Stream 的 `filter`/`map`（第 15 章反复使用）。
 *   - 易错：语句块里忘了 `return`；试图在 lambda 里给外部局部变量赋值（编译报错）；给有多个抽象方法的接口写 lambda（编译报错）。
 * ============================================================
 */

package com.heima.ch14;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

// ==================== 示例代码 ====================

public class LambdaBasics {
    /** 只有一个抽象方法 → 可以用 lambda 实现 */
    @FunctionalInterface
    interface Formatter {
        String format(int fen);
    }

    public static void main(String[] args) {
        // 1) 最基础：函数式接口 + lambda（表达式写法）
        Formatter yuan = fen -> String.format("%d.%02d", fen / 100, fen % 100);
        System.out.println("格式化：" + yuan.format(1234));

        // 2) 语句块写法：有语句块就必须显式 return
        Formatter withSign = fen -> {
            String base = yuan.format(Math.abs(fen));
            return (fen < 0 ? "-" : "") + base;
        };
        System.out.println("带符号：" + withSign.format(-1234));

        // 3) 四大内置函数式接口 + 方法引用 / 构造器引用
        Function<String, Integer> length = String::length;
        Consumer<String> printer = s -> System.out.println("消费：" + s);
        Supplier<List<String>> supplier = ArrayList::new;
        Predicate<String> isPhone = s -> s.length() == 11 && s.startsWith("1");
        System.out.println("长度：" + length.apply("lambda"));
        printer.accept("一条消息");
        List<String> list = supplier.get();
        System.out.println("手机号判断：" + isPhone.test("13812345678")
                + " / " + isPhone.test("123"));

        // 4) Comparator.comparing + reversed + thenComparing
        List<String> names = new ArrayList<>(List.of("Tom", "Alice", "Bob", "Anna"));
        names.sort(Comparator.comparing(String::length).reversed()
                .thenComparing(Comparator.<String>naturalOrder()));
        System.out.println("按长度降序、同长度按字典序：" + names);

        // 5) 变量捕获：只能读 effectively final 的局部变量
        int base = 100;
        Function<Integer, Integer> addBase = n -> n + base;
        System.out.println("捕获局部变量：" + addBase.apply(5));

        // 6) 把 lambda 存进 Map，按名字取用
        Map<String, Formatter> formatters = Map.of("yuan", yuan, "sign", withSign);
        System.out.println("从 Map 取用：" + formatters.get("yuan").format(99));
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 定义 `@FunctionalInterface` 接口 `Calculator { int apply(int a, int b); }`，用 lambda 分别实现加、减、乘，放进 `Map<String, Calculator>`，按名字取用并打印 6 组结果。
 * 2. 给定 `List<String>`，用 `Comparator.comparing` 按长度升序、长度相同按字典序降序排序，再用方法引用打印每个元素；统计这段代码用了几个 lambda、几个方法引用。
 * 3. 挑战：把 3 个 lambda 改写成方法引用（静态方法、实例方法、构造器各一个），再写一个"参数顺序不匹配导致方法引用编译失败"的反例，并说明什么时候只能写 lambda 而不能用方法引用。
 * ============================================================
 */

/*
 * ============================================================
 * 本章综合练习（无参考答案）
 * ------------------------------------------------------------
 * 【场景】
 * 做一个小型分期计算器：本金、期数、年利率由用户输入，输出每期应还、总利息、总还款；同时用 Math 做取整与幂运算、用包装类处理空值、用 BigInteger 演示阶乘溢出。金额一律用 BigDecimal，录入要能扛住非法输入，结果用 lambda 统一格式化。
 * 【任务】
 * 1. 用 BigDecimal 实现等额本息每期还款额计算，结果保留两位小数并指定 HALF_UP 舍入，说明为什么不能用 double。
 * 2. 用 Math 实现四舍五入到分、向上取整到元、求最大最小值，对比 Math.round 与 BigDecimal.setScale 的差异。
 * 3. 用 Integer 包装类演示自动装箱拆箱，写出一个 null 拆箱导致 NullPointerException 的例子及修复方式；再用 BigInteger 计算 50! 并与 long 版本对比，说明 long 从哪个阶乘开始溢出。
 * 4. 用 try-catch 让录入健壮：本金、期数、年利率输入非数字、期数为 0、利率为负时都要给出提示并重新录入，程序不崩溃；finally 里打印"本次录入结束"。
 * 5. 自定义函数式接口 `MoneyFormatter { String format(BigDecimal amount); }`，用 lambda 实现"元.分"两位输出，再用 lambda 把每期还款额按金额降序排序后打印。
 * 【验收清单】
 * [ ] 分期结果与手工计算误差不超过 0.01 元，每期金额之和等于总还款额。
 * [ ] 本金为 0、期数为 0、利率为 0 三种边界都有明确处理。
 * [ ] null 拆箱的异常能被复现，并在修复后不再出现。
 * [ ] 所有金额变量类型统一为 BigDecimal，代码中不出现 double 参与金额运算。
 * [ ] 非法输入（字母、负数、0 期）不会让程序崩溃，能重新录入并给出明确提示。
 * [ ] lambda 排序与 MoneyFormatter 输出正确，且 MoneyFormatter 只有一个抽象方法。
 * ============================================================
 */
