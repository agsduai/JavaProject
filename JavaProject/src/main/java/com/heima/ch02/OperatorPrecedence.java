/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 课号：2-24
 * 课名：运算符的优先级
 * ------------------------------------------------------------
 * 知识点：
 *   - 优先级从高到低大致为：小括号 > 一元运算符（! ++ --）> 乘除模 > 加减 > 关系 > 逻辑（&& 高于 ||）> 三元 > 赋值。
 *   - 小括号优先级最高，拿不准时就加小括号。
 *   - && 的优先级高于 ||：`a || b && c` 等价于 `a || (b && c)`。
 *   - 关系运算符高于逻辑运算符：`a > b && b > c` 可以直接写。
 *   - 赋值运算符优先级最低，总是最后执行。
 *   - 读单个字符的固定写法：`sc.next().charAt(0)`——`next()` 读一个单词，`charAt(0)` 取第一个字符；charAt 是 String 的方法（第 12 章细讲），此处当固定用法记住即可。
 * ============================================================
 */

package com.heima.ch02;

import java.util.Scanner;

// ==================== 示例代码 ====================
/*
 * ============================================================
 * 本章综合练习（无参考答案）
 * ------------------------------------------------------------
 * 【场景】
 * 社区便利店要上一个控制台收银小工具：店员依次录入商品单价、数量、会员等级，程序算出小计、折扣、实付，并打印一张对齐的小票。全程只用本课学的变量、数据类型、键盘录入、运算符和字符串拼接。
 * 【任务】
 * 1. 用 Scanner 录入单价（double）、数量（int）、会员等级（char，用 next().charAt(0) 读取，避免残留换行），并说明为什么不能先 nextInt() 再 nextLine()。
 * 2. 按 A 级 8 折、B 级 9 折、C 级无折扣计算小计、优惠金额、实付金额；金额一律换算成「分」用 int 计算（1 元 = 100 分），输出时拼成「元.分」两位形式（如 2400 分输出 24.00）。
 * 3. 增加「满 100 减 15」（以分计即满 10000 分减 1500 分）：折扣后金额达标再减，输出最终实付与累计优惠，用三元运算符写判断。
 * 4. 用变量存一个三位整数的金额（单位：分），分别取出个位、十位、百位打印，验证数值拆分与整除取余的配合。
 * 【验收清单】
 * [ ] 编译零错误，运行不抛异常，输入 0 元或 0 件时金额显示 0.00 而不是报错。
 * [ ] 小票四列（项目、数量、单价、金额）列宽对齐，金额统一按「元.分」两位输出。
 * [ ] A/B/C 三档折扣各跑一遍，优惠金额与实付金额相加等于小计。
 * [ ] 代码中不出现魔法数字，折扣率与满减阈值都定义成具名常量；金额累加全程用 int 分，不用 double。
 * ============================================================
 */
public class OperatorPrecedence {
    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        // 折扣率与满减阈值定义成具名常量（百分比 / 分）
        final int RATE_A_PERCENT = 80;
        final int RATE_B_PERCENT = 90;
        final int FULL_THRESHOLD_FEN = 10_000;   // 满 100 元
        final int FULL_REDUCE_FEN = 1_500;       // 减 15 元

        System.out.println("请输入商品单价（元）：");
        double unitPrice = sc.nextDouble();
        System.out.println("请输入数量：");
        int count = sc.nextInt();
        System.out.println("请输入会员等级（A/B/C）：");
        char level = sc.next().charAt(0);

        // 金额换算成“分”，用整数计算，避免小数误差
        long subtotalFen = (long) (unitPrice * 100 + 0.5) * count;
        long discountFen = 0;
        if (level == 'A') {
            discountFen = subtotalFen * (100 - RATE_A_PERCENT) / 100;
        } else if (level == 'B') {
            discountFen = subtotalFen * (100 - RATE_B_PERCENT) / 100;
        } else if (level != 'C') {
            System.out.println("会员等级输入有误，按无折扣计算");
        }

        // 满减：折扣后金额达标再减，用三元运算符写判断
        long payableFen = subtotalFen - discountFen;
        payableFen = payableFen >= FULL_THRESHOLD_FEN ? payableFen - FULL_REDUCE_FEN : payableFen;
        long totalDiscountFen = subtotalFen - payableFen;

        // 统一输出“元.分”两位：整除 + 取余，不足两位的补 0
        System.out.println("项目\t数量\t单价\t金额");
        System.out.println("商品\t" + count + "\t" + unitPrice + "\t"
                + (subtotalFen / 100) + "." + (subtotalFen % 100 < 10 ? "0" : "") + subtotalFen % 100);
        System.out.println("小计：" + (subtotalFen / 100) + "."
                + (subtotalFen % 100 < 10 ? "0" : "") + subtotalFen % 100 + " 元");
        System.out.println("优惠：" + (totalDiscountFen / 100) + "."
                + (totalDiscountFen % 100 < 10 ? "0" : "") + totalDiscountFen % 100 + " 元");
        System.out.println("实付：" + (payableFen / 100) + "."
                + (payableFen % 100 < 10 ? "0" : "") + payableFen % 100 + " 元");

        // 练习4：用变量存三位整数金额（单位：分），取出个位、十位、百位
        int amountFen = 587;
        int ge = amountFen % 10;
        int shi = amountFen / 10 % 10;
        int bai = amountFen / 100 % 10;
        System.out.println("金额 " + amountFen + " 分 -> 个位:" + ge
                + " 十位:" + shi + " 百位:" + bai);

//        // 乘除模高于加减
//        System.out.println(3 + 4 * 2);     // 11
//        System.out.println((3 + 4) * 2);   // 14：小括号改变顺序
//        System.out.println(5 % 2 * 3);     // 3：同级别从左到右
//        // && 优先级高于 ||
//        System.out.println(true || false && false);     // true：先算&&
//        System.out.println((true || false) && false);   // false：加括号改变顺序
//        // 关系高于逻辑
//        int a = 10;
//        int b = 5;
//        System.out.println(a > b && b > 0);   // 先比较再逻辑与，true
//        // 一元运算符优先级很高
//        int c = 5;
//        System.out.println(-c * 2 + 10);   // 0：先取负再乘2
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 先心算预测输出结果，再写程序验证：`3 + 4 * 2`、`(3 + 4) * 2`、`10 > 3 && 2 > 1`、`5 % 2 * 3`。
 * 2. 对表达式 `6 % 4 + 3 * 2`：先预测不加括号的结果；再通过添加小括号写出至少两个结果不同的版本，逐一验证。
 * 3. 挑战：用三个 boolean 变量 a、b、c 分别计算 `a || b && c` 与 `(a || b) && c`，输出两组结果，并在注释里说明优先级差异如何导致了不同。
 * ============================================================
 */


