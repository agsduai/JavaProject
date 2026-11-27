# 阶段项目实战（com.heima.ch13）

`package com.heima.ch13`

| 编号 | 课名 | 文件 |
| --- | --- | --- |
| 13-01 | 项目介绍和主页面搭建 | [ProjectMainPage.java](ProjectMainPage.java) |
| 13-02 | 用户类和注册的业务 | [UserRegister.java](UserRegister.java) |
| 13-03 | 验证码和登录业务的完整实现 | [LoginAndCaptcha.java](LoginAndCaptcha.java) |
| 13-04 | 准备工作（编写游戏角色的继承结构） | [GameRoleStructure.java](GameRoleStructure.java) |
| 13-05 | 准备工作（创建敌我双方的角色） | [CreateCharacters.java](CreateCharacters.java) |
| 13-06 | 战斗前（增强属性，选择敌人，打印血条） | [BeforeBattle.java](BeforeBattle.java) |
| 13-07 | 战斗中（我方回合） | [HeroTurn.java](HeroTurn.java) |
| 13-08 | 战斗中（敌方回合） | [EnemyTurn.java](EnemyTurn.java) |
| 13-09 | 战斗结算（恢复血量，增加属性，是否继续） | [BattleSettlement.java](BattleSettlement.java) |
| 13-10 | 游戏最终结算 | [FinalSettlement.java](FinalSettlement.java) |
| 13-11 | 阶段项目的作业 | [ProjectHomework.java](ProjectHomework.java) |

> 练习题在每课文件末尾的注释块中，无参考答案。

## 本章综合练习

### 综合题：回合制战斗项目收口（继承 + 多态）

**场景**

把第 13 章的阶段项目收成一个完整可运行的版本：用继承结构组织敌我双方角色，做回合制战斗、血条显示、战报回放与战后结算。这一题只做控制台，不做界面。

**任务**
1. 设计继承结构：抽象父类 Role（名字、血量、攻击力、防御力、是否存活），子类 Hero 与 Enemy 各自重写 attack(Role target)；在 main 里用 Role 数组统一管理双方角色，说明为什么用父类引用而不是给每个角色复制一套逻辑。
2. 实现回合制主循环：我方回合 → 敌方回合 → 回合结算，每回合打印行动日志；已阵亡的角色跳过行动，一方全灭时结束循环。
3. 实现血条与战报：用当前血量/最大血量算百分比，用字符拼出血条；把每回合事件追加进 StringBuilder，战斗结束后逐行回放整场战报。
4. 实现战后结算：按造成的伤害与击杀数计算评级（S/A/B/C 四档），每连胜一场把回血比例提高 5%，结算后可以选择再战或退出。

**验收清单**
- [ ] 编译零错误，角色类全部按继承结构组织，没有为每个角色复制一套攻击逻辑。
- [ ] 阵亡角色不再行动，一方全灭时循环能正常结束，不出现死循环。
- [ ] 血条长度与血量百分比一致，血量归零时显示空血条。
- [ ] 战报逐行回放的内容与战斗中实际发生的事件一致，评级规则固定且可复现。

> 同一道题也写在 [ProjectHomework.java](ProjectHomework.java) 文件末尾的注释块中，无参考答案；完整笔记见 [第13章-阶段项目实战.md](../../../../../../../黑马Java课程笔记/第13章-阶段项目实战.md) 的「本章综合练习」一节。
