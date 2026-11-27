/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：14-05
 * 课名：异常处理入门
 * ------------------------------------------------------------
 * 知识点：
 *   - Throwable 分两支：Error（JVM 级故障，如 StackOverflowError，不应捕获）与 Exception（程序可处理）。
 *   - Exception 分**受检**（Checked，如 IOException、SQLException：编译器要求处理）与**非受检**（RuntimeException 及其子类，如 NullPointerException、NumberFormatException、ArrayIndexOutOfBoundsException）。
 *   - 捕获用 `try-catch`：catch 可以写多个，必须"子类在前、父类在后"；`finally` 无论是否异常都会执行（`System.exit` 除外）。
 *   - 抛出用 `throw new XxxException(...)`；本方法不处理时用 `throws` 在方法签名上声明，责任交给调用方。
 *   - 自定义异常继承 `Exception`（受检，调用方必须处理）或 `RuntimeException`（非受检）；构造里一般保留 message 与 cause。
 *   - `try-with-resources`（JDK 7+）自动关闭实现了 `AutoCloseable` 的资源，关闭顺序与打开相反，比手写 finally 更安全，第 16 章 IO 会大量使用。
 *   - 易错：catch 里把异常吞掉不打印（问题被隐藏）；finally 里写 return 会吞掉 try 中的异常；catch 顺序写反（父类在前）直接编译报错。
 *   - 异常信息要"带上下文"：至少写清操作、参数、实际值，否则线上只能看到一句"系统错误"。
 * ============================================================
 */

package com.heima.ch14;

// ==================== 示例代码 ====================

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
    private static final long serialVersionUID = 1L;

    InsufficientBalanceException(String message) {
        super(message);
    }
}

/** 受检异常：调用方必须处理（try-catch 或继续 throws） */
class RefundRejectedException extends Exception {
    private static final long serialVersionUID = 1L;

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

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 用 `Integer.parseInt` 分别解析 `"12x"`、`""`、`null` 三种输入，把每种抛出的异常类名与 message 记录成表格，说明 `null` 为什么抛的不是 NumberFormatException。
 * 2. 写方法 `divide(int a, int b)`：b 为 0 时抛出**非受检**自定义异常 `DivideByZeroException`；再写一个**受检**版本（方法签名带 `throws`），在 main 里分别 try-catch，说明为什么受检版本的调用方"不处理就编译不过"。
 * 3. 挑战：写一个 finally 里 return 的最小例子，验证它会吞掉 try 中的异常；再改写成正确写法（finally 只做清理、不 return），并说明 try-with-resources 相比 finally 关闭资源的两个优势。
 * ============================================================
 */
