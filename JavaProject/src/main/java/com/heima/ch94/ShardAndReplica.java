/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：94-08
 * 课名：分片、副本与分布式表
 * ------------------------------------------------------------
 * 知识点：
 *   - **两层结构**：每台节点是**本地表**（MergeTree 真存数据）；集群层建 **Distributed 表**做路由与归并（本身不存数据）——查分布式表 = 分发到各分片 + 各自本地执行 + 结果归并（39 章分库分表中间件同思想）。
 *   - **分片键三条件**（93 章 MongoDB 同款论证）：高基数（能散开）、低突变（不重搬）、查询常带（能点射）——行为事件按 `cityHash64(user_id)` 分片，同一用户钉在同一分片，用户级分析零广播；按 day 分片写入均匀但用户查询必广播。
 *   - **广播代价账**：不带分片键的查询 = 每个分片全扫 + 结果归并——N 分片 × 全表行数就是网络与 CPU 的乘数；**点射**只动 1/N 的盘与内存。两个形态的代价表要算给业务听。
 *   - **副本是异步的**：复制经 ZooKeeper 协调、异步回放（45 章 Raft/ZAB 呼应）——副本可查但**可能落后**；分工：导入走主、分析查询打副本，报表脚注写「延迟 ≤ N 秒」。
 *   - **容量先算再分**：1 亿行 × 压缩后每行 ~20B ≈ 2GB——分片不是为快而分，是单机盘、内存、单次扫描时间到顶才分（39 章「单表数据量的代价」判断链）；分片数要让单片也能独立扛住典型查询。
 *   - 易错点：直接对 Distributed 表 INSERT（数据随机散落、丢掉分片键裁剪）；分片数拍脑袋（每片也要能独立扛全扫）；把异步副本当强一致（读到旧数据还报 bug）。
 * ============================================================
 */

package com.heima.ch94;

// ==================== 示例代码 ====================

import java.util.concurrent.ThreadLocalRandom;

public class ShardAndReplica {
    static final int SHARDS = 3;
    static int[] evDay, evUser;
    static int rows;

    /** cityHash64 思路的稳定哈希（固定乘子，无随机种子） */
    static int shardByUser(int user) {
        long h = (user * 0x9E3779B97F4A7C15L) >>> 40;
        return (int) (h % SHARDS);
    }

    static int shardByDay(int day) {
        return day % SHARDS;
    }

    /** 查询形态记账：触碰分片数、扫描行数、结果归并段数 */
    static void run(String name, boolean[] shardHit, int scanned) {
        int touched = 0;
        for (boolean b : shardHit) {
            if (b) {
                touched++;
            }
        }
        System.out.printf("  %-24s 触碰分片 %d/%d，扫描 %6d 行，结果归并 %d 段%n",
                name, touched, SHARDS, scanned, touched);
    }

    public static void main(String[] args) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        int total = 150_000, users = 3000, days = 7;
        evDay = new int[total];
        evUser = new int[total];
        for (int i = 0; i < total; i++) {
            evDay[i] = rnd.nextInt(days);
            evUser[i] = rnd.nextInt(users);
        }

        System.out.println("【分片键对照：查询「user=1234 全史」】");
        int scanUserShard = 0;
        boolean[] hitA = new boolean[SHARDS];
        int targetShard = shardByUser(1234);
        for (int i = 0; i < total; i++) {
            if (shardByUser(evUser[i]) == targetShard) {
                scanUserShard++;
            }
        }
        hitA[targetShard] = true;
        run("user_id 分片(点射)", hitA, scanUserShard);
        run("day 分片(广播)", new boolean[]{true, true, true}, total);

        System.out.println("【分片键对照：查询「day=3 全站 GMV」】");
        int scanDayShard = 0;
        boolean[] hitB = new boolean[SHARDS];
        int dayShard = 3 % SHARDS;
        for (int i = 0; i < total; i++) {
            if (evDay[i] % SHARDS == dayShard) {
                scanDayShard++;
            }
        }
        hitB[dayShard] = true;
        run("day 分片(同片含 3 天)", hitB, scanDayShard);
        run("user_id 分片(广播)", new boolean[]{true, true, true}, total);
        System.out.println("  注：day%3 分片粒度粗——查 day=3 必连带同片的 day=0/6，分片键粒度也是设计的一部分");
        System.out.println("  结论：两种键没有全赢——用户画像要 user 键点射，天级大屏靠物化视图兜住广播（94-06）。");

        System.out.println("【异步副本：读到旧数据不是 bug】");
        int[] primary = new int[users]; // 分片 0 本地表的用户事件计数
        int[] replica = new int[users];
        int batch = 10_000;
        int probe = -1, probeCnt = 0;
        for (int i = 0; i < batch; i++) {
            int u = evUser[i];
            primary[u]++; // 主表写入
            if (primary[u] > probeCnt) {
                probeCnt = primary[u];
                probe = u; // 取本批出现最多的用户做演示（鸽笼原理保证 >= 4 次）
            }
        }
        System.out.println("  本批 " + batch + " 条写入主表，user=" + probe + " 计数=" + primary[probe]
                + "，副本此刻读=" + replica[probe] + "（复制尚未回放）");
        System.arraycopy(primary, 0, replica, 0, users); // 异步复制回放
        System.out.println("  回放后副本=" + replica[probe] + " -> 最终一致，报表脚注须写「延迟 ≤ N 秒」");

        System.out.println("【容量账】1 亿行 x 压缩后 ~20B = 2GB：单片够就别分；");
        System.out.println("  分片是为了「单次扫描时间/单机内存」到顶后的水平扩展，不是默认选项。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把取模分片换成一致性哈希环（39-06），模拟 3 分片扩到 4 分片的数据迁移量：取模法要搬多少行、一致性哈希只搬多少行，写成对照表。
 * 2. 写一个「广播 vs 点射」代价估算函数：输入分片数 N、总行数 R、选择率 s，输出两种形态的扫描行数与归并字节；用 5 组参数验证并给出「何时值得加二级聚合」的判断。
 * 3. 思考题：为什么实时大屏能接受 day 分片的广播、而画像圈选必须 user 分片点射？从查询频率 × 单次代价的乘积角度反推两种负载的分片键选择。
 * ============================================================
 */

