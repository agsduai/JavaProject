# 第94章 ClickHouse与列式数据库实操（毕业实操题·扩展篇）

> 配套课程：黑马程序员《2026版 AI+Java 零基础全套视频课程》（BV1TJxCzSEEZ）
> 本册覆盖第94章，1 题。
> 统一格式：**知识点注释 → 示例代码（技术示范，非本题答案） → 课后练习题（不附参考答案）**。
> 验收标准：三层裁剪有扫描量、编码选择有压缩率数据、物化视图可加性可对平、分片键三条件论证完整；没有真实中间件时用内存模拟，但要说明模拟与真实的差异。

---

## 第94章 ClickHouse与列式数据库

### 实操 94-01 行为事件列存查询平台

**知识点注释**
- 【题目要求】为第 91 章行为事件（view/click/cart/order）设计列存落地：明细表分区与主键列序选择并推演「分区→主键→granule」三层裁剪；对 event_name、city、ts、user_id 四列选择编码并算压缩率；实现日级物化视图（区分可加/非可加指标）并与明细对平；实现 user_id 与日期两种分片路由并量化广播/点射；输出五库分工说明。
- 【考核点】MergeTree 三层裁剪、编码按基数选择、物化视图可加性、分片键三条件论证
- 【易错点】拿稀疏索引当点查索引（定位不到行）；UV 当可加指标直加（跨天重复计数）；逐条 INSERT 生成 part 风暴；副本异步滞后不写报表口径
- 【提示】granule 缩小到 1024 行模拟；物化视图存「部分态」，查询用 merge 语义合并后与明细对平；分片对比输出「触碰分片 × 扫描行数 × 归并段数」三元组；导入按「万行批 + 每秒一批」算 part 生成率与合并率的账

**示例代码**（技术示范，非本题答案）
```java
// 稀疏主键索引：每 granule 记首行主键；数据按主键有序，末行主键即该格上界
record Granule(int firstDay, int fromRow, int toRow) {}

static int pruneByDay(List<Granule> gs, int qDay, int[] day) {
    int hit = 0;
    for (Granule g : gs) {
        int lastDay = day[g.toRow() - 1];
        if (g.firstDay() <= qDay && lastDay >= qDay) {
            hit++; // 区间 [firstDay, lastDay] 与查询相交的格才需要读
        }
    }
    return hit;
}

// 字典编码：低基数列值表 + 紧凑 id，往返解码必须无损
static int[] dictEncode(String[] col, Map<String, Integer> dict) {
    int[] ids = new int[col.length];
    for (int i = 0; i < col.length; i++) {
        ids[i] = dict.computeIfAbsent(col[i], k -> dict.size());
    }
    return ids;
}
```

**课后练习题**
1. 画出事件明细表的完整结构（分区键、主键列序、宽表冗余快照列），用「分区→主键→granule」三层裁剪推演「某用户全史」与「某天全站漏斗」各自的扫描量；再把主键列序反过来跑一遍，说明主键列序没有全赢、只有与查询匹配。
2. 对四列分别实现字典/RLE/Delta 编码并输出压缩率与往返校验；估算 1 亿行落盘大小，说明高基数列为什么留原始，压缩账为什么必须同时记磁盘节省与解压 CPU。
3. 挑战：画出 CDC → 攒批 → 幂等导入的端到端时序：Kafka 重放第 5~7 批时行数如何守恒、part 生成率与合并率的账怎么算、物化视图回填历史后如何与明细对平；标注每一段失败时的补偿手段与最大不一致窗口。
