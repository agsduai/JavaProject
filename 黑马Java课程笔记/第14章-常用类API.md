# 第14章 常用类API

本章围绕 Java 常用类与算法思维展开：从 Math 工具类与两道经典算法题入手，接着弄清 System/Object 的底层行为，再攻克包装类的装箱陷阱，掌握 BigInteger 与 BigDecimal 对大数运算和浮点精度的处理，随后学习异常处理与 Lambda，最后补齐日常开发缺不了的五件套——日期时间 API（LocalDate/Instant）、正则表达式、Arrays/Objects 工具类与可变参数。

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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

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

### 14-07 日期时间API：LocalDate与LocalDateTime

**知识点**

- 日期时间 API 在 `java.time` 包（JDK 8 引入）。三个最常用类：`LocalDate`（只有年月日）、`LocalTime`（只有时分秒）、`LocalDateTime`（年月日 + 时分秒）。
- 三个类都是**不可变对象**：任何 `plus`/`minus`/`with` 操作都返回**新对象**，原对象永远不变。所以 `date.plusDays(1);` 单独写一行、不接收返回值，等于什么都没做。
- 获取对象：`LocalDate.now()` 当前日期、`LocalDate.of(2026, 5, 1)` 指定日期、`LocalDate.parse("2026-05-01")` 从字符串解析（默认 ISO 格式 `yyyy-MM-dd`）。
- 常用取值：`getYear()`、`getMonthValue()`（1~12 的数字）、`getDayOfMonth()`、`getDayOfWeek()`（星期枚举）、`lengthOfMonth()`（当月天数）、`isLeapYear()`（是否闰年）。
- 加减：`plusYears` / `plusMonths` / `plusDays` / `minusWeeks` 等，可以链式调用；**加月份跨月末会自动修正**——`2024-01-31` 加一个月得到 `2024-02-29`（闰年），不会出现 `2024-02-31`。
- 比较：`isBefore` / `isAfter` / `isEqual` 判断先后，`equals` 判断相等；"差几天"这类计算下一课配合 `ChronoUnit` 完成。
- 格式化与解析：`DateTimeFormatter.ofPattern("yyyy-MM-dd")`，`fmt.format(date)` 输出字符串、`LocalDate.parse(s, fmt)` 反向解析；**格式必须与字符串严格一致**，否则抛 `DateTimeParseException`。
- `DateTimeFormatter` 本身不可变、**线程安全**，可以定义成常量到处复用（老的 `SimpleDateFormat` 线程不安全，多线程下会算错日期）。
- 易错：`getMonthValue()` 返回数字 1~12，而 `getMonth()` 返回英文月份枚举；写"几月"要用前者。

**示例代码**

```java
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public class LocalDateBasic {
    /** 格式化器定义成常量：不可变、线程安全，可到处复用 */
    static final DateTimeFormatter CN_DATE = DateTimeFormatter.ofPattern("yyyy年MM月dd日");

    public static void main(String[] args) {
        LocalDate today = LocalDate.now();
        LocalDate release = LocalDate.of(2026, 11, 27);
        LocalDate parsed = LocalDate.parse("2026-12-31");

        System.out.println("年=" + today.getYear() + " 月=" + today.getMonthValue()
                + " 日=" + today.getDayOfMonth() + " 星期=" + today.getDayOfWeek()
                + " 本月共" + today.lengthOfMonth() + "天 闰年=" + today.isLeapYear());

        // 加减返回新对象，原对象不变；跨月末自动修正
        LocalDate deadline = release.plusMonths(2).plusDays(15).minusWeeks(1);
        System.out.println("2024-01-31 加1个月 = " + LocalDate.of(2024, 1, 31).plusMonths(1)); // 2024-02-29

        // 格式化与解析（互逆）
        String text = CN_DATE.format(release);
        LocalDate back = LocalDate.parse(text, CN_DATE);
        System.out.println("格式化=" + text + " 解析回来=" + back);
    }
}
```

**课后练习**

1. 统计 2000~2100 年之间的闰年个数并全部输出（用 isLeapYear 判断），最后说明闰年的完整规则（能被 4 整除但不能被 100 整除，或能被 400 整除）。
2. 给定生日字符串 `"2008-05-12"`：解析成 LocalDate 后，输出今年生日是星期几，并用 isBefore/isAfter 判断今年的生日"已过"还是"未过"。
3. 挑战：分别对 2023-01-31、2024-01-31、2024-03-31 三天调用 plusMonths(1)，把结果列成表格，总结 java.time 的月末处理规则；再用 DateTimeFormatter 把三个结果格式化成 "yyyy年MM月dd日"。

### 14-08 日期时间API进阶：Instant、Duration、Period与时区

**知识点**

- `Instant` 是**时间戳**：UTC 时间线上的一点，没有时区概念。`Instant.now()` 当前时刻、`toEpochMilli()` 毫秒值（与 `System.currentTimeMillis()` 同源）。
- **存储用 Instant / UTC，展示才转时区**——这是跨时区系统的铁律。同一串 `LocalDateTime` 字面量在不同时区代表不同时刻，直接存库会出事故。
- `Duration`（时长）：计算两个"带时间"对象之间的物理时长，适用于 `LocalTime`、`LocalDateTime`、`Instant`；`toDays()` / `toHours()` / `toMinutes()` / `toMillis()` 换算。
- `Period`（日期差）：计算两个 `LocalDate` 之间的年、月、日差，`getYears()` / `getMonths()` / `getDays()`；算"年龄"必须用它（Duration 是物理时长，不算年月）。
- `ChronoUnit.DAYS.between(start, end)` 直接得到总天数，弥补 `Period` 不提供总数的问题；同理还有 `ChronoUnit.MONTHS`、`ChronoUnit.HOURS` 等。
- `between` 的方向是**后者减前者**：顺序写反得到负值，表示"倒推"。
- 时区：`ZoneId.of("Asia/Shanghai")`；`ZonedDateTime` = 带时区的完整时间。`zdt.withZoneSameInstant(other)` 把**同一时刻**换到另一个时区显示，时间数字会变、时刻不变。
- 易错：`Duration.between` 不能传 `LocalDate`（没有时间部分），`Period.between` 不能传 `Instant`——类型不匹配直接编译不过，这是 java.time 用类型系统防住的第一类错误。

**示例代码**

```java
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;

public class DateTimeAdvanced {
    public static void main(String[] args) {
        // Instant 给代码计时
        Instant begin = Instant.now();
        long sum = 0;
        for (int i = 0; i < 1_000_000; i++) sum += i;
        Instant end = Instant.now();
        System.out.println("耗时 " + Duration.between(begin, end).toMillis() + " 毫秒");

        // Period 算年龄；ChronoUnit 算总天数
        LocalDate birthday = LocalDate.of(2008, 5, 12);
        Period age = Period.between(birthday, LocalDate.now());
        long totalDays = ChronoUnit.DAYS.between(birthday, LocalDate.now());
        System.out.println(age.getYears() + " 岁，共 " + totalDays + " 天");

        // 同一时刻在不同时区的显示
        ZonedDateTime shanghai = ZonedDateTime.of(2026, 11, 27, 20, 0, 0, 0, ZoneId.of("Asia/Shanghai"));
        ZonedDateTime newYork = shanghai.withZoneSameInstant(ZoneId.of("America/New_York"));
        System.out.println("上海 20:00 -> 纽约 " + newYork.toLocalDateTime());
        System.out.println("同一时刻吗：" + shanghai.toInstant().equals(newYork.toInstant()));
    }
}
```

**课后练习**

1. 用 Instant + Duration 给冒泡排序计时：对 1000 个随机整数排序，输出耗时毫秒数，重复 5 次取平均值，说明为什么不能只用一次的耗时下结论。
2. 给定两个日期字符串 `"2026-01-01"`、`"2027-03-15"`，解析成 LocalDate 后：用 Period 输出"X年X个月X天"，再用 ChronoUnit.DAYS.between 输出总天数，并说明 Period 与 ChronoUnit 各适合什么场景。
3. 挑战：把同一个 `Instant.now()` 分别转成 Asia/Shanghai、America/New_York、UTC 的 ZonedDateTime 打印，验证三者 `toInstant()` 相等；再写一段话解释"为什么跨时区系统直接存 LocalDateTime 会出事故"。

### 14-09 正则表达式入门：Pattern与Matcher

**知识点**

- 正则表达式是描述字符串规则的"模式语言"，四种核心用途：**匹配**（matches）、**查找**（find）、**替换**（replaceAll）、**分割**（split）。
- 字符类：`[abc]` 任取其一、`[^abc]` 取反、`[a-z]` 范围；预定义：`\d` 数字、`\w` 单词字符（字母数字下划线）、`\s` 空白、`.` 任意字符。
- 量词：`*` 0 次以上、`?` 0 或 1 次、`+` 1 次以上、`{n}` 恰好 n 次、`{n,}` 至少 n 次、`{n,m}` 范围。默认**贪婪**（能匹配多长匹配多长），量词后加 `?` 变**懒惰**。
- 边界与分组：`^` 开头、`$` 结尾；`()` 分组并用 `group(1)` 取出；`|` 表示"或"。
- Java 字符串里的反斜杠要写成 `\\`：正则 `\d` 在代码里是 `"\\d"`；元字符 `. * + ? ( ) [ ] { } | ^ $ \` 要匹配本身时必须转义，如匹配小数点写 `"\\."`。
- 两种用法：① `String` 自带的 `matches` / `split` / `replaceAll`——简单直接，但每次都隐式编译一次模式；② `Pattern.compile` + `Matcher`——**模式复用、find 循环、group 取分组**，需要分组提取或高频调用时用它。
- `matches` 是**整串匹配**，`find` 是**子串查找**：模式 `\d{3}` 对 `"a123b"`，matches 为 false，find 能找到 123。
- 常用模式：手机号 `1[3-9]\d{9}`、6 位验证码 `\d{6}`、日期 `\d{4}-\d{2}-\d{2}`、金额 `\d+(\.\d{1,2})?`。
- 易错：`split` 的参数是**正则**——按小数点切要写 `split("\\.")`，直接写 `split(".")` 会把整个串切成空数组；正则只适合做格式初筛，"邮箱真实存在"这类语义校验它无能为力。

**示例代码**

```java
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RegexBasic {
    public static void main(String[] args) {
        // 整串匹配
        System.out.println("13812345678".matches("1[3-9]\\d{9}"));       // true
        System.out.println("199.90".matches("\\d+(\\.\\d{1,2})?"));      // true
        System.out.println("12.345".matches("\\d+(\\.\\d{1,2})?"));      // false

        // split 参数是正则：按小数点切必须转义
        String[] parts = "192.168.1.5".split("\\.");

        // Pattern + Matcher：分组提取
        Pattern log = Pattern.compile("(\\d{4}-\\d{2}-\\d{2}) \\d{2}:\\d{2}:\\d{2} \\[(\\w+)\\] order-(\\d+)");
        Matcher m = log.matcher("2026-11-27 10:15:30 [ERROR] order-1001 支付超时");
        if (m.find()) {
            System.out.println("日期=" + m.group(1) + " 级别=" + m.group(2) + " 订单号=" + m.group(3));
        }

        // 贪婪 vs 惰性
        Matcher lazy = Pattern.compile("<.+?>").matcher("<a><b>");
        while (lazy.find()) System.out.print(lazy.group() + " ");   // <a> <b>
    }
}
```

**课后练习**

1. 编写方法 `validate(String type, String input)`：type 为 phone/code/date/amount 时分别校验手机号（11 位、1 开头第二位 3-9）、6 位数字验证码、`yyyy-MM-dd` 日期、两位小数金额，返回 boolean；对 `"23812345678"`、`"12.345"`、`"2026-2-7"` 等反例逐一验证并解释失败原因。
2. 给定一段含多个手机号的文本，用 Pattern + Matcher 找出所有手机号，并按 `138****5678` 格式脱敏输出（提示：可用 group(1) + replaceFirst 或 substring 拼接）。
3. 挑战：解释为什么 `"-a-b-c-".split("-")` 的结果首尾各有一个空字符串；再写正则把 `"张三  李四\t王五"` 这类连续空白压成单个空格，并对比 `" +"` 与 `"\\s+"` 两种写法处理制表符时的差异。

### 14-10 Arrays与Objects工具类

**知识点**

- `Arrays`（java.util）常用方法：`toString` 打印数组、`sort` 排序、`binarySearch` 二分查找、`copyOf` / `copyOfRange` 复制、`fill` 填充、`asList` 转固定长度列表。
- `sort` 对基本类型用双轴快速排序；对对象数组要求元素实现 `Comparable`，否则抛 `ClassCastException`（自定义比较器版本第 15 章细讲）。
- `binarySearch` **必须先有序**：对无序数组结果无意义（返回负数，不报错）；找不到返回 `-(插入点) - 1`，可据此知道该插在哪。
- 扩容套路：`Arrays.copyOf(arr, arr.length * 2)`——复制到指定长度的新数组，原数组不变；ArrayList 的自动扩容就是这个思想。
- `Arrays.asList(...)` 返回**定长列表**：`add`/`remove` 抛 `UnsupportedOperationException`；且对 `int[]` 这类基本类型数组会把整个数组当成**一个元素**，要用 `Integer[]`。
- `Objects`（java.util）空安全工具：`equals(a, b)` 内部先判 null 再比较；`hash(...)` 一行算多字段哈希；`isNull` / `nonNull` 判空。
- `requireNonNull(obj, "提示")`：参数为 null 时抛带提示的 NPE——"快速失败"，把错误暴露在入口而不是深处的莫名其妙处。
- 写 `equals` / `hashCode` 时配套用 `Objects.equals` / `Objects.hash`，可以少写一堆 null 判断（第 15 章 HashSet 去重会直接用到）。
- 易错：`binarySearch` 前忘 `sort`；`asList` 之后试图增删元素；要用 `Arrays.equals(a, b)` 逐元素比较而不是 `==`。

**示例代码**

```java
import java.util.Arrays;
import java.util.Objects;

public class ArraysObjectsUtil {
    public static void main(String[] args) {
        int[] scores = {88, 73, 95, 61, 88};
        Arrays.sort(scores);
        System.out.println(Arrays.toString(scores));        // [61, 73, 88, 88, 95]
        System.out.println(Arrays.binarySearch(scores, 88)); // 已有序才能二分
        int[] grown = Arrays.copyOf(scores, scores.length * 2); // 扩容：ArrayList 同款思想

        System.out.println(Objects.equals(null, "x"));       // false，空安全
        String safe = Objects.requireNonNull(null, "姓名不能为 null"); // 快速失败
    }
}
```

**课后练习**

1. 用 `Arrays.copyOf` 实现方法 `int[] grow(int[] arr, int minCapacity)`：当长度不足 minCapacity 时扩容到 `max(原长*2, minCapacity)` 并保留原数据，测试扩容前后的内容与长度。
2. 写方法 `safeCompare(String a, String b)`：全程不出现 NPE——相等判断用 `Objects.equals`，打印用 `Objects.toString(a, "空")`，必传参数用 `requireNonNull` 校验；分别用 null 实参验证每个环节的行为。
3. 挑战：对一个 10 万元素的随机 int 数组，先 `sort` 再用 `binarySearch` 查 1000 个目标值并计时；改成线性遍历查找同样 1000 个并计时，输出两种方式的耗时差，总结"排序一次、二分多次"什么时候才划算。

### 14-11 可变参数与main方法的args

**知识点**

- 可变参数（varargs）：`修饰符 返回值类型 方法名(参数类型... 参数名)`，本质就是**数组**；调用方可以传 0~n 个实参，方法体内按数组遍历。
- 两条硬规则：**可变参数必须是参数列表的最后一个**；一个方法**只能有一个**可变参数。
- 与重载的匹配顺序：先精确匹配**固定参数**版本，匹配不上才走可变参数版本——`sum(int, int)` 与 `sum(int...)` 同时存在时，传两个 int 走前者。
- 数组可以直接传给可变参数形参；传 `null` 有歧义（既可当空数组也可当缺失元素），要么强转类型，要么干脆避免。
- "至少要有一个"的写法：固定参数在前 + 可变参数在后，如 `max(int first, int... rest)`——把空参检查从运行时提前到编译期。
- main 的 `String[] args` 接收**命令行参数**：`java Demo 张三 18` → `args[0]="张三"`、`args[1]="18"`；IDE 里在 Run Configuration 的 Program arguments 填写，效果相同。
- args 可能为空（不传参数时长度是 0），**取 `args[0]` 前必须先判长度**，否则 `ArrayIndexOutOfBoundsException`。
- 泛型可变参数会有"堆污染"警告（`@SafeVarargs`），学完第 15 章泛型再回头看。
- 易错：可变参数后面再写别的参数（编译报错）；同时存在固定版本与可变版本造成调用歧义；对 args 不判空直接下标访问。

**示例代码**

```java
import java.util.Arrays;

public class VarargsAndMainArgs {
    public static void main(String[] args) {
        System.out.println(sum());        // 0
        System.out.println(sum(1, 2, 3, 4)); // 10
        System.out.println(sum(new int[]{10, 20, 30})); // 60，数组直接传
        report("语文成绩", 88, 92, 75);

        // 重载匹配：sum(1,2) 命中固定版本，返回 (1+2)*100
        System.out.println(sum(1, 2));    // 300，不是 3

        // main 的 args：先判长度再取值
        if (args.length >= 2) {
            System.out.println("姓名=" + args[0] + "，明年 " + (Integer.parseInt(args[1]) + 1) + " 岁");
        }
    }

    static int sum(int a, int b) { return (a + b) * 100; } // 固定版本优先被匹配

    static int sum(int... nums) {
        int total = 0;
        for (int n : nums) total += n;
        return total;
    }

    static void report(String title, int... values) {
        System.out.println(title + " 共 " + values.length + " 门：" + Arrays.toString(values));
    }
}
```

**课后练习**

1. 写方法 `max(int first, int... rest)`：至少要有一个参数，返回其中的最大值；解释为什么用"固定参数 + 可变参数"比纯 `max(int... nums)` 更好（空参检查从运行时提前到编译期）。
2. 写方法 `join(String sep, Object... items)`：用给定分隔符拼接元素，null 元素输出字面量 "null"；分别用 `join("-", "a", null, "c")` 和 `join(",", new String[]{})` 验证边界。
3. 挑战：写一个"命令行计算器"：`java Calc add 1 2 3` 输出 6，`java Calc max 4 9 2` 输出 9；args 不足、第一个词不是 add/max 时打印用法说明，且空 args 运行不能崩溃（提示：main(String[] args) 里先判长度，逻辑放在一个接收 String[] 的方法里便于测试）。

## 本章综合练习

### 综合题：金融分期计算器 v2（健壮性、日期与可变参数收口）

**场景**

做一个小型分期计算器 v2：本金、期数、年利率由用户输入，输出每期应还、总利息、总还款；用 BigDecimal 算钱、用 LocalDate 生成还款日历、用正则初筛录入、用工具类与可变参数收口统计。

**任务**
1. 用 BigDecimal 实现等额本息每期还款额计算，结果保留两位小数并指定 HALF_UP 舍入，说明为什么不能用 double。
2. 用 Math 实现四舍五入到分、向上取整到元，对比 Math.round 与 BigDecimal.setScale 的差异；用 Integer 包装类写出 null 拆箱导致 NullPointerException 的例子及修复；用 BigInteger 计算 50! 并说明 long 从哪个阶乘开始溢出。
3. 用 try-catch + 正则让录入健壮：金额用 `\d+(\.\d{1,2})?` 初筛格式，期数、利率非法（非数字、0 期、负利率）都要提示并重新录入，程序不崩溃；finally 里打印"本次录入结束"。
4. 用 LocalDate 生成还款日历：放款日为当月 X 日，逐期 plusMonths(1)，验证月末自动修正（1 月 31 日放款、2 月顺延到月末），用 DateTimeFormatter 按 "yyyy年MM月dd日" 输出每期还款日。
5. 自定义函数式接口 `MoneyFormatter { String format(BigDecimal amount); }`，用 lambda 实现"元.分"两位输出，再用 lambda 把每期还款额按金额降序排序后打印。
6. 用可变参数实现 `totalOf(BigDecimal first, BigDecimal... rest)` 汇总所有期数金额，与逐期累加的结果对比，说明两者必须完全一致。

**验收清单**
- [ ] 分期结果与手工计算误差不超过 0.01 元，每期金额之和等于总还款额。
- [ ] 本金为 0、期数为 0、利率为 0、金额格式非法（如 12.345、abc）四种边界都有明确处理。
- [ ] null 拆箱的异常能被复现，修复后不再出现；long 版 50! 的溢出位置与 BigInteger 版对比清楚。
- [ ] 还款日历期数与输入期数一致，1 月 31 日放款在 2 月自动顺延到月末，输出格式统一。
- [ ] 正则初筛能拦住非法格式，不合法输入不会让程序崩溃，能重新录入并给出明确提示。
- [ ] 可变参数汇总与 BigDecimal 逐期累加结果完全一致；MoneyFormatter 只有一个抽象方法。
