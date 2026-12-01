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
