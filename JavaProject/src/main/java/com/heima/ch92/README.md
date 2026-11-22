# 用户画像与标签系统设计（com.heima.ch92）

`package com.heima.ch92`

| 编号 | 课名 | 文件 |
| --- | --- | --- |
| 92-01 | 画像全景与标签分类 | [ProfileOverview.java](ProfileOverview.java) |
| 92-02 | 标签元数据与枚举字典 | [TagMeta.java](TagMeta.java) |
| 92-03 | 用户 ID 映射与跨端统一（OneID） | [OneIdMapping.java](OneIdMapping.java) |
| 92-04 | 行为标签滚动统计（近 N 天窗口） | [BehaviorWindow.java](BehaviorWindow.java) |
| 92-05 | 兴趣标签衰减与 TF-IDF 加权 | [InterestDecay.java](InterestDecay.java) |
| 92-06 | 生命周期标签状态机 | [LifecycleState.java](LifecycleState.java) |
| 92-07 | 实时标签与状态可恢复 | [RealTimeTag.java](RealTimeTag.java) |
| 92-08 | 标签宽表与稀疏存储 | [ProfileWideTable.java](ProfileWideTable.java) |
| 92-09 | 倒排索引与人群圈选 | [InvertedIndex.java](InvertedIndex.java) |
| 92-10 | 位图与人群包压缩 | [BitmapCrowd.java](BitmapCrowd.java) |
| 92-11 | 用户画像平台实战串联 | [ProfileCase.java](ProfileCase.java) |

> 练习题在每课文件末尾的注释块中，无参考答案。

## 本章综合练习

### 综合题：高价值女性用户的精准人群包落地

**场景**

某电商平台要上线「高价值女性用户」精准投放：给「女性、近 30 天活跃、近 30 天累计消费超过 500 元、兴趣为数码或美妆」的用户打一个组合人群包，投放站内广告。数据来自埋点、订单、实名认证三套系统，且存在同一用户多端登录（手机、网页、App）的情况。

**呼应**

画像收口前序增长/观测/数仓/会员，为推荐与投放闭环。

**任务**
1. 定义标签字典：gender（枚举，白名单校验）、is_active_30d（布尔，实时）、gmv_30d_fen（数值，>=0，单位分）、interest（枚举，白名单校验），写明口径、来源、版本。
2. 用并查集把「手机、网页、App」三端 ID 归并到唯一 OneID，并处理弱关联（设备指纹）的门槛。
3. 用滚动窗口计算近 30 天活跃与近 30 天累计消费金额（金额用分存，不除零、不溢出）。
4. 用时间衰减 + TF-IDF 给兴趣标签加权，选出「数码 / 美妆」TopN。
5. 构建倒排索引，圈选「gender=女 AND is_active_30d=true AND gmv_30d_fen>=50000 AND (interest=数码 OR interest=美妆)」，输出命中人群、命中标签、人数。
6. 用位图压缩人群包，并给人群包加元信息（人群名、标签条件、人数、生成时间）。

**验收清单**
- [ ] 标签字典枚举白名单能拦截非法值（如 gender=男性、gmv_30d_fen=负数）
- [ ] OneID 归并能合并多端 ID，且弱关联低于门槛时不误并
- [ ] 滚动窗口「近 30 天」边界正确，旧天滑出窗口后统计正确
- [ ] 兴趣加权后「小众但精准」的类目能浮到 TopN
- [ ] 圈选结果人数正确，且能说出命中哪些标签、各多少人
- [ ] 位图人群包包含元信息，投放方拿到即可用、可追溯
- [ ] 全流程金额用分（long）存储，0 error 0 warning 编译通过

> 同一道题也写在 [ProfileCase.java](ProfileCase.java) 文件末尾的注释块中，无参考答案；完整笔记见 [第92章-用户画像与标签系统设计.md](../../../../../../../黑马Java课程笔记/第92章-用户画像与标签系统设计.md) 的「本章综合练习」一节。

## 本章关联
- 承接自：第91章 增长、第42章 可观测性、第63章 数仓、第89章 会员
- 铺垫：无（本章为收官章）
- 呼应：画像收口前序增长/观测/数仓/会员，为推荐与投放闭环。
