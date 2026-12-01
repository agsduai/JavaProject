# MongoDB与文档数据库（com.heima.ch93）

`package com.heima.ch93`

| 编号 | 课名 | 文件 |
| --- | --- | --- |
| 93-01 | 为什么需要文档数据库 | [WhyDocumentDb.java](WhyDocumentDb.java) |
| 93-02 | 文档CRUD：insert/find/update/delete | [DocumentCrud.java](DocumentCrud.java) |
| 93-03 | 查询进阶：条件、逻辑与数组字段 | [QueryOperators.java](QueryOperators.java) |
| 93-04 | 聚合管道 Aggregation | [AggregationPipeline.java](AggregationPipeline.java) |
| 93-05 | 文档建模：嵌入 vs 引用 | [DocumentModeling.java](DocumentModeling.java) |
| 93-06 | 索引与执行计划 | [IndexAndExplain.java](IndexAndExplain.java) |
| 93-07 | 事务与写关注 | [TransactionAndWriteConcern.java](TransactionAndWriteConcern.java) |
| 93-08 | Spring Data MongoDB 分层用法 | [SpringDataMongo.java](SpringDataMongo.java) |
| 93-09 | 变更流 Change Streams 与实时同步 | [ChangeStream.java](ChangeStream.java) |
| 93-10 | 分片与副本集 | [Sharding.java](Sharding.java) |
| 93-11 | 综合案例：商品详情与评价库端到端 | [ProductReviewCase.java](ProductReviewCase.java) |

> 练习题在每课文件末尾的注释块中，无参考答案。

## 本章综合练习

### 综合题：商品详情与评价的文档库落地

**场景**

中型电商的商品库遇到瓶颈：商品字段因品类差异极大（服饰有尺码表、数码有参数表），MySQL 宽表 300 列还在长，改一次字段要排 DDL 工单；商品详情页 QPS 1 万，评价已积累 5000 万条，评价深翻页 越翻越慢。要求给出 MongoDB 落地方案：建模、索引、读写路径、与 MySQL/Redis 的分工、变更同步 与分片键论证，并用验证数据支撑每个决策。

**呼应**

文档库补齐课程最后一块存储版图：交易归 MySQL、热点归 Redis、检索归 ES、半结构化整对象归 MongoDB。

**任务**
1. 建模：用「嵌入 vs 引用」三问（一起读吗、会无限增长吗、要按子维度查吗）决定商品/SKU/评价/参数表各放哪，画出文档结构并说明 16MB 上限与增长约束怎么影响决策。
2. 索引：为详情页查询（类目等值 + 销量排序 + 价格区间过滤）写出符合 ESR 原则的复合索引，并用 explain 的 examined/returned 比值验证索引是否有效。
3. 读写路径：详情页要一次投影读出（不二次回表）；评价列表改用 _id 游标翻页替代 skip；写出「类目均价 Top3」聚合管道并说明 $match 放最前面的原因。
4. 分工与一致性：明确 MySQL 管交易库存、MongoDB 管详情评价、Redis 管热点的边界；给出改价后「MySQL 事务提交 → 变更流通知 → 删缓存」的时序，并与 ch81 延迟双删对比优劣。
5. 容量：为 5000 万条评价选分片键，用高基数、低突变、查询常带三条件论证；预测按商品查评价与不带分片键查询各自的执行形态（点射 vs 广播）。

**验收清单**
- [ ] [ ] 每个集合的建模决策都有三问依据，每一处引用都配了对应索引说明。
- [ ] [ ] 详情页读取只需一次文档查询，explain 的 examined/returned 接近 1:1。
- [ ] [ ] 评价深翻页不再用 skip，游标翻页可复现且每页条数稳定。
- [ ] [ ] 多文档事务只出现在确需跨文档一致的场景，其余全部用单文档原子性覆盖。
- [ ] [ ] 分片键论证覆盖高基数、低突变、查询常带三点，并量化了广播查询的代价。
- [ ] [ ] 改价链路时序图完整：MySQL 先落库、变更流后删缓存，缓存 miss 回源读到新价格。

> 同一道题也写在 [ProductReviewCase.java](ProductReviewCase.java) 文件末尾的注释块中，无参考答案；完整笔记见 [第93章-MongoDB与文档数据库.md](../../../../../../../黑马Java课程笔记/第93章-MongoDB与文档数据库.md) 的「本章综合练习」一节。

## 本章关联
- 承接自：第20章 MySQL、第21章 JDBC、第25章 Redis、第38章 ES、第39章 分库分表、第77章 数据库内核
- 铺垫：无（本章为收官章）
- 呼应：文档库补齐课程最后一块存储版图：交易归 MySQL、热点归 Redis、检索归 ES、半结构化整对象归 MongoDB。
