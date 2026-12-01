/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：14-09
 * 课名：正则表达式入门：Pattern与Matcher
 * ------------------------------------------------------------
 * 知识点：
 *   - 正则表达式是描述字符串规则的"模式语言"，四种核心用途：**匹配**（matches）、**查找**（find）、**替换**（replaceAll）、**分割**（split）。
 *   - 字符类：`[abc]` 任取其一、`[^abc]` 取反、`[a-z]` 范围；预定义：`\d` 数字、`\w` 单词字符（字母数字下划线）、`\s` 空白、`.` 任意字符。
 *   - 量词：`*` 0 次以上、`?` 0 或 1 次、`+` 1 次以上、`{n}` 恰好 n 次、`{n,}` 至少 n 次、`{n,m}` 范围。默认**贪婪**（能匹配多长匹配多长），量词后加 `?` 变**懒惰**。
 *   - 边界与分组：`^` 开头、`$` 结尾；`()` 分组并用 `group(1)` 取出；`|` 表示"或"。
 *   - Java 字符串里的反斜杠要写成 `\\`：正则 `\d` 在代码里是 `"\\d"`；元字符 `. * + ? ( ) [ ] { } | ^ $ \` 要匹配本身时必须转义，如匹配小数点写 `"\\."`。
 *   - 两种用法：① `String` 自带的 `matches` / `split` / `replaceAll`——简单直接，但每次都隐式编译一次模式；② `Pattern.compile` + `Matcher`——**模式复用、find 循环、group 取分组**，需要分组提取或高频调用时用它。
 *   - `matches` 是**整串匹配**，`find` 是**子串查找**：模式 `\d{3}` 对 `"a123b"`，matches 为 false，find 能找到 123。
 *   - 常用模式：手机号 `1[3-9]\d{9}`、6 位验证码 `\d{6}`、日期 `\d{4}-\d{2}-\d{2}`、金额 `\d+(\.\d{1,2})?`。
 *   - 易错：`split` 的参数是**正则**——按小数点切要写 `split("\\.")`，直接写 `split(".")` 会把整个串切成空数组；正则只适合做格式初筛，"邮箱真实存在"这类语义校验它无能为力。
 * ============================================================
 */

package com.heima.ch14;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

// ==================== 示例代码 ====================

public class RegexBasic {
    public static void main(String[] args) {
        // 1) 整串匹配：String.matches 校验格式
        String phone = "13812345678";
        System.out.println("手机号合法：" + phone.matches("1[3-9]\\d{9}"));
        System.out.println("验证码合法：" + "042517".matches("\\d{6}"));
        System.out.println("日期格式合法：" + "2026-11-27".matches("\\d{4}-\\d{2}-\\d{2}"));
        System.out.println("金额格式合法：" + "199.90".matches("\\d+(\\.\\d{1,2})?")
                + " / " + "12.345".matches("\\d+(\\.\\d{1,2})?"));

        // 2) split 与 replaceAll：参数是正则
        String ip = "192.168.1.5";
        String[] parts = ip.split("\\.");          // 必须 \\. 转义小数点
        System.out.println("IP 分段数：" + parts.length + "，末段=" + parts[parts.length - 1]);

        String messy = "张三   李四\t\t王五    赵六";
        System.out.println("压缩空白：" + messy.replaceAll("\\s+", " "));

        // 3) 整串匹配 vs 子串查找
        Pattern threeDigits = Pattern.compile("\\d{3}");
        System.out.println("matches(\"a123b\") = " + "a123b".matches("\\d{3}"));
        Matcher m1 = threeDigits.matcher("a123b456c");
        while (m1.find()) {
            System.out.println("find 找到：" + m1.group() + "（位置 " + m1.start() + "~" + m1.end() + "）");
        }

        // 4) 分组提取：从日志行取日期、级别、订单号
        Pattern log = Pattern.compile("(\\d{4}-\\d{2}-\\d{2}) \\d{2}:\\d{2}:\\d{2} \\[(\\w+)\\] order-(\\d+)");
        Matcher m2 = log.matcher("2026-11-27 10:15:30 [ERROR] order-1001 支付超时");
        if (m2.find()) {
            System.out.println("日期=" + m2.group(1) + " 级别=" + m2.group(2) + " 订单号=" + m2.group(3));
        }

        // 5) 贪婪 vs 惰性
        String tags = "<a><b>";
        Matcher greedy = Pattern.compile("<.+>").matcher(tags);
        Matcher lazy = Pattern.compile("<.+?>").matcher(tags);
        greedy.find();
        System.out.println("贪婪结果：" + greedy.group());
        System.out.print("惰性结果：");
        while (lazy.find()) {
            System.out.print(lazy.group() + " ");
        }
        System.out.println();
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 编写方法 `validate(String type, String input)`：type 为 phone/code/date/amount 时分别校验手机号（11 位、1 开头第二位 3-9）、6 位数字验证码、`yyyy-MM-dd` 日期、两位小数金额，返回 boolean；对 `"23812345678"`、`"12.345"`、`"2026-2-7"` 等反例逐一验证并解释失败原因。
 * 2. 给定一段含多个手机号的文本，用 Pattern + Matcher 找出所有手机号，并按 `138****5678` 格式脱敏输出（提示：可用 group(1) + replaceFirst 或 substring 拼接）。
 * 3. 挑战：解释为什么 `"-a-b-c-".split("-")` 的结果首尾各有一个空字符串；再写正则把 `"张三  李四\t王五"` 这类连续空白压成单个空格，并对比 `" +"` 与 `"\\s+"` 两种写法处理制表符时的差异。
 * ============================================================
 */
