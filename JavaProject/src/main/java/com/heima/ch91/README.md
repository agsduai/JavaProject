# 用户行为分析与增长洞察设计（com.heima.ch91）

`package com.heima.ch91`

| 编号 | 课名 | 文件 |
| --- | --- | --- |
| 91-01 | 行为分析全景与埋点模型 | [EventSchema.java](EventSchema.java) |
| 91-02 | Session 切分 | [SessionSplit.java](SessionSplit.java) |
| 91-03 | 漏斗分析 | [FunnelAnalysis.java](FunnelAnalysis.java) |
| 91-04 | 留存分析：Cohort 三角形 | [RetentionCohort.java](RetentionCohort.java) |
| 91-05 | UV 统计：HyperLogLog 基数估算 | [HyperLogLog.java](HyperLogLog.java) |
| 91-06 | 路径分析 | [PathAnalysis.java](PathAnalysis.java) |
| 91-07 | 行为特征与用户分群 | [BehaviorProfile.java](BehaviorProfile.java) |
| 91-08 | 漏斗异常检测 | [FunnelAlert.java](FunnelAlert.java) |
| 91-09 | 预聚合与查询性能 | [PreAggregate.java](PreAggregate.java) |
| 91-10 | 增长指标体系与北极星 | [GrowthMetrics.java](GrowthMetrics.java) |
| 91-11 | 综合案例：新功能上线的行为分析全链路 | [AnalyticsCase.java](AnalyticsCase.java) |

> 练习题在每课文件末尾的注释块中，无参考答案。

## 本章综合练习

### 综合题：行为分析中台的新功能上线落地

**场景**

平台上线「猜你喜欢」推荐位：日活 50 万、曝光 5 万/日，运营要求「曝光到点击转化 > 30%、使用用户 7 日回访 > 15%」，数据团队要求「埋点 schema 校验前置、漏斗与留存口径全局唯一、异常自动巡检」。请设计行为分析中台的核心链路并给出验证数据。

**呼应**

增长贯穿画像。

**任务**
1. 立埋点地基：事件 schema（白名单事件名/必填字段/属性类型）与版本化策略，验证校验通过率与「漏斗断在埋点缺失处」的机制。
2. 切会话：30 分钟间隔 + 跨天双规则、事件先排序再切分、弹跳会话单独分析，验证切分的可复算性。
3. 建漏斗与留存：有序步骤 + 24 小时窗口的用户口径漏斗（含渠道下钻揭穿合计幻觉）、cohort 三角形「观察中」缺角与首访人数分母纪律。
4. 算基数与路径：HyperLogLog 高位选桶 + 22 位前导零 + 逐桶 max 合并（对比桶号取低位的实现坑），首 3 步路径 TopN 与意外路径洞察。
5. 闭环运营：漏斗异常分级（查埋点先行）、聚合表与明细表对平、北极星指标配对抗指标、新功能 7 日回访 Wilson 下界判生死。

**验收清单**
- [ ] 埋点 schema 白名单校验前置，通过率有实测数字，schema 版本化策略完整。
- [ ] Session 切分确定性可复算，跨天与间隔双规则生效，弹跳会话不丢弃。
- [ ] 漏斗数用户数且窗口与顺序双口径正确，渠道下钻能揭穿合计幻觉。
- [ ] cohort 三角形缺角显示「观察中」，分母为首访人数，留存曲线平台期有解读。
- [ ] HLL 误差落在理论范围且能复现「桶号取低位」的坑，北极星指标配对抗指标与指标字典。

> 同一道题也写在 [AnalyticsCase.java](AnalyticsCase.java) 文件末尾的注释块中，无参考答案；完整笔记见 [第91章-用户行为分析与增长洞察设计.md](../../../../../../../黑马Java课程笔记/第91章-用户行为分析与增长洞察设计.md) 的「本章综合练习」一节。

## 本章关联
- 承接自：第59章 离线计算、第63章 数仓、第42章 可观测性、第69章 广告
- 铺垫：第92章 画像
- 呼应：增长贯穿画像。
