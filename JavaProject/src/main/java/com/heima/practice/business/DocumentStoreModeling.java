/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 93-01
 * 课名：商品详情文档建模与游标评价
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】为异构品类商品设计文档结构：用「嵌入摘要 + 引用全量」混合建模商品与评价；实现评价按 _id 游标翻页（禁止 skip 深翻）；输出 MySQL/MongoDB/Redis/ES 四库分工说明。
 *   - 【考核点】嵌入 vs 引用三问、文档结构设计、游标分页、存储选型论证
 *   - 【易错点】把评价全量嵌进商品文档（16MB 上限 + 读放大）；用 skip 翻深页越翻越慢；不说明引用字段为什么必须配索引
 *   - 【提示】商品文档嵌最新 3 条评价摘要，评价独立集合存 product_id；翻页用上一页最后一条 _id 作游标；product_id+_id 建复合索引（ESR）
 * ============================================================
 */

package com.heima.practice.business;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 技术示范（非本题答案）：混合建模与 _id 游标翻页的最小实现
public class DocumentStoreModeling {
    /** 商品文档：异构参数自由扩展，评价只嵌摘要 */
    static Map<String, Object> productDoc() {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("_id", "g1");
        p.put("category", "数码");
        p.put("params", Map.of("screen", "6.7寸", "battery", "5000mAh")); // 服饰文档这里放尺码表
        p.put("review_summary", Map.of("count", 102_400, "avg", 4.3));
        return p;
    }

    /** 评价集合：product_id + _id 游标翻页，_id 天然粗略有序 */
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

    public static void main(String[] args) {
        List<Map<String, Object>> reviews = new ArrayList<>();
        for (int i = 1; i <= 23; i++) {
            reviews.add(Map.of("_id", String.format("r%03d", i),
                    "product_id", "g1", "stars", i % 5 + 1));
        }
        String cursor = null;
        for (int pageNo = 1; pageNo <= 3; pageNo++) {
            List<Map<String, Object>> rows = page(reviews, "g1", cursor, 10);
            if (rows.isEmpty()) {
                System.out.println("第" + pageNo + "页结束");
                break;
            }
            cursor = (String) rows.getLast().get("_id");
            System.out.printf("第%d页 %s~%s，下一页游标=%s%n",
                    pageNo, rows.getFirst().get("_id"), cursor, cursor);
        }
        System.out.println("商品文档（无全量评价）=" + productDoc());
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 画出服饰与数码两个品类的完整文档结构，并用「嵌入 vs 引用三问」逐条论证：参数表、SKU、评价、评价摘要分别放哪；估算评价涨到 100 万条时全量嵌入方案的文档大小风险。
 * 2. 为评价查询写出 ESR 复合索引，模拟 explain 输出 examined/returned 检视比；再对比 skip(100000) 与游标两种翻页在第 1 万页时的扫描量。
 * 3. 挑战：画出「改价」端到端时序：MySQL 事务提交 → MongoDB 变更流 → 删 Redis 缓存 → ES 副本更新，标注每一段失败时的补偿手段与最大不一致窗口。
 * ============================================================
 */
