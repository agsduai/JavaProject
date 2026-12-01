/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：93-02
 * 课名：文档CRUD：insert/find/update/delete
 * ------------------------------------------------------------
 * 知识点：
 *   - **insertOne / insertMany**：不指定 `_id` 自动生成；`_id` 唯一，重复插入报 DuplicateKeyError——主键约束与 MySQL 一样存在。
 *   - **find 三件套**：`sort`（排序）、`limit`（限量）、`skip`（跳过）对应 SQL 的 ORDER BY / LIMIT / OFFSET；**skip 深翻页是性能坑**（越翻越慢，39 章深分页同款问题，游标方案见 93-11）。
 *   - **投影（projection）**：`find(filter, {"title": 1, "price": 1})` 只取需要的字段，省网络与内存；`_id` 默认总是返回，不要时要显式置 0。
 *   - **updateOne / updateMany**：`$set` 部分更新——**可以顺手新增字段而不改任何表结构**，这是文档模型的独有便利；`$inc` 原子自增（库存/计数器常用）。
 *   - **replaceOne vs updateOne**：replaceOne 是整文档替换（漏传字段=数据丢失），updateOne 配 $set 是部分更新——**业务代码里 99% 该用后者**。
 *   - **deleteOne / deleteMany**：没有 undo，删除前先 find 预览命中数量；`countDocuments`（精确）与 `estimatedDocumentCount`（走元数据，近似）按场景选。
 *   - 易错点：忘了投影导致大文档全量传输；把 updateOne 写成 replaceOne 把文档改残；skip 翻到第 1000 页还想快；删除集合/库操作在审批流之外执行。
 * ============================================================
 */

package com.heima.ch93;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DocumentCrud {
    /** 迷你文档库：一个集合就是一个 List，_id -> 位置用 Map 加速 */
    static class MiniCollection {
        final String name;
        final List<Map<String, Object>> docs = new ArrayList<>();
        final Map<String, Integer> idIndex = new LinkedHashMap<>();
        int seq = 1;

        MiniCollection(String name) {
            this.name = name;
        }

        String insertOne(Map<String, Object> doc) {
            String id = doc.containsKey("_id") ? (String) doc.get("_id") : "id-" + seq++;
            if (idIndex.containsKey(id)) {
                throw new IllegalStateException("DuplicateKey: _id=" + id);
            }
            doc.put("_id", id);
            idIndex.put(id, docs.size());
            docs.add(doc);
            return id;
        }

        List<Map<String, Object>> find(Map<String, Object> filter, String[] projection) {
            List<Map<String, Object>> out = new ArrayList<>();
            for (Map<String, Object> d : docs) {
                if (match(d, filter)) {
                    if (projection == null) {
                        out.add(d);
                    } else {
                        Map<String, Object> p = new LinkedHashMap<>();
                        for (String key : projection) {
                            if (d.containsKey(key)) {
                                p.put(key, d.get(key));
                            }
                        }
                        p.put("_id", d.get("_id")); // _id 默认总是返回
                        out.add(p);
                    }
                }
            }
            return out;
        }

        int updateOne(String id, String setField, Object value) {
            Integer pos = idIndex.get(id);
            if (pos == null) {
                return 0;
            }
            docs.get(pos).put(setField, value); // $set：顺手新增字段也行
            return 1;
        }

        int deleteMany(Map<String, Object> filter) {
            int before = docs.size();
            docs.removeIf(d -> match(d, filter));
            idIndex.clear();
            for (int i = 0; i < docs.size(); i++) {
                idIndex.put((String) docs.get(i).get("_id"), i);
            }
            return before - docs.size();
        }

        static boolean match(Map<String, Object> d, Map<String, Object> f) {
            for (Map.Entry<String, Object> e : f.entrySet()) {
                if (!e.getValue().equals(d.get(e.getKey()))) {
                    return false;
                }
            }
            return true;
        }
    }

    public static void main(String[] args) {
        MiniCollection goods = new MiniCollection("goods");
        String a = goods.insertOne(new LinkedHashMap<>(Map.of("title", "手机 X1", "category", "数码", "price", 4999, "stock", 100)));
        goods.insertOne(new LinkedHashMap<>(Map.of("title", "耳机 P2", "category", "数码", "price", 399, "stock", 500)));
        goods.insertOne(new LinkedHashMap<>(Map.of("title", "棉麻衬衫", "category", "服饰", "price", 199, "stock", 300)));
        System.out.println("insert 完成，集合大小=" + goods.docs.size());

        try {
            goods.insertOne(new LinkedHashMap<>(Map.of("_id", a)));
        } catch (IllegalStateException e) {
            System.out.println("重复 _id -> " + e.getMessage());
        }

        // 投影查询：只取 title/price，_id 默认带出
        System.out.println("投影查询 category=数码 -> " + goods.find(
                Map.of("category", "数码"), new String[]{"title", "price"}));

        // $set：给服饰文档顺手加一个新字段，无需任何 DDL
        int n = goods.updateOne(goods.find(Map.of("category", "服饰"), null).getFirst().get("_id").toString(), "season", "2026春");
        System.out.println("$set 新增字段 season，matched=" + n + " -> "
                + goods.find(Map.of("category", "服饰"), new String[]{"title", "season"}));

        // 删除前先 count 预览
        long hit = goods.find(Map.of("category", "服饰"), null).size();
        int deleted = goods.deleteMany(Map.of("category", "服饰"));
        System.out.println("deleteMany 预览命中=" + hit + "，实际删除=" + deleted
                + "，剩余=" + goods.docs.size());
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给 MiniCollection 增加 updateMany(filter, field, delta) 实现 $inc 语义：对 stock 做原子减库存，返回实际修改条数，并用并发两线程各扣 10 件验证不超卖（第 17 章 synchronized）。
 * 2. 实现 sort + limit + skip 链式分页 find(filter, sortField, desc, limit, skip)，对 1 万条模拟数据做第 1 页与第 999 页的耗时对比，说明深分页问题。
 * 3. 思考题：replaceOne 漏传字段会发生什么？设计一条团队规范（或封装一层 DAO）从机制上禁止误用。
 * ============================================================
 */

