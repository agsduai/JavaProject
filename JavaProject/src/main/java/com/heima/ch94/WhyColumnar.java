/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：94-01
 * 课名：为什么需要列式数据库
 * ------------------------------------------------------------
 * 知识点：
 *   - **两种负载，两种引擎**：OLTP（交易）是「点查 + 小事务 + 高并发写」——行存一次读全一行、事务改一行加锁提交；OLAP（分析）是「大范围扫描 + 聚合 + 低并发读」——一次扫几亿行、只关心少数几列。**行存为「取一行」优化，列存为「扫一列」优化**，谁替代谁都是用错工具。
 *   - **行存的扫描读放大**：MySQL 里 `SELECT sum(price) FROM events` 必须把整行（含备注、地址等大字段）读进内存才能取到 price——20 列里 19 列白读（39 章深分页、77 章全表扫描污染 buffer pool，病根相同）。
 *   - **列存的本质**：每列单独连续存放，查 3 列只读 3 列的数据段；同一列类型一致、取值相似——**压缩率极高（94-03）、向量化计算快（94-05）**，两个红利都建立在「同列聚堆」这个布局上。
 *   - **ClickHouse 的定位**：OLAP 列式分析引擎——单表亿级扫描聚合亚秒级；**不做行级 UPDATE/DELETE（94-09）、不支持事务**。五库分工口诀接着 93 章往下背：交易 MySQL、热点 Redis、检索 ES、半结构化 MongoDB、**大范围聚合 ClickHouse**。
 *   - **典型场景**：行为分析大屏（91 章漏斗/留存要在亿级事件上算）、经营报表与导出（76 章）、维度建模的落地引擎（63 章）、画像宽表批量圈数（92 章）、可观测性指标查询（42 章）。
 *   - **不适用信号**：要行级改单、要强事务、要毫秒点查（回 20/77 章）；数据百万行以内、列不宽（MySQL 加索引就够，不为「新」上列存）。
 *   - 与已学章节的呼应：ch20 学过 B+ 树索引与执行计划，本章回答「为什么 OLAP 不走点查这条路」；ch46 湖仓讲过 Parquet 列存裁剪，本章把同一思想落到能跑的引擎；ch91 预聚合表比明细快 170 倍，本章解释快从哪来。
 *   - 易错点：把 ClickHouse 当 MySQL 用（逐条 INSERT、频繁 UPDATE，94-10/94-09 各算一笔账）；用行存思维给列存建一堆「点查索引」；拿列存跑点查还嫌它慢。
 *   - 关联：承接第20章 MySQL、第39章 分库分表、第42章 可观测性、第43章 实时计算、第46章 湖仓一体、第63章 维度建模、第91章 行为分析；为无（本章为收官章）铺路。
 * ============================================================
 */

package com.heima.ch94;

// ==================== 示例代码 ====================

import java.util.concurrent.ThreadLocalRandom;

public class WhyColumnar {
    static final int ROWS = 100_000;
    static final int COLS = 20;

    /** 行存：每行一个 Object[20]（模拟 MySQL 行格式，字段交错存放） */
    static Object[][] rowStore;
    /** 列存：每列一个紧密数组（模拟 ClickHouse .bin 文件，同列连续） */
    static Object[] colStore;
    /** 访问记账器：统计「碰到的字段数」——模拟磁盘/内存要搬运的数据量 */
    static long touched;

    static void touch() {
        touched++;
    }

    /** 行存求和 price（第 3 列）：一行一行读，读一行必须把 20 个字段全过一遍 */
    static long sumPriceByRow() {
        touched = 0;
        long sum = 0;
        for (int r = 0; r < ROWS; r++) {
            Object[] row = rowStore[r];
            for (int c = 0; c < COLS; c++) {
                touch(); // 行存按页读整行，任何字段都逃不掉
            }
            sum += (Integer) row[3];
            touch(); // 真正参与计算的字段
        }
        return sum;
    }

    /** 列存求和 price：只打开 price 一个列文件，顺序扫一个 int[] */
    static long sumPriceByColumn() {
        touched = 0;
        int[] col = (int[]) colStore[3];
        long sum = 0;
        for (int r = 0; r < ROWS; r++) {
            touch();
            sum += col[r];
        }
        return sum;
    }

    public static void main(String[] args) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        rowStore = new Object[ROWS][COLS];
        int[] priceCol = new int[ROWS];
        colStore = new Object[COLS];
        for (int r = 0; r < ROWS; r++) {
            int price = 10 + rnd.nextInt(5000);
            priceCol[r] = price;
            for (int c = 0; c < COLS; c++) {
                // 其余 19 列：行存里每个字段都要占位（真实系统里是地址/备注/参数等长字段）
                rowStore[r][c] = c == 3 ? (Integer) price : (Integer) (r % 97);
            }
        }
        colStore[3] = priceCol;

        System.out.println("【同一条 SQL：SELECT sum(price) FROM events（10 万行 x 20 列）】");
        long t1 = sumPriceByRow();
        long rowTouch = touched;
        long t2 = sumPriceByColumn();
        long colTouch = touched;
        System.out.println("  行存 sum=" + t1 + "，触碰字段数=" + rowTouch
                + "（其中 " + (rowTouch - ROWS) + " 个是白读的同行字段）");
        System.out.println("  列存 sum=" + t2 + "，触碰字段数=" + colTouch
                + "（只读 price 一列）");
        System.out.println("  读取量比=" + String.format("%.1f 倍", (double) rowTouch / colTouch));

        // 计时对比：预热 3 轮消除 JIT 干扰（80-02 的死代码消除要防，用 sum 喂给输出）
        for (int i = 0; i < 3; i++) {
            sumPriceByRow();
            sumPriceByColumn();
        }
        long st = System.nanoTime();
        long s1 = sumPriceByRow();
        long rowNs = System.nanoTime() - st;
        st = System.nanoTime();
        long s2 = sumPriceByColumn();
        long colNs = System.nanoTime() - st;
        System.out.println("【计时】行存 " + rowNs / 1000 + " us，列存 " + colNs / 1000 + " us，"
                + String.format("%.1f 倍", (double) rowNs / colNs)
                + "（sum 校验一致：" + (s1 == s2) + "）");

        System.out.println("【负载对照表】");
        System.out.println("  OLTP 点查/事务  -> 行存（MySQL）：一行一次读全，改一行只锁一行");
        System.out.println("  OLAP 大扫描聚合 -> 列存（ClickHouse）：一列顺序扫，只读用到的列");
        System.out.println("  五库分工：交易 MySQL | 热点 Redis | 检索 ES | 半结构化 MongoDB | 分析 ClickHouse");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给两种存储各实现「取一行完整记录」（rowStore 直接返回 Object[20]；colStore 要从 20 个数组各取一位拼回），量化点查场景下两种布局的触碰字段数，说明为什么点查别用列存。
 * 2. 把列数从 20 扩到 50、行数从 10 万扩到 100 万重跑记账（内存吃紧就分批跑，账不变），说明为什么「宽表 + 大扫描」是列存优势最大的组合，并反推什么组合下优势消失。
 * 3. 思考题：从 CPU 缓存行（64B）与硬件预取的角度解释，为什么列存的 int[] 顺序求和能吃满带宽，而行存数组（对象引用交错）不能？
 * ============================================================
 */

