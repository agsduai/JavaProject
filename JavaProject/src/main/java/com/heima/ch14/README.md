# 常用类API（com.heima.ch14）

`package com.heima.ch14`

| 编号 | 课名 | 文件 |
| --- | --- | --- |
| 14-01 | Math类和两道算法题 | [MathClass.java](MathClass.java) |
| 14-02 | System类和Object类 | [SystemObjectClass.java](SystemObjectClass.java) |
| 14-03 | 包装类 | [WrapperClass.java](WrapperClass.java) |
| 14-04 | BigInteger和BigDecimal | [BigIntegerDecimal.java](BigIntegerDecimal.java) |
| 14-05 | 异常处理入门 | [ExceptionHandlingBasics.java](ExceptionHandlingBasics.java) |
| 14-06 | Lambda 与函数式接口入门 | [LambdaBasics.java](LambdaBasics.java) |
| 14-07 | 日期时间API：LocalDate与LocalDateTime | [LocalDateBasic.java](LocalDateBasic.java) |
| 14-08 | 日期时间API进阶：Instant、Duration、Period与时区 | [DateTimeAdvanced.java](DateTimeAdvanced.java) |
| 14-09 | 正则表达式入门：Pattern与Matcher | [RegexBasic.java](RegexBasic.java) |
| 14-10 | Arrays与Objects工具类 | [ArraysObjectsUtil.java](ArraysObjectsUtil.java) |
| 14-11 | 可变参数与main方法的args | [VarargsAndMainArgs.java](VarargsAndMainArgs.java) |

> 练习题在每课文件末尾的注释块中，无参考答案。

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

> 同一道题也写在 [VarargsAndMainArgs.java](VarargsAndMainArgs.java) 文件末尾的注释块中，无参考答案；完整笔记见 [第14章-常用类API.md](../../../../../../../黑马Java课程笔记/第14章-常用类API.md) 的「本章综合练习」一节。
