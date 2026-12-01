/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：94-04
 * 课名：MergeTree：分区、主键与稀疏索引
 * ------------------------------------------------------------
 * 知识点：
 *   - **MergeTree 三件事**：数据按主键**排序**后按列写盘、切成 granule（真实引擎 8192 行/格）、后台持续把小 part 合并成大 part——分段排序存储 + 后台合并（62 章 Kafka 段日志、77 章 WAL 同一思想家族）。
 *   - **稀疏主键索引**：每 granule 只记一条首行主键（+末行），百万行索引只有几百条、**常驻内存**；代价是只能定位到 granule，找不到精确行——「粗定位 + 顺序扫」换体积，与 B+ 树每行寻址（77 章）是两个物种。
 *   - **三层裁剪漏斗**：查询先做**分区裁剪**（整月整目录跳过），再做**主键 granule 裁剪**（主键区间不相交的格跳过），最后才顺序扫描命中的格——扫描量由漏斗决定，不是由数据量决定。
 *   - **主键列序 = 查询列序**：主键 `(date, user)` 对「某天全站」裁剪极好、对「某用户全史」几乎无效；换成 `(user, date)` 反过来——与 20 章联合索引最左前缀同思想，但这里赌的是**整段扫描**的形状。
 *   - **主键要排序后建**：数据写入时按主键排序是 MergeTree 的隐含步骤，`ORDER BY` 键选「查询最常过滤的列」，不是「唯一 id」（雪花 id 当主键只会让数据按写入序堆放，裁剪等于零）。
 *   - 易错点：主键放低基数列在前（一格几千行全是同一个值，裁剪无力）；拿稀疏索引当点查索引用（定位不到行）；分区过细导致 part 数爆炸（94-10 批量导入再算这笔账）。
 * ============================================================
 */

package com.heima.ch94;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.List;

public class MergeTreeSparseIndex {
    record Pk(int day, int user) implements Comparable<Pk> {
        public int compareTo(Pk o) {
            if (day != o.day) {
                return Integer.compare(day, o.day);
            }
            return Integer.compare(user, o.user);
        }
    }

    /** 一个 granule：主键区间 [first, last] + 数据行号区间 */
    record Granule(Pk first, Pk last, int fromRow, int toRow) {
    }

    static final int GRANULE_ROWS = 1024; // 真实引擎为 8192，示例缩小便于打印

    static int[] day, user;
    static Pk[] pk;

    /** 排序 + 切 granule + 建稀疏索引 */
    static List<Granule> buildGranules(int rows) {
        // 已按 (day, user) 有序生成，模拟 MergeTree 写入时排序
        pk = new Pk[rows];
        for (int i = 0; i < rows; i++) {
            pk[i] = new Pk(day[i], user[i]);
        }
        List<Granule> list = new ArrayList<>();
        for (int from = 0; from < rows; from += GRANULE_ROWS) {
            int to = Math.min(rows, from + GRANULE_ROWS);
            list.add(new Granule(pk[from], pk[to - 1], from, to));
        }
        return list;
    }

    /** 查询 1：某天全站（day 谓词）——主键前缀命中，裁剪强 */
    static int pruneByDay(List<Granule> gs, int qDay) {
        int hit = 0;
        for (Granule g : gs) {
            if (g.first().day() <= qDay && g.last().day() >= qDay) {
                hit++;
            }
        }
        return hit;
    }

    /** 查询 2：某用户全史（user 谓词）——主键第二列，区间裁剪失效 */
    static int pruneByUser(List<Granule> gs, int qUser) {
        // 排序键是 (day, user)，同一 user 散布在每天的 granule 里：
        // 只能用块级 user 范围粗判（这里演示「第二列裁剪弱」的本相）
        int hit = 0;
        for (Granule g : gs) {
            if (g.first().user() == qUser || g.last().user() == qUser) {
                hit++;
            }
        }
        return hit;
    }

    public static void main(String[] args) {
        int rows = 0;
        int days = 30, usersPerDay = 400;
        int[] d = new int[1 << 20];
        int[] u = new int[1 << 20];
        for (int day0 = 0; day0 < days; day0++) {
            for (int i = 0; i < usersPerDay; i++) {
                d[rows] = day0;
                u[rows] = (i * 13 + day0 * 7) % 500;
                rows++;
            }
        }
        day = java.util.Arrays.copyOf(d, rows);
        user = java.util.Arrays.copyOf(u, rows);

        List<Granule> gs = buildGranules(rows);
        System.out.println("【建表】" + rows + " 行，主键 (day, user)，granule="
                + GRANULE_ROWS + " 行，共 " + gs.size() + " 格");
        System.out.println("  稀疏索引条目=" + gs.size() + "（B+ 树同数据约需 " + rows
                + " 条叶子项），索引体积比≈1:" + (GRANULE_ROWS));

        System.out.println("【三层裁剪：查询 day=15 全站】");
        System.out.println("  1) 分区裁剪：按月分区 -> 30 天数据两个月，day=15 命中 1 个分区");
        int hitDay = pruneByDay(gs, 15);
        System.out.println("  2) 主键裁剪：day 前缀区间命中 granule=" + hitDay + "/" + gs.size()
                + "（只扫 " + String.format("%.1f%%", 100.0 * hitDay / gs.size()) + "）");
        System.out.println("  3) 顺序扫描：命中格内按列读，聚合输出");

        System.out.println("【同一主键下：查询 user=107 全史】");
        int hitUser = 0;
        for (Granule g : gs) {
            boolean in = false;
            for (int i = g.fromRow(); i < g.toRow(); i++) {
                if (user[i] == 107) {
                    in = true;
                    break;
                }
            }
            if (in) {
                hitUser++;
            }
        }
        System.out.println("  区间裁剪几乎失效（user 是第二列），全表 30 天每格都可能有它");
        System.out.println("  实测含 user=107 的 granule=" + hitUser + "/" + gs.size()
                + " ——必须扫 " + String.format("%.1f%%", 100.0 * hitUser / gs.size()));

        System.out.println("【换主键 (user, day) 重建后再跑】");
        // 重排数据模拟换主键
        List<int[]> pairList = new ArrayList<>();
        for (int i = 0; i < rows; i++) {
            pairList.add(new int[]{user[i], day[i]});
        }
        pairList.sort((a, b) -> a[0] != b[0] ? Integer.compare(a[0], b[0])
                : Integer.compare(a[1], b[1]));
        Pk[] pk2 = new Pk[rows];
        for (int i = 0; i < rows; i++) {
            pk2[i] = new Pk(pairList.get(i)[1], pairList.get(i)[0]);
        }
        List<Granule> gs2 = new ArrayList<>();
        for (int from = 0; from < rows; from += GRANULE_ROWS) {
            int to = Math.min(rows, from + GRANULE_ROWS);
            gs2.add(new Granule(pk2[from], pk2[to - 1], from, to));
        }
        int hitUser2;
        int gFirst, gLast;
        {
            // 数据已按 user 升序：二分定位 user=107 的首尾行号，换算成 granule 区间
            int l = 0, r = rows - 1;
            while (l <= r) {
                int m = (l + r) >>> 1;
                if (pairList.get(m)[0] < 107) {
                    l = m + 1;
                } else {
                    r = m - 1;
                }
            }
            int firstIdx = l;
            l = 0;
            r = rows - 1;
            while (l <= r) {
                int m = (l + r) >>> 1;
                if (pairList.get(m)[0] <= 107) {
                    l = m + 1;
                } else {
                    r = m - 1;
                }
            }
            int lastIdx = l - 1;
            gFirst = firstIdx / GRANULE_ROWS;
            gLast = lastIdx / GRANULE_ROWS;
            hitUser2 = gLast - gFirst + 1;
            System.out.println("  user=107 共 " + (lastIdx - firstIdx + 1) + " 行，落在 granule ["
                    + gFirst + "," + gLast + "]，命中=" + hitUser2 + "/" + gs2.size()
                    + "（扫 " + String.format("%.1f%%", 100.0 * hitUser2 / gs2.size()) + "）");
        }
        System.out.println("  但 day=15 全站查询现在反过来要扫全表 —— 主键列序没有全赢，只有匹配");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把 user=107 的查询改成「先按分区裁剪再按 (user,day) 主键裁剪」的完整漏斗，统计每层跳过的 granule 数，并给「主键列序怎么选」写一条可操作的规则。
 * 2. 实现 minmax 跳数索引：对 price 列按 granule 记 min/max，统计「price BETWEEN 50 AND 120」在随机数据与排序数据两种分布下各自跳过的比例。
 * 3. 思考题：稀疏索引 + 顺序扫为什么反而比 B+ 树更适合亿级分析查询？从「索引内存占用 × 缓存命中率 × 随机 IO」三个维度算账。
 * ============================================================
 */

