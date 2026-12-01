# -*- coding: utf-8 -*-
LESSONS = [
    dict(
        cls="WhyColumnar",
        title="为什么需要列式数据库",
        points=[
            "**两种负载，两种引擎**：OLTP（交易）是「点查 + 小事务 + 高并发写」——行存一次读全一行、事务改一行加锁提交；OLAP（分析）是「大范围扫描 + 聚合 + 低并发读」——一次扫几亿行、只关心少数几列。**行存为「取一行」优化，列存为「扫一列」优化**，谁替代谁都是用错工具。",
            "**行存的扫描读放大**：MySQL 里 `SELECT sum(price) FROM events` 必须把整行（含备注、地址等大字段）读进内存才能取到 price——20 列里 19 列白读（39 章深分页、77 章全表扫描污染 buffer pool，病根相同）。",
            "**列存的本质**：每列单独连续存放，查 3 列只读 3 列的数据段；同一列类型一致、取值相似——**压缩率极高（94-03）、向量化计算快（94-05）**，两个红利都建立在「同列聚堆」这个布局上。",
            "**ClickHouse 的定位**：OLAP 列式分析引擎——单表亿级扫描聚合亚秒级；**不做行级 UPDATE/DELETE（94-09）、不支持事务**。五库分工口诀接着 93 章往下背：交易 MySQL、热点 Redis、检索 ES、半结构化 MongoDB、**大范围聚合 ClickHouse**。",
            "**典型场景**：行为分析大屏（91 章漏斗/留存要在亿级事件上算）、经营报表与导出（76 章）、维度建模的落地引擎（63 章）、画像宽表批量圈数（92 章）、可观测性指标查询（42 章）。",
            "**不适用信号**：要行级改单、要强事务、要毫秒点查（回 20/77 章）；数据百万行以内、列不宽（MySQL 加索引就够，不为「新」上列存）。",
            "与已学章节的呼应：ch20 学过 B+ 树索引与执行计划，本章回答「为什么 OLAP 不走点查这条路」；ch46 湖仓讲过 Parquet 列存裁剪，本章把同一思想落到能跑的引擎；ch91 预聚合表比明细快 170 倍，本章解释快从哪来。",
            "易错点：把 ClickHouse 当 MySQL 用（逐条 INSERT、频繁 UPDATE，94-10/94-09 各算一笔账）；用行存思维给列存建一堆「点查索引」；拿列存跑点查还嫌它慢。",
        ],
        code=r'''import java.util.concurrent.ThreadLocalRandom;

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
}''',
        exercises=[
            "给两种存储各实现「取一行完整记录」（rowStore 直接返回 Object[20]；colStore 要从 20 个数组各取一位拼回），量化点查场景下两种布局的触碰字段数，说明为什么点查别用列存。",
            "把列数从 20 扩到 50、行数从 10 万扩到 100 万重跑记账（内存吃紧就分批跑，账不变），说明为什么「宽表 + 大扫描」是列存优势最大的组合，并反推什么组合下优势消失。",
            "思考题：从 CPU 缓存行（64B）与硬件预取的角度解释，为什么列存的 int[] 顺序求和能吃满带宽，而行存数组（对象引用交错）不能？",
        ],
    ),
    dict(
        cls="ColumnarLayout",
        title="列式布局、列裁剪与块遍历",
        points=[
            "**布局即性能**：一行数据按列切开后，每列是一个紧密数组——没有对象头、没有指针跳转、类型齐整；行存则是 `Object[] row` 的引用交错（94-01 的记账已经证明两者差一个数量级）。",
            "**列裁剪（column pruning）**：执行器只打开 SELECT/GROUP BY/WHERE 里出现的列文件——**少写一列就少读一段 IO**；`SELECT *` 在列存里是把「列裁剪」这个免费优化亲手关掉（77 章 SELECT * 污染 buffer pool 同款教训）。",
            "**块（block/granule）是处理单位**：列存不是一行一行喂给算子，而是一次吐一批连续数组（真实引擎常见 8192 行/块）——for 循环贴着缓存跑，这是 94-05 向量化的地基。",
            "**块级统计（min/max/行数）**：每块的统计写在元数据里，查询前先看统计：值域不匹配的块**整块跳过**，连解压都省掉——与 46 章 Parquet row group 裁剪、92 章位图圈选「先算交集再取行」同一思想。",
            "**内存账**：1 亿行 × 8 字节 int 列 = 800MB 连续数组，顺序读即满带宽；同样的数据在行存里散落成亿个小对象，GC 扫描与指针追踪全来了（30 章对象布局与逃逸分析呼应）。",
            "易错点：以为列存「天生快」——快的前提是查询模式匹配（少列 × 大范围）；宽表几十列习惯性 SELECT *；不看统计就断言「这块肯定要读」。",
        ],
        code=r'''import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;

public class ColumnarLayout {
    static final int ROWS = 100_000;
    static final int BLOCK = 8192; // 真实引擎常见块大小，此处同款

    static int[] price;   // 列 1：价格
    static int[] cityId;  // 列 2：城市 id
    static long[] ts;     // 列 3：时间戳
    static String[] addr; // 列 4：长文本（模拟宽表里的地址列）

    /** 块级统计：每块记 min/max，查询前先裁剪 */
    static int[] blockMin, blockMax;

    static void buildStats(int[] col) {
        int blocks = (ROWS + BLOCK - 1) / BLOCK;
        blockMin = new int[blocks];
        blockMax = new int[blocks];
        for (int b = 0; b < blocks; b++) {
            int lo = b * BLOCK;
            int hi = Math.min(ROWS, lo + BLOCK);
            int mn = Integer.MAX_VALUE, mx = Integer.MIN_VALUE;
            for (int i = lo; i < hi; i++) {
                mn = Math.min(mn, col[i]);
                mx = Math.max(mx, col[i]);
            }
            blockMin[b] = mn;
            blockMax[b] = mx;
        }
    }

    /** 带「块裁剪」的区间求和：统计不命中的块整块跳过 */
    static long sumInRangePruned(int lo, int hi) {
        long sum = 0;
        int readRows = 0;
        for (int b = 0; b < blockMin.length; b++) {
            if (blockMax[b] < lo || blockMin[b] > hi) {
                continue; // 值域不相交，整块跳过（不解压）
            }
            int from = b * BLOCK;
            int to = Math.min(ROWS, from + BLOCK);
            for (int i = from; i < to; i++) {
                int v = price[i];
                if (v >= lo && v <= hi) {
                    sum += v;
                }
            }
            readRows += to - from;
        }
        System.out.println("  区间[" + lo + "," + hi + "]：总块 " + blockMin.length
                + "，命中块 " + readRows / BLOCK + "，实读行数 " + readRows + "/" + ROWS);
        return sum;
    }

    /** 无裁剪的对照版：每块都要读 */
    static long sumInRangeFull(int lo, int hi) {
        long sum = 0;
        for (int i = 0; i < ROWS; i++) {
            int v = price[i];
            if (v >= lo && v <= hi) {
                sum += v;
            }
        }
        return sum;
    }

    public static void main(String[] args) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        price = new int[ROWS];
        cityId = new int[ROWS];
        ts = new long[ROWS];
        addr = new String[ROWS];
        for (int i = 0; i < ROWS; i++) {
            // price 按趋势递增：模拟「按价格排序写入后」的局部聚集，块统计才有裁剪价值
            price[i] = 10 + i * 4990 / ROWS + rnd.nextInt(-20, 21);
            cityId[i] = rnd.nextInt(30);
            ts[i] = 1_700_000_000_000L + i * 1000L;
            addr[i] = "某省某市某区某街道" + i + "号"; // 长文本列
        }
        buildStats(price);

        System.out.println("【列裁剪：同一查询要打开几列】");
        System.out.println("  SELECT sum(price) FROM events        -> 打开 1 列（price）");
        System.out.println("  SELECT city, sum(price) ... GROUP BY -> 打开 2 列（cityId, price）");
        System.out.println("  SELECT * FROM events                 -> 打开 4 列（含长文本 addr）");
        long bytesSum = (long) ROWS * 4;
        long bytesAll = bytesSum + (long) ROWS * 4 + (long) ROWS * 8;
        for (int i = 0; i < ROWS; i += 1000) {
            bytesAll += addr[i].length() * 3L * 1000; // 长文本按 UTF-8 近似
        }
        System.out.println("  读取量账：只算 price≈" + bytesSum / 1024 + "KB，SELECT *≈"
                + bytesAll / 1024 + "KB —— 宽表越长，SELECT * 越亏");

        System.out.println("【块裁剪：price 按块统计后区间查询】");
        long prunedSum = sumInRangePruned(10, 50);
        long fullSum = sumInRangeFull(10, 50);
        System.out.println("  结果校验：裁剪版=" + prunedSum + "，全扫版=" + fullSum
                + "，一致=" + (prunedSum == fullSum));

        System.out.println("【块遍历：8192 行一批的顺序访问】");
        int blocks = (ROWS + BLOCK - 1) / BLOCK;
        long blkSum = 0;
        for (int b = 0; b < blocks; b++) {
            int[] chunk = Arrays.copyOfRange(price, b * BLOCK,
                    Math.min(ROWS, (b + 1) * BLOCK));
            for (int v : chunk) {
                blkSum += v;
            }
        }
        long directSum = 0;
        for (int v : price) {
            directSum += v;
        }
        System.out.println("  块数=" + blocks + "，块遍历 sum=" + blkSum
                + "，直接 sum=" + directSum + "，一致=" + (blkSum == directSum));
        System.out.println("  结论：处理单位是块不是行；统计先行能整块跳过，连解压都省。");
    }
}''',
        exercises=[
            "给 cityId 列也建块统计并实现「等值裁剪」：查询 cityId=7 时统计跳过的块数，对比把城市列与价格列的统计一起用后的叠加效果。",
            "把 BLOCK 从 8192 改成 1024/65536 重跑区间查询，统计「命中块数 × 块统计条数 × 内存占用」，说明块大小对裁剪粒度与统计开销的权衡。",
            "思考题：为什么块统计在「数据按值排序或局部聚集」时裁剪效果好、在完全随机数据上失效？用什么手段让数据局部聚集起来？（提示：94-04 排序）",
        ],
    ),
    dict(
        cls="CompressionCodes",
        title="压缩编码三件套：字典、RLE、Delta",
        points=[
            "**列存第二个红利：一列内取值高度相似**——低基数字段（event_name 就 8 个值）用**字典编码**：值表 + 紧凑 id 数组，原始 6 字节字符串压成 1 字节 id。",
            "**RLE（游程编码）**：连续同值段压成「值 + 次数」——排序后的状态列、日期列天然长游程；**游程长度用可变长整数**，短游程不亏太多。",
            "**Delta 编码**：时间戳/自增 ID 相邻差值很小，存首值 + 差值数组再**位打包**——8 字节时间戳常压到 1~2 字节；39 章雪花 ID、93 章 ObjectId 的「天然有序」在这里都能吃上红利。",
            "**按列基数选编码**：基数 ≤ 几百 → 字典；排序后游程长 → RLE；单调 → Delta；**高基数（user_id、URL）谁都不讨好，留原始或上通用压缩**——编码选择是决策不是信仰。",
            "**真实引擎的对应物**：ClickHouse 的 `LowCardinality(T)` 就是字典编码、`DoubleDelta/T64` 就是 Delta 家族、热数据用 LZ4、冷数据用 ZSTD 通用压缩兜底——编码在写入时按列自动选择，迷你实现与真实引擎一一对得上。",
            "**压缩不只是省盘**：解压后的块直接进向量化计算，压缩让「磁盘→内存→CPU 缓存」每一级的有效带宽都翻倍——扫描快的一半功劳在编码（94-02/94-05 连起来看）。",
            "与已学章节的呼应：ch46 Parquet 的字典/RLE、ch92 位图与人群包压缩「0/1 压 1 bit、稀疏存数组、稠密存位图」——都是「按数据形态选表示法」。",
            "易错点：给高基数列建字典（字典膨胀 + 构建慢）；忘记字典 id 只在单个 part 内有效（part 合并要重建字典）；只看压缩率不看解压 CPU—— archival 压缩(如 ZSTD 高档)适合冷数据，热数据要选解压快的。",
        ],
        code=r'''import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public class CompressionCodes {
    /** 字典编码结果：值表 + id 数组 */
    record DictCode(String[] dict, int[] ids, int bitsPerId) {
    }

    /** RLE 编码结果：值数组 + 游程数组 */
    record RleCode(int[] values, int[] runs) {
    }

    /** 字典编码：值 -> id，id 宽度按基数取 1/2/4 字节 */
    static DictCode dictEncode(String[] col) {
        Map<String, Integer> map = new HashMap<>();
        List<String> dict = new ArrayList<>();
        int[] ids = new int[col.length];
        for (int i = 0; i < col.length; i++) {
            Integer id = map.get(col[i]);
            if (id == null) {
                id = dict.size();
                map.put(col[i], id);
                dict.add(col[i]);
            }
            ids[i] = id;
        }
        int bits = dict.size() <= 256 ? 8 : (dict.size() <= 65536 ? 16 : 32);
        return new DictCode(dict.toArray(new String[0]), ids, bits);
    }

    /** RLE 编码：连续同值段压成 (值, 次数) */
    static RleCode rleEncode(int[] col) {
        List<Integer> vals = new ArrayList<>();
        List<Integer> runs = new ArrayList<>();
        int run = 1;
        for (int i = 1; i < col.length; i++) {
            if (col[i] == col[i - 1]) {
                run++;
            } else {
                vals.add(col[i - 1]);
                runs.add(run);
                run = 1;
            }
        }
        vals.add(col[col.length - 1]);
        runs.add(run);
        return new RleCode(vals.stream().mapToInt(Integer::intValue).toArray(),
                runs.stream().mapToInt(Integer::intValue).toArray());
    }

    /** Delta 编码（按字节记账：差值 ≤255 存 1 字节，否则 4 字节） */
    static long deltaBytes(long[] col) {
        long bytes = 8; // 首值定长 8 字节
        int oneByte = 0;
        for (int i = 1; i < col.length; i++) {
            long d = col[i] - col[i - 1];
            if (d >= 0 && d <= 255) {
                oneByte++;
            }
            bytes += (d >= 0 && d <= 255) ? 1 : 4;
        }
        System.out.println("    差值分布：1 字节差 " + oneByte + " 条 / "
                + (col.length - 1) + " 条");
        return bytes;
    }

    static int bytesOf(int[] ids, int bitsPerId) {
        return ids.length * bitsPerId / 8;
    }

    public static void main(String[] args) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        int rows = 100_000;

        // 列 1：event_name，低基数 8 个值
        String[] names = {"view", "click", "cart", "order", "pay", "refund", "share", "fav"};
        String[] nameCol = new String[rows];
        for (int i = 0; i < rows; i++) {
            nameCol[i] = names[rnd.nextInt(names.length)];
        }
        // 列 2：city，中基数 30 个值
        String[] cityCol = new String[rows];
        for (int i = 0; i < rows; i++) {
            cityCol[i] = "city_" + rnd.nextInt(30);
        }
        // 列 3：ts，毫秒级连续事件流（相邻差值 1，天然适合 Delta）
        long[] tsCol = new long[rows];
        for (int i = 0; i < rows; i++) {
            tsCol[i] = 1_700_000_000_000L + i;
        }
        // 列 4：user_id，高基数 5 万个不同值
        int[] userCol = new int[rows];
        for (int i = 0; i < rows; i++) {
            userCol[i] = rnd.nextInt(50_000);
        }

        System.out.println("【编码选择实验】10 万行，原始字节 vs 编码后字节");
        // 低基数：字典编码
        DictCode d1 = dictEncode(nameCol);
        int raw1 = rows * 5; // view/click/cart... 平均 4~5 字符
        int dict1 = bytesOf(d1.ids(), d1.bitsPerId())
                + Arrays.stream(d1.dict()).mapToInt(s -> s.length()).sum();
        System.out.printf("  event_name(基数8)   原始 %6dKB | 字典 %5dKB(x%.1f)%n",
                raw1 / 1024, dict1 / 1024, (double) raw1 / dict1);
        // 排序后的状态列：RLE 大显身手
        RleCode r1 = rleEncode(rndRuns(names, rows));
        int rawRle = rows * 5;
        int rle1 = r1.values().length * 4 + r1.runs().length * 4;
        System.out.printf("  status(排序后基数8) 原始 %6dKB | RLE   %5dKB(x%.0f，游程 %d 段)%n",
                rawRle / 1024, rle1 / 1024, (double) rawRle / rle1, r1.runs().length);
        // 中基数
        DictCode d2 = dictEncode(cityCol);
        int raw2 = rows * 7;
        int dict2 = bytesOf(d2.ids(), d2.bitsPerId())
                + Arrays.stream(d2.dict()).mapToInt(s -> s.length()).sum();
        System.out.printf("  city(基数30)        原始 %6dKB | 字典 %5dKB(x%.1f)%n",
                raw2 / 1024, dict2 / 1024, (double) raw2 / dict2);
        // 时间戳：Delta
        long raw3 = (long) rows * 8;
        long delta3 = deltaBytes(tsCol);
        System.out.printf("  ts(单调)            原始 %6dKB | Delta %4dKB(x%.1f)%n",
                raw3 / 1024, delta3 / 1024, (double) raw3 / delta3);
        // 高基数：字典不划算
        int raw4 = rows * 4;
        DictCode d4 = dictEncode(Arrays.stream(userCol)
                .mapToObj(String::valueOf).toArray(String[]::new));
        int dict4 = bytesOf(d4.ids(), d4.bitsPerId())
                + Arrays.stream(d4.dict()).mapToInt(s -> s.length()).sum();
        System.out.printf("  user_id(基数5万)    原始 %6dKB | 字典 %5dKB(x%.2f 不划算，留原始)%n",
                raw4 / 1024, dict4 / 1024, (double) raw4 / dict4);

        System.out.println("【往返校验：解码必须无损】");
        DictCode d = dictEncode(nameCol);
        String[] back = new String[rows];
        for (int i = 0; i < rows; i++) {
            back[i] = d.dict()[d.ids()[i]];
        }
        System.out.println("  字典编码往返一致=" + Arrays.equals(back, nameCol)
                + "，字典条目=" + d.dict().length + "，id 宽度=" + d.bitsPerId() + "bit");
    }

    /** 构造一段带长游程的状态列（模拟排序后的 status）供 RLE 演示 */
    static int[] rndRuns(String[] names, int rows) {
        int[] col = new int[rows];
        int i = 0, v = 0;
        while (i < rows) {
            int run = 200 + ThreadLocalRandom.current().nextInt(3000);
            for (int k = 0; k < run && i < rows; k++, i++) {
                col[i] = v;
            }
            v = (v + 1) % names.length;
        }
        return col;
    }
}''',
        exercises=[
            "给字典编码实现「part 合并」：两份各自独立的字典与 id 数组，合并成一份新字典并重映射 id，统计合并前后字节变化，说明为什么字典 id 不能跨 part 直接比较。",
            "对同一列分别做 RLE 与字典编码，推导「平均游程 × 值宽度」与「基数 × id 宽度」哪个更小的判定式，并用 3 个不同基数的列验证结论。",
            "思考题：Delta 编码为什么必须配合位打包才能吃到红利？只存定长 8 字节差值能省多少？举一个「差值分布突变」导致退化 4 字节的场景。",
        ],
    ),
    dict(
        cls="MergeTreeSparseIndex",
        title="MergeTree：分区、主键与稀疏索引",
        points=[
            "**MergeTree 三件事**：数据按主键**排序**后按列写盘、切成 granule（真实引擎 8192 行/格）、后台持续把小 part 合并成大 part——分段排序存储 + 后台合并（62 章 Kafka 段日志、77 章 WAL 同一思想家族）。",
            "**稀疏主键索引**：每 granule 只记一条首行主键（+末行），百万行索引只有几百条、**常驻内存**；代价是只能定位到 granule，找不到精确行——「粗定位 + 顺序扫」换体积，与 B+ 树每行寻址（77 章）是两个物种。",
            "**三层裁剪漏斗**：查询先做**分区裁剪**（整月整目录跳过），再做**主键 granule 裁剪**（主键区间不相交的格跳过），最后才顺序扫描命中的格——扫描量由漏斗决定，不是由数据量决定。",
            "**主键列序 = 查询列序**：主键 `(date, user)` 对「某天全站」裁剪极好、对「某用户全史」几乎无效；换成 `(user, date)` 反过来——与 20 章联合索引最左前缀同思想，但这里赌的是**整段扫描**的形状。",
            "**主键要排序后建**：数据写入时按主键排序是 MergeTree 的隐含步骤，`ORDER BY` 键选「查询最常过滤的列」，不是「唯一 id」（雪花 id 当主键只会让数据按写入序堆放，裁剪等于零）。",
            "易错点：主键放低基数列在前（一格几千行全是同一个值，裁剪无力）；拿稀疏索引当点查索引用（定位不到行）；分区过细导致 part 数爆炸（94-10 批量导入再算这笔账）。",
        ],
        code=r'''import java.util.ArrayList;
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
}''',
        exercises=[
            "把 user=107 的查询改成「先按分区裁剪再按 (user,day) 主键裁剪」的完整漏斗，统计每层跳过的 granule 数，并给「主键列序怎么选」写一条可操作的规则。",
            "实现 minmax 跳数索引：对 price 列按 granule 记 min/max，统计「price BETWEEN 50 AND 120」在随机数据与排序数据两种分布下各自跳过的比例。",
            "思考题：稀疏索引 + 顺序扫为什么反而比 B+ 树更适合亿级分析查询？从「索引内存占用 × 缓存命中率 × 随机 IO」三个维度算账。",
        ],
    ),
]
