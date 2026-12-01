# 第93章 MongoDB与文档数据库实操（毕业实操题·扩展篇）

> 配套课程：黑马程序员《2026版 AI+Java 零基础全套视频课程》（BV1TJxCzSEEZ）
> 本册覆盖第93章，1 题。
> 统一格式：**知识点注释 → 示例代码（技术示范，非本题答案） → 课后练习题（不附参考答案）**。
> 验收标准：建模有三问依据、索引符合 ESR、游标翻页可复现、存储分工与时序论证完整；没有真实中间件时用内存模拟，但要说明模拟与真实的差异。

---

## 第93章 MongoDB与文档数据库

### 实操 93-01 商品详情文档建模与游标评价

**知识点注释**
- 【题目要求】为异构品类商品设计文档结构：用「嵌入摘要 + 引用全量」混合建模商品与评价；实现评价按 _id 游标翻页（禁止 skip 深翻）；输出 MySQL/MongoDB/Redis/ES 四库分工说明。
- 【考核点】嵌入 vs 引用三问、文档结构设计、游标分页、存储选型论证
- 【易错点】把评价全量嵌进商品文档（16MB 上限 + 读放大）；用 skip 翻深页越翻越慢；不说明引用字段为什么必须配索引
- 【提示】商品文档嵌最新 3 条评价摘要，评价独立集合存 product_id；翻页用上一页最后一条 _id 作游标；product_id+_id 建复合索引（ESR）

**示例代码**（技术示范，非本题答案）
```java
// 商品文档：异构参数自由扩展，评价只嵌摘要
Map<String, Object> productDoc() {
    Map<String, Object> p = new LinkedHashMap<>();
    p.put("_id", "g1");
    p.put("category", "数码");
    p.put("params", Map.of("screen", "6.7寸", "battery", "5000mAh")); // 服饰文档这里放尺码表
    p.put("review_summary", Map.of("count", 102_400, "avg", 4.3));
    return p;
}

// 评价集合：product_id + _id 游标翻页，_id 天然粗略有序
static List<Map<String, Object>> page(List<Map<String, Object>> reviews,
                                      String productId, String cursor, int size) {
    List<Map<String, Object>> out = new ArrayList<>();
    for (Map<String, Object> r : reviews) {
        if (!productId.equals(r.get("product_id"))) {
            continue;
        }
        if (cursor != null && ((String) r.get("_id")).compareTo(cursor) <= 0) {
            continue;
        }
        out.add(r);
        if (out.size() == size) {
            break;
        }
    }
    return out;
}
```

**课后练习题**
1. 画出服饰与数码两个品类的完整文档结构，并用「嵌入 vs 引用三问」逐条论证：参数表、SKU、评价、评价摘要分别放哪；估算评价涨到 100 万条时全量嵌入方案的文档大小风险。
2. 为评价查询写出 ESR 复合索引，模拟 explain 输出 examined/returned 检视比；再对比 skip(100000) 与游标两种翻页在第 1 万页时的扫描量。
3. 挑战：画出「改价」端到端时序：MySQL 事务提交 → MongoDB 变更流 → 删 Redis 缓存 → ES 副本更新，标注每一段失败时的补偿手段与最大不一致窗口。
