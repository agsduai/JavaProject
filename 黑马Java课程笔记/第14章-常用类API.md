# 第14章 常用类API

本章围绕 Java 常用类与算法思维展开：从 Math 工具类与两道经典算法题入手，接着弄清 System/Object 的底层行为，再攻克包装类的装箱陷阱，最后掌握 BigInteger 与 BigDecimal 对大数运算和浮点精度的处理。

### 14-01 Math类和两道算法题

**知识点**

- Math 位于 java.lang 包，使用时不需要 import；构造方法私有、无法创建对象，所有方法都是静态的，直接 `Math.xxx()` 调用。
- `abs` 求绝对值；`ceil` 向上取整、`floor` 向下取整（参数和返回值都是 double）；`round` 四舍五入，返回 long。
- `max`/`min` 取两个数的最大、最小值；`pow(a, b)` 求 a 的 b 次幂；`sqrt` 开平方根，返回 double。
- `random()` 生成 `[0.0, 1.0)` 之间的随机小数，乘上范围长度再平移起点，即可得到任意区间的随机数。
- 统计一个整数的位数有两种思路：循环除以 10 并计数；或借助 `Math.log10` 取对数后再取整。
- 易错：`Math.abs(Integer.MIN_VALUE)` 的结果仍是负数（int 溢出），需要先转成 long 再取绝对值。

**示例代码**

```java
public class MathDemo {
    public static void main(String[] args) {
        System.out.println(Math.abs(-8));      // 8 绝对值
        System.out.println(Math.ceil(3.1));    // 4.0 向上取整
        System.out.println(Math.floor(3.9));   // 3.0 向下取整
        System.out.println(Math.round(3.5));   // 4 四舍五入
        System.out.println(Math.max(10, 20));  // 20 最大值
        System.out.println(Math.pow(2, 10));   // 1024.0 幂运算
        System.out.println(Math.sqrt(16));     // 4.0 开平方
        System.out.println(Math.random());     // [0.0, 1.0) 的随机小数

        // 算法题：统计一个整数的位数
        System.out.println(countDigits(0));     // 1
        System.out.println(countDigits(4567));  // 4
        System.out.println(countDigits(-908));  // 3
    }

    // 循环除以 10 并计数，直到变成 0
    public static int countDigits(int num) {
        if (num == 0) {
            return 1; // 0 只有一位，特殊处理
        }
        long n = Math.abs((long) num); // 先转 long 再取绝对值，防止溢出
        int count = 0;
        while (n > 0) {
            n = n / 10;
            count++;
        }
        return count;
    }
}
```

**课后练习**

1. 判断一个非负整数是否是完全平方数：编写方法接收一个 int 参数，若存在整数 k 使得 k*k 恰好等于该数，输出"是完全平方数"，否则输出"不是完全平方数"。示例：16 → 是；17 → 不是；0 → 是。
2. 编写方法 `randomInRange(int min, int max)`，利用 Math.random 返回 [min, max] 范围内的随机整数，并循环生成 1000 个结果验证它们全部落在范围内。
3. 不使用循环，改用 `Math.log10` 实现统计整数位数的方法，并测试 0、负数、Integer.MAX_VALUE 三种特殊情况，观察结果是否正确。

### 14-02 System类和Object类

**知识点**

- `System.currentTimeMillis()` 返回当前时刻距 1970 年 1 月 1 日 00:00:00（UTC）的毫秒值，两次调用相减即可统计一段代码的运行耗时。
- `System.exit(status)` 终止 JVM：参数 0 表示正常退出，非 0 表示异常退出。
- `System.arraycopy(src, srcPos, dest, destPos, length)` 底层数组拷贝，效率高；引用类型元素只拷贝地址（浅拷贝）。
- Object 是所有类的直接或间接父类，任何类都可以重写它的方法。
- toString 默认返回"类名@十六进制地址"；打印对象时 println 会自动调用它，重写后输出内容更可读。
- equals 默认等同 `==`，比较的是地址值；重写后改为比较属性内容。String 类已重写 equals，所以字符串能比较内容。

**示例代码**

```java
// 注意：一个 .java 文件中只能有一个 public 类
class Student {
    private String name;
    private int age;

    public Student(String name, int age) {
        this.name = name;
        this.age = age;
    }

    // 重写 toString：打印对象内容，而不是"类名@地址"
    @Override
    public String toString() {
        return "Student{name=" + name + ", age=" + age + "}";
    }

    // 重写 equals：比较属性内容，而不是地址值
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true; // 自己和自己比
        if (obj == null || getClass() != obj.getClass()) return false;
        Student s = (Student) obj;
        return age == s.age && name.equals(s.name);
    }
}

public class SystemObjectDemo {
    public static void main(String[] args) {
        // 用毫秒时间戳统计代码运行耗时
        long start = System.currentTimeMillis();
        int sum = 0;
        for (int i = 1; i <= 100000; i++) {
            sum += i;
        }
        long end = System.currentTimeMillis();
        System.out.println("求和 100000 次，耗时：" + (end - start) + " 毫秒");

        // 数组拷贝：从 src 索引 1 起拷 3 个元素到 dest 索引 0 处
        int[] src = {1, 2, 3, 4, 5};
        int[] dest = new int[5];
        System.arraycopy(src, 1, dest, 0, 3);
        System.out.println(java.util.Arrays.toString(dest)); // [2, 3, 4, 0, 0]

        // equals 重写后比较内容；println 默认调用 toString
        Student s1 = new Student("阿玮", 18);
        Student s2 = new Student("阿玮", 18);
        System.out.println(s1.equals(s2)); // true
        System.out.println(s1);            // Student{name=阿玮, age=18}
    }
}
```

**课后练习**

1. 编写程序，循环 10000 次把数字拼接到一个 String 对象上，用 System.currentTimeMillis 统计并输出这段拼接代码的耗时毫秒数。
2. 定义 Point 类（成员变量 int x、int y），重写 toString 和 equals，使得两个点的 x、y 都相同时 equals 返回 true；在 main 中创建三个点对象（内容相同、内容不同、与自身比较）逐一验证。
3. 有数组 `{1, 2, 3, 4, 5, 6, 7, 8}`，只允许使用 System.arraycopy（可借助一个临时数组），实现把数组整体向左循环移动 2 位，得到 `{3, 4, 5, 6, 7, 8, 1, 2}`。

### 14-03 包装类

**知识点**

- 8 种基本类型对应 8 种包装类：byte→Byte、short→Short、int→Integer、long→Long、float→Float、double→Double、char→Character、boolean→Boolean（int 和 char 需要特殊记忆）。
- 包装类让基本类型拥有对象的能力：泛型集合、工具方法等都要求包装类。
- 自动装箱：int → Integer，底层调用 `Integer.valueOf`；自动拆箱：Integer → int，底层调用 `intValue`，都由编译器自动完成。
- `Integer.parseInt("123")` 把字符串转成 int，是最常用的转换方法；格式非法会抛 NumberFormatException。
- 缓存池陷阱：IntegerCache 事先缓存了 -128 ~ 127 的 Integer 对象，该范围内 `==` 比较为 true，超出范围则为 false（新对象）。
- 结论：包装类比较内容一律用 equals；Integer 变量为 null 时自动拆箱会抛 NullPointerException。

**示例代码**

```java
public class WrapperDemo {
    public static void main(String[] args) {
        // 自动装箱：基本类型 -> 包装类（底层是 Integer.valueOf）
        Integer a = 100;
        // 自动拆箱：包装类 -> 基本类型（底层是 intValue）
        int b = a + 1;
        System.out.println("拆箱运算结果：" + b);

        // 字符串转整数：最常用的方式
        int num = Integer.parseInt("12345");
        System.out.println("转换后加 1：" + (num + 1));
        // Integer.parseInt("12a3"); // 运行时抛 NumberFormatException

        // 缓存池陷阱：-128 ~ 127 之间指向同一个对象
        Integer x = 127;
        Integer y = 127;
        System.out.println(x == y);      // true，命中缓存池
        Integer m = 128;
        Integer n = 128;
        System.out.println(m == n);      // false，超出范围是新对象
        System.out.println(m.equals(n)); // true，包装类比较内容必须用 equals

        // 易错：null 拆箱会抛空指针
        Integer empty = null;
        // int danger = empty; // NullPointerException
        System.out.println("安全写法：" + (empty == null ? 0 : empty));
    }
}
```

**课后练习**

1. 定义字符串 `"666"`，把它转成 int 后乘以 2 并输出结果；再尝试用 `Integer.parseInt` 转换字符串 `"66a6"`，运行后阅读控制台异常信息，记录异常类型和出错原因。
2. 编写方法 `parseIntSafely(String s)`：字符串合法时返回对应的整数，不合法时返回 -1。先用 `Integer.parseInt` 直接转 `"1024"`、`"12x"`、空字符串三种输入，记录非法输入抛出的异常类型（异常处理在第 15 章系统讲）；学过之后再改成 try-catch 版本，让方法不崩溃。
3. 先预测下面每个输出的值再运行验证：`Integer a = 100, b = 100, c = 200, d = 200;`，分别输出 `a == b`、`c == d`、`a.equals(b)`、`c.equals(d)` 的结果；若有预测错误的，把所有 `==` 比较改写成 equals 并解释为什么 `==` 不可靠。

### 14-04 BigInteger和BigDecimal

**知识点**

- BigInteger 表示任意大小的整数，long 装不下时使用；推荐用字符串构造 `new BigInteger("...")`，或用 `BigInteger.valueOf(long)`。
- BigInteger 和 BigDecimal 都是不可变对象，add/subtract/multiply/divide 等运算不会改变原对象，而是返回新对象。
- BigDecimal 解决二进制浮点数的精度丢失问题（如 double 算出 0.1 + 0.2 ≠ 0.3），适合金额等精确计算场景。
- 创建建议：`new BigDecimal("0.1")` 字符串构造或 `BigDecimal.valueOf(0.1)`；避免 `new BigDecimal(0.1)`，它会把 double 本身的误差带入。
- divide 除不尽时（如 10÷3）必须指定小数位数和舍入模式 RoundingMode（HALF_UP 为四舍五入），否则抛 ArithmeticException。
- 比较数值大小用 compareTo；equals 会连同精度一起比较，`1.0` 和 `1.00` 用 equals 结果为 false。

**示例代码**

```java
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;

public class BigDecimalDemo {
    public static void main(String[] args) {
        // BigInteger：long 存不下的大整数运算
        BigInteger big1 = new BigInteger("99999999999999999999999999");
        BigInteger big2 = BigInteger.valueOf(100);
        System.out.println("大数加法：" + big1.add(big2));
        System.out.println("大数乘法：" + big1.multiply(big2));
        System.out.println("2 的 100 次方：" + BigInteger.valueOf(2).pow(100));

        // BigDecimal：解决浮点精度问题
        System.out.println(0.1 + 0.2); // double 直接算：0.30000000000000004
        BigDecimal d1 = new BigDecimal("0.1"); // 推荐用字符串构造
        BigDecimal d2 = BigDecimal.valueOf(0.2);
        System.out.println("精确加法：" + d1.add(d2)); // 0.3

        // 四则运算：add 加 / subtract 减 / multiply 乘 / divide 除
        BigDecimal price = new BigDecimal("19.99");
        BigDecimal count = BigDecimal.valueOf(3);
        System.out.println("商品总价：" + price.multiply(count)); // 59.97

        // 除不尽时必须指定精度和舍入模式，否则抛 ArithmeticException
        BigDecimal result = new BigDecimal("10")
                .divide(new BigDecimal("3"), 2, RoundingMode.HALF_UP);
        System.out.println("10 ÷ 3 保留 2 位：" + result); // 3.33

        // 比较大小用 compareTo，equals 会连精度一起比
        System.out.println(new BigDecimal("1.0").equals(new BigDecimal("1.00")));    // false
        System.out.println(new BigDecimal("1.0").compareTo(new BigDecimal("1.00"))); // 0
    }
}
```

**课后练习**

1. 分别用 double 和 BigDecimal 计算 0.1 + 0.2 + 0.3，把两个结果都打印出来，对比它们是否一致。
2. 超市结算：单价 3.5 元的商品买了 7 件，用 BigDecimal 计算总价；再把 100 元平均分给 3 人，计算每人应付金额并保留 2 位小数（四舍五入）。
3. 用 BigInteger 计算 100 的阶乘（100!）并输出结果，然后统计这个结果一共有多少位数字。

### 14-05 异常处理入门

**知识点**

- - Throwable 分两支：Error（JVM 级故障，如 StackOverflowError，不应捕获）与 Exception（程序可处理）。
- - Exception 分**受检**（Checked，如 IOException、SQLException：编译器要求处理）与**非受检**（RuntimeException 及其子类，如 NullPointerException、NumberFormatException、ArrayIndexOutOfBoundsException）。
- - 捕获用 `try-catch`：catch 可以写多个，必须"子类在前、父类在后"；`finally` 无论是否异常都会执行（`System.exit` 除外）。
- - 抛出用 `throw new XxxException(...)`；本方法不处理时用 `throws` 在方法签名上声明，责任交给调用方。
- - 自定义异常继承 `Exception`（受检，调用方必须处理）或 `RuntimeException`（非受检）；构造里一般保留 message 与 cause。
- - `try-with-resources`（JDK 7+）自动关闭实现了 `AutoCloseable` 的资源，关闭顺序与打开相反，比手写 finally 更安全，第 16 章 IO 会大量使用。
- - 易错：catch 里把异常吞掉不打印（问题被隐藏）；finally 里写 return 会吞掉 try 中的异常；catch 顺序写反（父类在前）直接编译报错。
- - 异常信息要"带上下文"：至少写清操作、参数、实际值，否则线上只能看到一句"系统错误"。

**示例代码**

```java
class ExceptionBasicsWallet {
    private int balanceFen;

    ExceptionBasicsWallet(int balanceFen) {
        this.balanceFen = balanceFen;
    }

    void pay(int amountFen) {
        if (amountFen > balanceFen) {
            throw new InsufficientBalanceException(
                    "余额不足：需要 " + amountFen + " 分，实际 " + balanceFen + " 分");
        }
        balanceFen -= amountFen;
    }

    int balanceFen() {
        return balanceFen;
    }
}

/** 非受检异常：调用方可以处理，也可以不处理 */
class InsufficientBalanceException extends RuntimeException {
    InsufficientBalanceException(String message) {
        super(message);
    }
}

/** 受检异常：调用方必须处理（try-catch 或继续 throws） */
class RefundRejectedException extends Exception {
    RefundRejectedException(String message) {
        super(message);
    }
}

public class ExceptionHandlingBasics {
    public static void main(String[] args) {
        // 1) 非受检异常：NumberFormatException
        try {
            int n = Integer.parseInt("12x");
            System.out.println("解析成功：" + n);
        } catch (NumberFormatException e) {
            System.out.println("捕获 NumberFormatException：" + e.getMessage());
        }

        // 2) 多个 catch：子类在前、父类在后；finally 一定执行
        try {
            int[] arr = {10, 20};
            System.out.println("越界访问：" + arr[2]);
        } catch (ArrayIndexOutOfBoundsException e) {
            System.out.println("先命中具体异常：" + e.getClass().getSimpleName());
        } catch (RuntimeException e) {
            System.out.println("再兜住其余运行时异常：" + e.getClass().getSimpleName());
        } finally {
            System.out.println("finally 一定执行：这一轮检查结束");
        }

        // 3) 自定义非受检异常：带业务语义的错误信息
        ExceptionBasicsWallet wallet = new ExceptionBasicsWallet(500);
        try {
            wallet.pay(800);
        } catch (InsufficientBalanceException e) {
            System.out.println("钱包拒绝支付：" + e.getMessage());
        }

        // 4) 自定义受检异常：方法签名必须声明，调用方必须处理
        try {
            refund(200);
        } catch (RefundRejectedException e) {
            System.out.println("退款被拒：" + e.getMessage());
        }

        // 5) try-with-resources：自动关闭，顺序与打开相反
        try (ExceptionBasicsTicket first = new ExceptionBasicsTicket("A-1024");
             ExceptionBasicsTicket second = new ExceptionBasicsTicket("A-1025")) {
            System.out.println("使用资源：" + first.name() + "、" + second.name());
        }

        System.out.println("余额：" + wallet.balanceFen() + " 分");
    }

    static void refund(int amountFen) throws RefundRejectedException {
        if (amountFen > 100) {
            throw new RefundRejectedException(
                    "单笔退款不得超过 100 分，实际 " + amountFen + " 分");
        }
        System.out.println("退款成功：" + amountFen + " 分");
    }

    /** 模拟一个需要关闭的资源 */
    static class ExceptionBasicsTicket implements AutoCloseable {
        private final String name;

        ExceptionBasicsTicket(String name) {
            this.name = name;
        }

        String name() {
            return name;
        }

        @Override
        public void close() {
            System.out.println("关闭资源：" + name);
        }
    }
}
```

**课后练习**

------------------------------------------------------------
1. 用 `Integer.parseInt` 分别解析 `"12x"`、`""`、`null` 三种输入，把每种抛出的异常类名与 message 记录成表格，说明 `null` 为什么抛的不是 NumberFormatException。
2. 写方法 `divide(int a, int b)`：b 为 0 时抛出**非受检**自定义异常 `DivideByZeroException`；再写一个**受检**版本（方法签名带 `throws`），在 main 里分别 try-catch，说明为什么受检版本的调用方"不处理就编译不过"。
3. 挑战：写一个 finally 里 return 的最小例子，验证它会吞掉 try 中的异常；再改写成正确写法（finally 只做清理、不 return），并说明 try-with-resources 相比 finally 关闭资源的两个优势。
/

### 14-06 Lambda 与函数式接口入门

**知识点**

- - 函数式接口：只声明**一个抽象方法**的接口（SAM）。`@FunctionalInterface` 只是让编译器帮你检查"只能有一个抽象方法"，不是使用 lambda 的前提。
- - Lambda 语法：`(参数) -> 表达式` 或 `(参数) -> { 语句块; return ...; }`；参数类型可省略，由**目标类型**推断。
- - Lambda 必须有目标类型：能赋给函数式接口变量、能作为函数式接口参数；不能直接赋给 `Object`。
- - 方法引用 `类::静态方法`、`对象::实例方法`、`类::实例方法`、`构造器::new` 是 lambda 的简写，前提是参数顺序与返回类型对得上。
- - JDK 内置四大接口：`Function<T,R>` 转换、`Consumer<T>` 消费、`Supplier<T>` 供给、`Predicate<T>` 判断；变体有 `BiFunction`、`UnaryOperator` 等。
- - 变量捕获：lambda 只能读 **effectively final** 的局部变量（与匿名内部类同一规则）；要"累加"就用数组或 `AtomicInteger` 这类容器。
- - 常见落点：`Comparator.comparing(...).reversed()`、`List.sort`、`forEach`、`Map.computeIfAbsent`、Stream 的 `filter`/`map`（第 15 章反复使用）。
- - 易错：语句块里忘了 `return`；试图在 lambda 里给外部局部变量赋值（编译报错）；给有多个抽象方法的接口写 lambda（编译报错）。

**示例代码**

```java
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
```

**课后练习**

------------------------------------------------------------
1. 定义 `@FunctionalInterface` 接口 `Calculator { int apply(int a, int b); }`，用 lambda 分别实现加、减、乘，放进 `Map<String, Calculator>`，按名字取用并打印 6 组结果。
2. 给定 `List<String>`，用 `Comparator.comparing` 按长度升序、长度相同按字典序降序排序，再用方法引用打印每个元素；统计这段代码用了几个 lambda、几个方法引用。
3. 挑战：把 3 个 lambda 改写成方法引用（静态方法、实例方法、构造器各一个），再写一个"参数顺序不匹配导致方法引用编译失败"的反例，并说明什么时候只能写 lambda 而不能用方法引用。
/
/*
本章综合练习（无参考答案）
------------------------------------------------------------
【场景】
做一个小型分期计算器：本金、期数、年利率由用户输入，输出每期应还、总利息、总还款；同时用 Math 做取整与幂运算、用包装类处理空值、用 BigInteger 演示阶乘溢出。金额一律用 BigDecimal，录入要能扛住非法输入，结果用 lambda 统一格式化。
【任务】
1. 用 BigDecimal 实现等额本息每期还款额计算，结果保留两位小数并指定 HALF_UP 舍入，说明为什么不能用 double。
2. 用 Math 实现四舍五入到分、向上取整到元、求最大最小值，对比 Math.round 与 BigDecimal.setScale 的差异。
3. 用 Integer 包装类演示自动装箱拆箱，写出一个 null 拆箱导致 NullPointerException 的例子及修复方式；再用 BigInteger 计算 50! 并与 long 版本对比，说明 long 从哪个阶乘开始溢出。
4. 用 try-catch 让录入健壮：本金、期数、年利率输入非数字、期数为 0、利率为负时都要给出提示并重新录入，程序不崩溃；finally 里打印"本次录入结束"。
5. 自定义函数式接口 `MoneyFormatter { String format(BigDecimal amount); }`，用 lambda 实现"元.分"两位输出，再用 lambda 把每期还款额按金额降序排序后打印。
【验收清单】
[ ] 分期结果与手工计算误差不超过 0.01 元，每期金额之和等于总还款额。
[ ] 本金为 0、期数为 0、利率为 0 三种边界都有明确处理。
[ ] null 拆箱的异常能被复现，并在修复后不再出现。
[ ] 所有金额变量类型统一为 BigDecimal，代码中不出现 double 参与金额运算。
[ ] 非法输入（字母、负数、0 期）不会让程序崩溃，能重新录入并给出明确提示。
[ ] lambda 排序与 MoneyFormatter 输出正确，且 MoneyFormatter 只有一个抽象方法。
/

## 本章综合练习

### 综合题：金融分期计算器（健壮性与 lambda 收口）

**场景**

做一个小型分期计算器：本金、期数、年利率由用户输入，输出每期应还、总利息、总还款；同时用 Math 做取整与幂运算、用包装类处理空值、用 BigInteger 演示阶乘溢出。金额一律用 BigDecimal，录入要能扛住非法输入，结果用 lambda 统一格式化。

**任务**
1. 用 BigDecimal 实现等额本息每期还款额计算，结果保留两位小数并指定 HALF_UP 舍入，说明为什么不能用 double。
2. 用 Math 实现四舍五入到分、向上取整到元、求最大最小值，对比 Math.round 与 BigDecimal.setScale 的差异。
3. 用 Integer 包装类演示自动装箱拆箱，写出一个 null 拆箱导致 NullPointerException 的例子及修复方式；再用 BigInteger 计算 50! 并与 long 版本对比，说明 long 从哪个阶乘开始溢出。
4. 用 try-catch 让录入健壮：本金、期数、年利率输入非数字、期数为 0、利率为负时都要给出提示并重新录入，程序不崩溃；finally 里打印"本次录入结束"。
5. 自定义函数式接口 `MoneyFormatter { String format(BigDecimal amount); }`，用 lambda 实现"元.分"两位输出，再用 lambda 把每期还款额按金额降序排序后打印。

**验收清单**
- [ ] 分期结果与手工计算误差不超过 0.01 元，每期金额之和等于总还款额。
- [ ] 本金为 0、期数为 0、利率为 0 三种边界都有明确处理。
- [ ] null 拆箱的异常能被复现，并在修复后不再出现。
- [ ] 所有金额变量类型统一为 BigDecimal，代码中不出现 double 参与金额运算。
- [ ] 非法输入（字母、负数、0 期）不会让程序崩溃，能重新录入并给出明确提示。
- [ ] lambda 排序与 MoneyFormatter 输出正确，且 MoneyFormatter 只有一个抽象方法。
