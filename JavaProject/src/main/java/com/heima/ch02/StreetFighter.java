/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 课号：2-03
 * 课名：变量练习-街头霸王
 * ------------------------------------------------------------
 * 知识点：
 *   - 考查内容：根据数据特点选择类型定义变量，并用字符串拼接输出角色信息。
 *   - 思路：每条信息对应一个变量——文字用 String、整数血量攻击力用 int、真假状态用 boolean。
 *   - 输出格式：`System.out.println("标签：" + 变量);`，加上标签让信息一目了然。
 *   - 易错点：String 的 S 必须大写；字符串内容里的中英文引号不要混用。
 * ============================================================
 */

package com.heima.ch02;

// ==================== 示例代码 ====================

public class StreetFighter {
    public static void main(String[] args) {
        // 用变量保存格斗游戏《街头霸王》角色"隆"的信息
        String name = "隆";             // 角色姓名
        int hp = 300;                   // 血量
        int attack = 85;                // 攻击力
        int defense = 60;               // 防御力
        String skill = "波动拳";         // 必杀技名称
        boolean isUnlock = true;        // 是否已解锁
        // 拼接输出角色信息
        System.out.println("===== 角色信息 =====");
        System.out.println("姓名：" + name);
        System.out.println("血量：" + hp);
        System.out.println("攻击力：" + attack);
        System.out.println("防御力：" + defense);
        System.out.println("必杀技：" + skill);
        System.out.println("是否已解锁：" + isUnlock);


        //肯
        String name1 = "肯";
        int hp1 = 280;
        int attack1 = 90;
        int defense1 = 45;
        String skill1 = "升龙拳";
        boolean isUnlock1 = true;

        System.out.println("===== 角色信息 =====");
        System.out.println("姓名：" + name1);
        System.out.println("血量：" + hp1);
        System.out.println("攻击力：" + attack1);
        System.out.println("防御力：" + defense1);
        System.out.println("必杀技：" + skill1);
        System.out.println("是否已解锁：" + isUnlock1);

        //春丽
        String name2 = "春丽";
        int level = 18;
        int hp2 = 320;
        float experience = 9765.5F;
        boolean inTeam = true;
        System.out.println(name2 + " | 等级" + level + " | 血量" + hp2 + " | 是否组队" + inTeam);
        System.out.println("经验值：" + experience);

        //3
        System.out.println("隆对肯打出一记波动拳");
        int sh = attack - defense1;
        System.out.println("肯受到" + sh + "点伤害，剩余血量" + (hp1-sh));
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 仿照本课写法，为角色"肯（Ken）"定义变量：姓名、血量 280、攻击力 90、防御力 45、必杀技"升龙拳"，并输出他的全部信息。
 * 2. 为角色"春丽"额外定义等级（18）、经验值（8765.5）、是否组队（true）三个变量，并把她的信息整理成一行输出，格式：`春丽 | 等级18 | 血量320 | 是否组队true`。
 * 3. 挑战：隆对肯（血量 280、防御力 45）打出一记攻击力为 85 的波动拳，用变量计算伤害（伤害 = 攻击力 - 防御力）与肯的剩余血量，输出"肯受到XX点伤害，剩余血量XX"。
 * ============================================================
 */
