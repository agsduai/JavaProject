/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 课号：2-08
 * 课名：标识符
 * ------------------------------------------------------------
 * 知识点：
 *   - 标识符是对类名、变量名、方法名等的统称。
 *   - 硬性规则：由字母、数字、下划线 _ 和 $ 组成；不能以数字开头；不能是关键字；严格区分大小写。
 *   - 软性建议——驼峰命名：变量名、方法名用小驼峰（首单词小写，后面每个单词首字母大写，如 maxScore）；类名用大驼峰（每个单词首字母都大写，如 StudentScore）。
 *   - 常量建议全大写、单词间用下划线分隔（了解）。
 *   - 不建议用中文或拼音命名。
 * ============================================================
 */

package com.heima.ch02;

// ==================== 示例代码 ====================

public class Identifier {
    public static void main(String[] args) {
        // 小驼峰：变量名第一个单词首字母小写，后面单词首字母大写
        int studentScore = 95;
        double maxPrice = 99.9;
        boolean userIsLogin = true;
        // 大驼峰：类名每个单词首字母都大写，如本类 Identifier
        // 合法但不规范的写法（能编译，不建议）
        int student_score = 88;
        // 中文和拼音语法上合法，但实际开发禁止使用（中文标识符仅作反例，已注释）
        // int studentScore = 90;
        int xueShengNianLing = 18;
        // 非法示例（取消注释会编译报错）：
        // int 2name = 1;      // 不能以数字开头
        // int class = 2;      // 不能是关键字
        // int stu-name = 3;   // 不能包含减号
        System.out.println(studentScore + " " + maxPrice + " " + userIsLogin);
        // 合法但不规范：下划线命名能编译，但 Java 约定变量用小驼峰
        System.out.println(student_score + " " + xueShengNianLing);

        // 练习2：按驼峰规范为四个场景起名、赋值并输出
        int studentGrades = 260;
        int totalOrderAmount = 980;
        int currentGameLevelCount = 18;
        boolean isUserLoggedIn = true;
        System.out.println(studentGrades + " " + totalOrderAmount + " "
                + currentGameLevelCount + " " + isUserLoggedIn);

        // 练习3：语法合法但不符合规范（局部变量也应用小驼峰），改为 maxScore
        int maxScore = 90;
        System.out.println(maxScore);
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 判断下列标识符哪些合法、哪些非法：`2name`、`_score`、`$money`、`class`、`userName`、`stu-name`、`公共汽车`。
 * 2. 按驼峰命名规范，为下列场景各起一个变量名并赋值输出：学生成绩、订单总金额、当前游戏关卡数、用户是否登录。
 * 3. 挑战：下面的定义语法上是否合法？是否符合规范？分别说明理由，并写出改进后的版本：`int MaxScore = 100;`、`int student_name = 2;`、`int 学生成绩 = 90;`。
 * ============================================================
 */
