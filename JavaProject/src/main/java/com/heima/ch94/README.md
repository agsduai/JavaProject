# ClickHouse与列式数据库（com.heima.ch94）

`package com.heima.ch94`

| 编号 | 课名 | 文件 |
| --- | --- | --- |
| 94-01 | 为什么需要列式数据库 | [WhyColumnar.java](WhyColumnar.java) |
| 94-02 | 列式布局、列裁剪与块遍历 | [ColumnarLayout.java](ColumnarLayout.java) |
| 94-03 | 压缩编码三件套：字典、RLE、Delta | [CompressionCodes.java](CompressionCodes.java) |
| 94-04 | MergeTree：分区、主键与稀疏索引 | [MergeTreeSparseIndex.java](MergeTreeSparseIndex.java) |
| 94-05 | 向量化执行与聚合 | [VectorizedAggregation.java](VectorizedAggregation.java) |
| 94-06 | 物化视图与预聚合 | [MaterializedView.java](MaterializedView.java) |
| 94-07 | JOIN 与维度建模落地 | [DimensionJoin.java](DimensionJoin.java) |
| 94-08 | 分片、副本与分布式表 | [ShardAndReplica.java](ShardAndReplica.java) |
| 94-09 | 变更与删除：Replacing/Collapsing 合并树 | [ReplacingCollapsing.java](ReplacingCollapsing.java) |
| 94-10 | 批量导入与 CDC 数据链路 | [IngestionBatching.java](IngestionBatching.java) |
| 94-11 | 综合案例：行为分析查询平台端到端 | [AnalyticsPlatformCase.java](AnalyticsPlatformCase.java) |

> 练习题在每课文件末尾的注释块中，无参考答案。

## 本章综合练习

### 综合题：行为分析查询平台的列式落地

**场景**

承接第 91 章的行为事件与第 93 章的存储分工之后，公司存储版图还差分析侧：浏览/点击/加购/下单四层事件已积累 1 亿条，MySQL 跑一次全量漏斗要 40 秒，经营大屏要求亚秒级，画像圈选要求点射不广播，导入链路要求可对账、可断点重跑。要求给出 ClickHouse 落地方案：建模、编码、预聚合、导入与分片架构，并用验证数据支撑每个决策。

**呼应**

列存引擎补齐分析侧存储版图：交易归 MySQL、热点归 Redis、检索归 ES、半结构化归 MongoDB、大范围聚合归 ClickHouse。

**任务**
1. 建模：设计事件明细表的分区（按天）与主键（(date, user_id) 或 (user_id, date)），对「某用户全史」与「某天全站漏斗」两个典型查询分别推演「分区→主键→granule」三层裁剪的扫描量，并说明宽表冗余 city/category 快照列的依据（94-04/94-07）。
2. 编码：对 event_name（低基数）、city（中基数）、ts（时间）、user_id（高基数）四列分别选择字典/RLE/Delta/不压缩，估算 1 亿行的压缩后大小与解压代价，说明压缩账要同时记磁盘节省与 CPU 成本（94-03）。
3. 加速：设计日级物化视图（GMV、订单数、UV），写清可加指标（sum/count）与非可加指标（uniq）的处理差异，并给出「历史回填 + 对平校验」的完整步骤（94-06）。
4. 链路：画出 CDC → 攒批 → 幂等导入的时序，算 part 生成率与合并率的账，说明「万行批 + 每秒一批」如何避免 too many parts，断点重跑如何保证行数守恒（94-10）。
5. 架构：给出五库分工图（MySQL/Redis/ES/MongoDB/ClickHouse）与分片键论证（user_id vs 日期按高基数、低突变、查询常带三条件打分），量化广播与点射两种形态的扫描/网络代价，并在报表脚注写明副本滞后口径（94-08）。

**验收清单**
- [ ] 每个建模决策都能用「分区→主键→granule」三层裁剪算出扫描量，而不是凭感觉说快。
- [ ] 四列编码选择附基数与压缩率数据，压缩账里同时出现磁盘节省与解压 CPU。
- [ ] 物化视图区分可加/非可加指标，UV 走 uniqState/uniqMerge 且误差在理论范围，历史回填后与明细对平。
- [ ] 导入链路有幂等键与断点续传设计，part 账（生成率 vs 合并率）有数字，重跑后行数守恒。
- [ ] 分片键三条件论证完整，广播与点射两种形态的扫描/网络代价都量化。
- [ ] 五库分工图完整，且每个库都写清「不做什么」（ClickHouse 不做行级改写与事务）。

> 同一道题也写在 [AnalyticsPlatformCase.java](AnalyticsPlatformCase.java) 文件末尾的注释块中，无参考答案；完整笔记见 [第94章-ClickHouse与列式数据库.md](../../../../../../../黑马Java课程笔记/第94章-ClickHouse与列式数据库.md) 的「本章综合练习」一节。

## 本章关联
- 承接自：第20章 MySQL、第39章 分库分表、第42章 可观测性、第43章 实时计算、第46章 湖仓一体、第63章 维度建模、第91章 行为分析
- 铺垫：无（本章为收官章）
- 呼应：列存引擎补齐分析侧存储版图：交易归 MySQL、热点归 Redis、检索归 ES、半结构化归 MongoDB、大范围聚合归 ClickHouse。
