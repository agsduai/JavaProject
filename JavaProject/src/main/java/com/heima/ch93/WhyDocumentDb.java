/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：93-01
 * 课名：为什么需要文档数据库
 * ------------------------------------------------------------
 * 知识点：
 *   - **关系模型的痛点**：商品详情这类「字段多且因品类而异」的数据，在 MySQL 里要么宽表几百列、要么 EAV 拆行，**改一次字段要排队 DDL**（93-11 案例的现实起点）。
 *   - **文档模型**：一条数据 = 一个 JSON/BSON 文档，字段随意、嵌套自然、**整对象一次读出**；但「无模式（schema-flexible）≠ 无设计」——建模纪律前移到「文档怎么组织」（93-05）。
 *   - **MongoDB 的定位**：介于 MySQL（强关系、强事务）与 Redis（纯内存 KV）之间——**有索引、有聚合、有持久化的文档库**；选位口诀：交易用 MySQL、热点用 Redis、检索用 ES、**半结构化整对象读写用 MongoDB**。
 *   - **BSON 与 _id**：BSON 是二进制 JSON，多出日期/32 位整数/二进制等类型；主键 `_id` 缺省是 ObjectId，**内嵌时间戳所以天然粗略有序**（93-11 评价游标翻页要用它）。
 *   - **适用信号**：字段因品类而异、读多写少、整对象读写、Schema 频繁演进；**不适用**：多表强事务、复杂多表 JOIN、强一致的报表口径（这些留给 20/63/77 章）。
 *   - 与已学章节的呼应：ch20 学过「建表与数据类型」，本章先问「为什么有些数据不适合建表」；ch39 讲海量数据分库分表，93-10 会给出另一条路；ch87 评价体系里的存储选型也在这里落地。
 *   - 易错点：把「无模式」滥用成「想到什么存什么」；用拆表思维把一个文档拆成八个小集合再手动 JOIN；什么都塞一个文档顶到 16MB 上限。
 *   - 关联：承接第20章 MySQL、第21章 JDBC、第25章 Redis、第38章 ES、第39章 分库分表、第77章 数据库内核；为无（本章为收官章）铺路。
 * ============================================================
 */

package com.heima.ch93;

// ==================== 示例代码 ====================

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

public class WhyDocumentDb {
    /** 文档 = 嵌套 Map（模拟 BSON）；两条不同品类商品的字段完全不同 */
    static Map<String, Object> doc(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    /** 模拟 ObjectId：时间戳 + 随机数，天然粗略有序 */
    static String objectId() {
        long ts = Instant.now().getEpochSecond();
        int rand = (int) (Math.random() * 0xFFFFFF);
        return String.format("%08x%016x", ts, rand);
    }

    public static void main(String[] args) {
        // 1) 同一个集合里，两条文档结构可以完全不同——这是文档库的核心自由
        Map<String, Object> phone = doc(
                "_id", objectId(),
                "category", "数码", "title", "手机 X1", "price", 4999,
                "params", doc("screen", "6.7寸", "battery", "5000mAh", "weight_g", 193));
        Map<String, Object> shirt = doc(
                "_id", objectId(),
                "category", "服饰", "title", "棉麻衬衫", "price", 199,
                "sizes", new String[]{"S", "M", "L"},
                "color", "米白");

        System.out.println("【文档模型：一条数据一个文档，字段因品类而异】");
        phone.forEach((k, v) -> System.out.println("  数码: " + k + " = " + v));
        shirt.forEach((k, v) -> System.out.println("  服饰: " + k + " = " + v));

        // 2) 对比 MySQL 宽表：所有品类共享一张表，不用的列全是 NULL
        System.out.println();
        System.out.println("【MySQL 宽表 vs 文档】");
        System.out.printf("  宽表列数：数码用 %d 列，服饰用 %d 列，表却有 %d 列（其余全 NULL）%n",
                6, 5, 11);
        System.out.println("  文档：各存各的字段，读取时一次整对象带出，无 NULL 补齐");

        // 3) 选位对比表
        System.out.println();
        System.out.println("【四类存储的分工】");
        Map<String, String> roles = new LinkedHashMap<>();
        roles.put("MySQL", "交易/库存/账务：强事务、强关系（20/51 章）");
        roles.put("Redis", "热点缓存/计数器：纯内存、TTL（25/81 章）");
        roles.put("Elasticsearch", "全文检索/聚合分析：倒排索引（38 章）");
        roles.put("MongoDB", "商品详情/评价/用户档案：半结构化、整对象读写");
        roles.forEach((k, v) -> System.out.printf("  %-14s %s%n", k, v));

        // 4) 什么不该进来
        System.out.println();
        System.out.println("【不该选文档库的信号】多表强事务、复杂 JOIN、强一致报表口径"
                + " -> 仍交给 MySQL（20/77 章）");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 为你业务里一张「列多且经常 NULL」的表，按本章口诀判断是否适合迁到文档库，列出迁移后文档结构与保留在 MySQL 的部分。
 * 2. 实现一个简化 ObjectId 生成器：时间戳（秒）+ 机器号 + 自增序列，要求同秒内生成的 _id 有序且不重复，并说明它为什么适合做游标翻页（93-11）。
 * 3. 思考题：订单主表与订单明细为什么不适合合并成一个巨型文档？从 16MB 上限与「明细无限增长」两个角度分析。
 * ============================================================
 */

