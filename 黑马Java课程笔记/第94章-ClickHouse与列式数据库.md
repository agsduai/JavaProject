# 第94章 ClickHouse与列式数据库

ClickHouse 是课程存储版图的最后一块拼图：MySQL 管强事务交易、Redis 管热点、ES 管检索、MongoDB 管半结构化整对象（第 93 章），而「亿级事件大范围扫描、聚合成报表」的分析负载需要列存引擎。本章按「为什么需要列式 → 列式布局与列裁剪 → 压缩编码三件套 → MergeTree 与稀疏索引 → 向量化执行与聚合 → 物化视图与预聚合 → JOIN 与维度建模落地 → 分片副本与分布式表 → 变更与合并树语义 → 批量导入与 CDC 链路 → 行为分析查询平台综合案例」的顺序讲。所有示例仍是纯 JDK：行存/列存按字段访问记账对比、列裁剪与块遍历、字典/RLE/Delta 压缩率与往返校验、分区→主键→granule 三层裁剪、逐行 vs 向量化百万求和、物化视图可加/非可加指标对平、哈希 JOIN 与字典点查按选择率对决、分片键广播/点射代价账、Replacing 版本去重与 Collapsing 正负对消、导入 part 生成率 vs 合并率与幂等重跑、漏斗留存大屏端到端案例，全部真实运行。

### 94-01 为什么需要列式数据库

**知识点**
- **两种负载，两种引擎**：OLTP（交易）是「点查 + 小事务 + 高并发写」——行存一次读全一行、事务改一行加锁提交；OLAP（分析）是「大范围扫描 + 聚合 + 低并发读」——一次扫几亿行、只关心少数几列。**行存为「取一行」优化，列存为「扫一列」优化**，谁替代谁都是用错工具。
- **行存的扫描读放大**：MySQL 里 `SELECT sum(price) FROM events` 必须把整行（含备注、地址等大字段）读进内存才能取到 price——20 列里 19 列白读（39 章深分页、77 章全表扫描污染 buffer pool，病根相同）。
- **列存的本质**：每列单独连续存放，查 3 列只读 3 列的数据段；同一列类型一致、取值相似——**压缩率极高（94-03）、向量化计算快（94-05）**，两个红利都建立在「同列聚堆」这个布局上。
- **ClickHouse 的定位**：OLAP 列式分析引擎——单表亿级扫描聚合亚秒级；**不做行级 UPDATE/DELETE（94-09）、不支持事务**。五库分工口诀接着 93 章往下背：交易 MySQL、热点 Redis、检索 ES、半结构化 MongoDB、**大范围聚合 ClickHouse**。
- **典型场景**：行为分析大屏（91 章漏斗/留存要在亿级事件上算）、经营报表与导出（76 章）、维度建模的落地引擎（63 章）、画像宽表批量圈数（92 章）、可观测性指标查询（42 章）。
- **不适用信号**：要行级改单、要强事务、要毫秒点查（回 20/77 章）；数据百万行以内、列不宽（MySQL 加索引就够，不为「新」上列存）。
- 与已学章节的呼应：ch20 学过 B+ 树索引与执行计划，本章回答「为什么 OLAP 不走点查这条路」；ch46 湖仓讲过 Parquet 列存裁剪，本章把同一思想落到能跑的引擎；ch91 预聚合表比明细快 170 倍，本章解释快从哪来。
- 易错点：把 ClickHouse 当 MySQL 用（逐条 INSERT、频繁 UPDATE，94-10/94-09 各算一笔账）；用行存思维给列存建一堆「点查索引」；拿列存跑点查还嫌它慢。
- 关联：承接第20章 MySQL、第39章 分库分表、第42章 可观测性、第43章 实时计算、第46章 湖仓一体、第63章 维度建模、第91章 行为分析；为无（本章为收官章）铺路。

**示例代码**
```java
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
```

**课后练习**
1. 给两种存储各实现「取一行完整记录」（rowStore 直接返回 Object[20]；colStore 要从 20 个数组各取一位拼回），量化点查场景下两种布局的触碰字段数，说明为什么点查别用列存。
2. 把列数从 20 扩到 50、行数从 10 万扩到 100 万重跑记账（内存吃紧就分批跑，账不变），说明为什么「宽表 + 大扫描」是列存优势最大的组合，并反推什么组合下优势消失。
3. 思考题：从 CPU 缓存行（64B）与硬件预取的角度解释，为什么列存的 int[] 顺序求和能吃满带宽，而行存数组（对象引用交错）不能？

### 94-02 列式布局、列裁剪与块遍历

**知识点**
- **布局即性能**：一行数据按列切开后，每列是一个紧密数组——没有对象头、没有指针跳转、类型齐整；行存则是 `Object[] row` 的引用交错（94-01 的记账已经证明两者差一个数量级）。
- **列裁剪（column pruning）**：执行器只打开 SELECT/GROUP BY/WHERE 里出现的列文件——**少写一列就少读一段 IO**；`SELECT *` 在列存里是把「列裁剪」这个免费优化亲手关掉（77 章 SELECT * 污染 buffer pool 同款教训）。
- **块（block/granule）是处理单位**：列存不是一行一行喂给算子，而是一次吐一批连续数组（真实引擎常见 8192 行/块）——for 循环贴着缓存跑，这是 94-05 向量化的地基。
- **块级统计（min/max/行数）**：每块的统计写在元数据里，查询前先看统计：值域不匹配的块**整块跳过**，连解压都省掉——与 46 章 Parquet row group 裁剪、92 章位图圈选「先算交集再取行」同一思想。
- **内存账**：1 亿行 × 8 字节 int 列 = 800MB 连续数组，顺序读即满带宽；同样的数据在行存里散落成亿个小对象，GC 扫描与指针追踪全来了（30 章对象布局与逃逸分析呼应）。
- 易错点：以为列存「天生快」——快的前提是查询模式匹配（少列 × 大范围）；宽表几十列习惯性 SELECT *；不看统计就断言「这块肯定要读」。

**示例代码**
```java
import java.util.Arrays;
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
}
```

**课后练习**
1. 给 cityId 列也建块统计并实现「等值裁剪」：查询 cityId=7 时统计跳过的块数，对比把城市列与价格列的统计一起用后的叠加效果。
2. 把 BLOCK 从 8192 改成 1024/65536 重跑区间查询，统计「命中块数 × 块统计条数 × 内存占用」，说明块大小对裁剪粒度与统计开销的权衡。
3. 思考题：为什么块统计在「数据按值排序或局部聚集」时裁剪效果好、在完全随机数据上失效？用什么手段让数据局部聚集起来？（提示：94-04 排序）

### 94-03 压缩编码三件套：字典、RLE、Delta

**知识点**
- **列存第二个红利：一列内取值高度相似**——低基数字段（event_name 就 8 个值）用**字典编码**：值表 + 紧凑 id 数组，原始 6 字节字符串压成 1 字节 id。
- **RLE（游程编码）**：连续同值段压成「值 + 次数」——排序后的状态列、日期列天然长游程；**游程长度用可变长整数**，短游程不亏太多。
- **Delta 编码**：时间戳/自增 ID 相邻差值很小，存首值 + 差值数组再**位打包**——8 字节时间戳常压到 1~2 字节；39 章雪花 ID、93 章 ObjectId 的「天然有序」在这里都能吃上红利。
- **按列基数选编码**：基数 ≤ 几百 → 字典；排序后游程长 → RLE；单调 → Delta；**高基数（user_id、URL）谁都不讨好，留原始或上通用压缩**——编码选择是决策不是信仰。
- **真实引擎的对应物**：ClickHouse 的 `LowCardinality(T)` 就是字典编码、`DoubleDelta/T64` 就是 Delta 家族、热数据用 LZ4、冷数据用 ZSTD 通用压缩兜底——编码在写入时按列自动选择，迷你实现与真实引擎一一对得上。
- **压缩不只是省盘**：解压后的块直接进向量化计算，压缩让「磁盘→内存→CPU 缓存」每一级的有效带宽都翻倍——扫描快的一半功劳在编码（94-02/94-05 连起来看）。
- 与已学章节的呼应：ch46 Parquet 的字典/RLE、ch92 位图与人群包压缩「0/1 压 1 bit、稀疏存数组、稠密存位图」——都是「按数据形态选表示法」。
- 易错点：给高基数列建字典（字典膨胀 + 构建慢）；忘记字典 id 只在单个 part 内有效（part 合并要重建字典）；只看压缩率不看解压 CPU—— archival 压缩(如 ZSTD 高档)适合冷数据，热数据要选解压快的。

**示例代码**
```java
import java.util.ArrayList;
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
}
```

**课后练习**
1. 给字典编码实现「part 合并」：两份各自独立的字典与 id 数组，合并成一份新字典并重映射 id，统计合并前后字节变化，说明为什么字典 id 不能跨 part 直接比较。
2. 对同一列分别做 RLE 与字典编码，推导「平均游程 × 值宽度」与「基数 × id 宽度」哪个更小的判定式，并用 3 个不同基数的列验证结论。
3. 思考题：Delta 编码为什么必须配合位打包才能吃到红利？只存定长 8 字节差值能省多少？举一个「差值分布突变」导致退化 4 字节的场景。

### 94-04 MergeTree：分区、主键与稀疏索引

**知识点**
- **MergeTree 三件事**：数据按主键**排序**后按列写盘、切成 granule（真实引擎 8192 行/格）、后台持续把小 part 合并成大 part——分段排序存储 + 后台合并（62 章 Kafka 段日志、77 章 WAL 同一思想家族）。
- **稀疏主键索引**：每 granule 只记一条首行主键（+末行），百万行索引只有几百条、**常驻内存**；代价是只能定位到 granule，找不到精确行——「粗定位 + 顺序扫」换体积，与 B+ 树每行寻址（77 章）是两个物种。
- **三层裁剪漏斗**：查询先做**分区裁剪**（整月整目录跳过），再做**主键 granule 裁剪**（主键区间不相交的格跳过），最后才顺序扫描命中的格——扫描量由漏斗决定，不是由数据量决定。
- **主键列序 = 查询列序**：主键 `(date, user)` 对「某天全站」裁剪极好、对「某用户全史」几乎无效；换成 `(user, date)` 反过来——与 20 章联合索引最左前缀同思想，但这里赌的是**整段扫描**的形状。
- **主键要排序后建**：数据写入时按主键排序是 MergeTree 的隐含步骤，`ORDER BY` 键选「查询最常过滤的列」，不是「唯一 id」（雪花 id 当主键只会让数据按写入序堆放，裁剪等于零）。
- 易错点：主键放低基数列在前（一格几千行全是同一个值，裁剪无力）；拿稀疏索引当点查索引用（定位不到行）；分区过细导致 part 数爆炸（94-10 批量导入再算这笔账）。

**示例代码**
```java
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
```

**课后练习**
1. 把 user=107 的查询改成「先按分区裁剪再按 (user,day) 主键裁剪」的完整漏斗，统计每层跳过的 granule 数，并给「主键列序怎么选」写一条可操作的规则。
2. 实现 minmax 跳数索引：对 price 列按 granule 记 min/max，统计「price BETWEEN 50 AND 120」在随机数据与排序数据两种分布下各自跳过的比例。
3. 思考题：稀疏索引 + 顺序扫为什么反而比 B+ 树更适合亿级分析查询？从「索引内存占用 × 缓存命中率 × 随机 IO」三个维度算账。

### 94-05 向量化执行与聚合

**知识点**
- **两种执行方式**：逐行（一行一次接口调用 + 装箱拆箱 + 不可预测的分支）vs 向量化（一次一个 int[] 连续块、循环紧贴流水线）——传统 OLTP 引擎逐行，ClickHouse 全程向量化，94-02 的「块」在这里兑现。
- **向量化为什么快**：类型齐整 → 无分支预测惩罚；连续内存 → 硬件预取生效；批量算子 → 函数调用开销摊薄几千倍（34 章动态数组摊还同思想）。
- **哈希聚合三步**：分组键批量算哈希进表、值列批量累加、聚合表按分组基数收缩——**分组基数是聚合内存的第一变量**：基数 10 的表几百字节，基数 100 万的表几百 MB。
- **COUNT/DISTINCT 代价分级**：`count()` 走元数据近零成本；`count(column)` 要解压列；`uniqExact` 精确去重要哈希全集，`uniq` 近似（HyperLogLog，91-05 用 1KB 估 2 万 UV）——**报表口径必须写清用了哪个**，混用就是口径漂移。
- **度量要防死代码**：基准循环的结果必须「消费」掉（打印或写入 volatile），否则 JIT 判定无害直接消除——80-02 的教训在写基准时天天遇到。
- 易错点：拿逐行接口的耗时冒充「列存快」（没做向量化就下结论）；GROUP BY 键挑了高基数列（聚合表爆炸）；uniq/uniqExact 混用导致同一报表两个 UV 口径。

**示例代码**
```java
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public class VectorizedAggregation {
    static long SINK; // 基准结果消费口：防 JIT 死代码消除（80-02）

    /** 逐行执行：Iterator<Integer> 每行一次调用 + 一次装箱 */
    static long sumByRow(List<Integer> rows) {
        long sum = 0;
        Iterator<Integer> it = rows.iterator();
        while (it.hasNext()) {
            sum += it.next(); // 拆箱
        }
        return sum;
    }

    /** 向量化执行：int[] 块内紧密循环 */
    static long sumByColumn(int[] col) {
        long sum = 0;
        for (int v : col) {
            sum += v;
        }
        return sum;
    }

    static long medianNs(long[] xs) {
        Arrays.sort(xs);
        return xs[xs.length / 2];
    }

    /** 哈希聚合：分组键 -> [sum, count] */
    static Map<Integer, long[]> hashAggregate(int[] keys, int[] vals) {
        Map<Integer, long[]> agg = new HashMap<>();
        for (int i = 0; i < keys.length; i++) {
            long[] st = agg.get(keys[i]);
            if (st == null) {
                agg.put(keys[i], st = new long[2]);
            }
            st[0] += vals[i];
            st[1]++;
        }
        return agg;
    }

    public static void main(String[] args) {
        int rows = 1_000_000;
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        int[] vals = new int[rows];
        List<Integer> boxed = new ArrayList<>(rows);
        for (int i = 0; i < rows; i++) {
            int v = rnd.nextInt(1000);
            vals[i] = v;
            boxed.add(v);
        }

        System.out.println("【逐行 vs 向量化：100 万行求和】");
        for (int i = 0; i < 3; i++) {
            SINK += sumByRow(boxed);
            SINK += sumByColumn(vals);
        }
        long[] rowNs = new long[5];
        long[] colNs = new long[5];
        long s1 = 0, s2 = 0;
        for (int i = 0; i < 5; i++) {
            long st = System.nanoTime();
            s1 = sumByRow(boxed);
            rowNs[i] = System.nanoTime() - st;
            st = System.nanoTime();
            s2 = sumByColumn(vals);
            colNs[i] = System.nanoTime() - st;
        }
        long r = medianNs(rowNs), c = medianNs(colNs);
        System.out.printf("  逐行(装箱+接口) 中位 %,.0f us | 向量化(int[] 块) 中位 %,.0f us | %.1f 倍%n",
                r / 1_000.0, c / 1_000.0, (double) r / c);
        System.out.println("  结果校验 s1=" + s1 + " s2=" + s2 + " 一致=" + (s1 == s2)
                + "（SINK=" + SINK + "，结果已消费防消除）");

        System.out.println("【哈希聚合：分组基数的内存账】");
        for (int distinct : new int[]{10, 1_000, 100_000}) {
            int[] keys = new int[rows];
            for (int i = 0; i < rows; i++) {
                keys[i] = rnd.nextInt(distinct);
            }
            long st = System.nanoTime();
            Map<Integer, long[]> agg = hashAggregate(keys, vals);
            long ns = System.nanoTime() - st;
            System.out.printf("  基数 %7d -> 分组 %7d 个，聚合耗时 %4d ms，聚合表估算 %5.1f MB%n",
                    distinct, agg.size(), ns / 1_000_000, agg.size() * 96.0 / 1024 / 1024);
        }

        System.out.println("【uniqExact vs uniq：口径与误差】");
        int[] users = new int[rows];
        for (int i = 0; i < rows; i++) {
            users[i] = rnd.nextInt(100_000); // 真实去重基数 10 万
        }
        Set<Integer> exact = new HashSet<>();
        for (int u : users) {
            exact.add(u);
        }
        int m = 256; // HLL 桶数
        byte[] regs = new byte[m];
        for (int u : users) {
            // Murmur3 finalizer 雪崩（91-05 的教训：朴素乘法哈希低位有结构，桶号必须高位均匀）
            long h = u;
            h ^= h >>> 33;
            h *= 0xFF51AFD7ED558CCDL;
            h ^= h >>> 33;
            h *= 0xC4CEB9FE1A85EC53L;
            h ^= h >>> 33;
            int bucket = (int) (h >>> 56);           // 桶号取最高 8 位
            int payload = (int) ((h >>> 8) & 0xFFFFFF); // 游程取次 24 位
            int rank = 1;
            while ((payload & 1) == 0 && rank < 24) {
                payload >>>= 1;
                rank++;
            }
            if (rank > regs[bucket]) {
                regs[bucket] = (byte) rank;
            }
        }
        double alpha = 0.7213 / (1 + 1.079 / m);
        double z = 0;
        for (int b = 0; b < m; b++) {
            z += Math.pow(2, -regs[b]);
        }
        long est = Math.round(alpha * m * (double) m / z);
        double theoryErr = 1.04 / Math.sqrt(m);
        System.out.println("  uniqExact=" + exact.size() + "，uniq(HLL256)=" + est
                + "，误差=" + String.format("%.2f%%（理论标准差 %.2f%%）",
                Math.abs(est - exact.size()) * 100.0 / exact.size(), theoryErr * 100));
        System.out.println("  口径规则：大屏用 uniq（快且稳），结算对账用 uniqExact（慢但准），脚注写明。");
    }
}
```

**课后练习**
1. 实现两阶段聚合：先按块（8192 行）局部聚合出小表，再把各块小表合并成全局表；对比单阶段聚合在基数 10 万时的哈希表峰值条数与耗时。
2. 把 HLL 桶数改成 64/1024 各跑一遍，实测误差与 1.04/√m 理论线对照，并给出「大屏/结算/审计」三档分别该用多少桶的建议。
3. 思考题：为什么向量化对「表达式计算」收益最大、对「哈希表查找」收益有限？从分支预测与随机内存访问两个角度分析。

### 94-06 物化视图与预聚合

**知识点**
- **查时算 vs 写时算**：明细表每次聚合都全量扫描（快也是亿行）；物化视图在**插入时**顺手把聚合态写进目标表——查询打小表，快一到三个数量级；91-09 的预聚合表在这里升级成引擎内建机制。
- **AggregatingMergeTree 的状态语义**：目标表存的是「部分态」（sumState/countState/uniqState），查询用 sumMerge/countMerge/uniqMerge 合并出终值——**部分态可加性**是正确性的根：任意分片方式的态合并结果都等于全量直算。
- **可加 vs 非可加**：GMV/订单数可加（分天加总=全量）；**UV 不可加**——同一用户两天都出现，分天 distinct 相加会重复计数，必须用 uniqState 存布景态、uniqMerge 合并——这是预聚合最常见的口径事故。
- **明细表永远保留**：物化视图是加速层不是真相层；维度/口径定错要重建回填（63 章总线矩阵、91 章预聚合对平同纪律）——回填 = 存量明细重算写入 + 与明细对平。
- **写入放大**：一张表挂 N 个物化视图，一次 INSERT 变 N+1 份写入——物化视图要按「查询频率 × 明细扫描代价」排序，只给真高频指标建（94-10 导入统筹这笔账）。
- 易错点：建了视图忘回填历史（新表只有增量，报表突然变少）；把 UV/中位数当可加指标直加；物化视图上再挂物化视图（链式放大写入，故障排查地狱）。

**示例代码**
```java
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public class MaterializedView {
    /** 明细行：day, userId, amount（已支付订单事件） */
    static int[] dDay, dUser, dAmount;
    static int rows;

    /** 日级聚合态：gmv/count 可加，uv 是 HLL 态（不可加指标的存法） */
    static class DayState {
        long gmv;
        long orders;
        final byte[] hll = new byte[256];
    }

    static Map<Integer, DayState> daily = new HashMap<>();

    static final int HLL_M = 256;

    static void hllAdd(byte[] regs, int v) {
        // Murmur3 finalizer 雪崩（91-05 同款修复）
        long h = v;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        int bucket = (int) (h >>> 56);
        int payload = (int) ((h >>> 8) & 0xFFFFFF);
        int rank = 1;
        while ((payload & 1) == 0 && rank < 24) {
            payload >>>= 1;
            rank++;
        }
        if (rank > regs[bucket]) {
            regs[bucket] = (byte) rank;
        }
    }

    static long hllEstimate(byte[] regs) {
        double z = 0;
        for (byte reg : regs) {
            z += Math.pow(2, -reg);
        }
        double alpha = 0.7213 / (1 + 1.079 / HLL_M);
        return Math.round(alpha * HLL_M * (double) HLL_M / z);
    }

    /** 模拟 INSERT 明细：物化视图同步聚合（写时算） */
    static void insert(int day, int user, int amount) {
        dDay[rows] = day;
        dUser[rows] = user;
        dAmount[rows] = amount;
        rows++;
        DayState st = daily.computeIfAbsent(day, k -> new DayState());
        st.gmv += amount;
        st.orders++;
        hllAdd(st.hll, user);
    }

    /** 查时算：明细全扫按天聚合 */
    static Map<Integer, DayState> aggregateFromDetail() {
        Map<Integer, DayState> agg = new HashMap<>();
        for (int i = 0; i < rows; i++) {
            DayState st = agg.computeIfAbsent(dDay[i], k -> new DayState());
            st.gmv += dAmount[i];
            st.orders++;
            hllAdd(st.hll, dUser[i]);
        }
        return agg;
    }

    public static void main(String[] args) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        int total = 100_000, users = 2000, days = 7;
        dDay = new int[total];
        dUser = new int[total];
        dAmount = new int[total];
        for (int i = 0; i < total; i++) {
            insert(rnd.nextInt(days), rnd.nextInt(users), 10 + rnd.nextInt(3000));
        }

        System.out.println("【两档查询：同一份「按天 GMV」】");
        long st = System.nanoTime();
        Map<Integer, DayState> fromDetail = aggregateFromDetail();
        long detailNs = System.nanoTime() - st;
        st = System.nanoTime();
        Map<Integer, DayState> fromMv = new HashMap<>();
        for (Map.Entry<Integer, DayState> e : daily.entrySet()) {
            DayState c = new DayState();
            c.gmv = e.getValue().gmv;
            c.orders = e.getValue().orders;
            fromMv.put(e.getKey(), c);
        }
        long mvNs = System.nanoTime() - st;
        System.out.println("  查时算（扫明细 " + rows + " 行）= " + detailNs / 1000 + " us");
        System.out.println("  写时算（读物化视图 " + daily.size() + " 个聚合态）= " + mvNs / 1000
                + " us，行数比 " + String.format("%.0f 倍", (double) rows / daily.size()));

        System.out.println("【对平校验：部分态合并 == 明细直算】");
        long mvSum = 0, dtSum = 0;
        long mvOrders = 0, dtOrders = 0;
        for (DayState s : daily.values()) {
            mvSum += s.gmv;
            mvOrders += s.orders;
        }
        for (DayState s : fromDetail.values()) {
            dtSum += s.gmv;
            dtOrders += s.orders;
        }
        System.out.println("  GMV 对平：" + mvSum + " == " + dtSum + " -> " + (mvSum == dtSum));
        System.out.println("  订单数对平：" + mvOrders + " == " + dtOrders + " -> " + (mvOrders == dtOrders));

        System.out.println("【非可加指标：UV 直加是错的】");
        long naiveUv = 0;
        for (DayState s : daily.values()) {
            naiveUv += hllEstimate(s.hll); // 分天 UV 直加（错误口径）
        }
        byte[] merged = new byte[HLL_M];
        for (DayState s : daily.values()) {
            for (int b = 0; b < HLL_M; b++) {
                merged[b] = (byte) Math.max(merged[b], s.hll[b]); // uniqMerge：态合并
            }
        }
        long mergedUv = hllEstimate(merged);
        Set<Integer> exact = new HashSet<>();
        for (int i = 0; i < rows; i++) {
            exact.add(dUser[i]);
        }
        System.out.println("  分天直加（错误口径）=" + naiveUv);
        System.out.println("  uniqMerge 态合并=" + mergedUv + "，uniqExact 全量=" + exact.size()
                + "，合并误差=" + String.format("%.2f%%",
                Math.abs(mergedUv - exact.size()) * 100.0 / exact.size()));
        System.out.println("  教训：GMV 可加、UV 不可加——同一张报表混两种口径必然打架。");
    }
}
```

**课后练习**
1. 实现小时级物化视图与「历史回填」函数：把存量明细按小时重算写入并校验「小时态合并 == 日态合并 == 明细直算」三层对平。
2. 把 orders 指标改成「分渠道订单数」（channel 维度），回放一次「物化视图维度定错 → 重建 → 回填 → 对平」的完整流程，记录每一步的扫描量。
3. 思考题：给一张明细表建 5 个物化视图，导入吞吐会怎么变？按「查询频率 × 明细扫描代价」给一张「值得预聚合」的打分表，并决定哪两个不该建。

### 94-07 JOIN 与维度建模落地

**知识点**
- **OLAP JOIN 与 OLTP 形状相反**：OLTP 是点查驱动的索引嵌套循环（77 章 CBO 选路）；OLAP 是「大事实表 × 小维表」——ClickHouse 默认 **hash join：右表整表进内存建哈希表，左表流式探测**，右表大小决定内存。
- **宽表优先，JOIN 兜底**：63 章星型模型落地到列存的现实做法——事实表直接冗余常用维度列（city/category 快照），高频查询零 JOIN；只有长尾属性（商品详情、用户档案）才 JOIN 维表——**能不 JOIN 就不 JOIN** 是社区第一建议。
- **大维表用字典表**：用户维 1 亿行进不了哈希表——把 JOIN 改写成 `dictGet('user_dict', 'name', user_id)` 逐行点查（本质是 92 章宽表带缓存的点查）；**选择率低（挑出几百行）时字典胜，选择率高（整表关联）时 hash join 胜**——按选择率选路。
- **先 WHERE 后 JOIN**：谓词下推把事实表先用 94-04 的裁剪筛小，再探测维表——JOIN 前扫描量差一个数量级，执行顺序就是性能。
- **数据倾斜**：热点 item 占一半行数，哈希表单键退化为链——按倾斜键拆查询再 UNION（62 章 Kafka 分区倾斜、59-08 数据倾斜加盐两阶段聚合同一处方）。
- 易错点：把亿行维表当右表（构建阶段内存爆炸）；JOIN 完再 WHERE（扫描全做白工）；跨分片分布式 JOIN 把维表广播到每个分片（网络放大 N 倍，94-08 的广播账）。

**示例代码**
```java
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public class DimensionJoin {
    /** 商品维：1000 行小维表 */
    static int[] dimPrice;
    static String[] dimCategory;
    /** 事实：20 万条订单事件 */
    static int[] fItem, fAmount;
    static int factRows;
    static long SINK; // 基准结果消费口，防死代码消除（80-02）

    public static void main(String[] args) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        int dimRows = 1000;
        dimPrice = new int[dimRows];
        dimCategory = new String[dimRows];
        for (int i = 0; i < dimRows; i++) {
            dimPrice[i] = 10 + rnd.nextInt(3000);
            dimCategory[i] = "cat_" + (i % 20);
        }
        factRows = 200_000;
        fItem = new int[factRows];
        fAmount = new int[factRows];
        for (int i = 0; i < factRows; i++) {
            // 热点倾斜：item 42 占一半（与 94-07 知识点「占一半」一致，练习 2 再升到 90%）
            fItem[i] = rnd.nextInt(2) == 0 ? 42 : rnd.nextInt(dimRows);
            fAmount[i] = 1 + rnd.nextInt(5);
        }

        System.out.println("【负载 A：全量 JOIN（事实 20 万 x 维表 1000）】");
        long st = System.nanoTime();
        Map<Integer, Integer> build = new HashMap<>(); // 右表进内存
        for (int i = 0; i < dimRows; i++) {
            build.put(i, dimPrice[i]);
        }
        long buildCost = System.nanoTime() - st;
        st = System.nanoTime();
        long gmv = 0;
        int probes = 0;
        for (int i = 0; i < factRows; i++) {
            Integer price = build.get(fItem[i]); // 流式探测
            probes++;
            gmv += (long) price * fAmount[i];
        }
        long probeNs = System.nanoTime() - st;
        System.out.println("  hash join：右表构建 " + dimRows + " 条(" + buildCost / 1000
                + " us) + 探测 " + probes + " 次(" + probeNs / 1000 + " us)，GMV=" + gmv);
        System.out.println("  宽表对照：如果 item 价与类目已冗余进事实列，这 20 万次探测 = 0 次");

        System.out.println("【负载 B：2 个长尾商品关联类目（避开热点 item 42）】");
        Set<Integer> picked = Set.of(7, 900);
        // 写法 1：先 JOIN 后过滤 —— 每行都要探测维表哈希表
        for (int i = 0; i < 3; i++) { // 预热，防 JIT 偏差
            for (int j = 0; j < factRows; j++) {
                SINK += build.get(fItem[j]);
            }
        }
        st = System.nanoTime();
        int probesNaive = 0, hitNaive = 0;
        for (int i = 0; i < factRows; i++) {
            Integer price = build.get(fItem[i]); // 先 JOIN：20 万次哈希探测全做
            probesNaive++;
            if (picked.contains(fItem[i])) {
                hitNaive++;
                SINK += price;
            }
        }
        long naiveNs = System.nanoTime() - st;
        // 写法 2：谓词下推 —— 先按事实列筛出候选行，只对命中行探测
        boolean[] wanted = new boolean[dimRows];
        for (int p : picked) {
            wanted[p] = true;
        }
        st = System.nanoTime();
        int probePush = 0;
        for (int i = 0; i < factRows; i++) {
            if (wanted[fItem[i]]) { // 单列谓词，数组下标直查
                probePush++; // 只有命中行才需要维表属性
            }
        }
        long pushNs = System.nanoTime() - st;
        System.out.printf("  JOIN 后过滤：探测 %d 次，命中行 %d（选择率 %.2f%%），耗时 %,d us%n",
                probesNaive, hitNaive, 100.0 * hitNaive / factRows, naiveNs / 1000);
        System.out.printf("  谓词下推：扫描 20 万(单列) + 探测仅 %d 次，耗时 %,d us%n", probePush, pushNs / 1000);
        System.out.println("  探测次数差 " + String.format("%.0f 倍", (double) probesNaive / probePush)
                + "——执行顺序（先 WHERE 后 JOIN）直接决定探测量");

        System.out.println("【字典点查 vs hash join：按选择率选路】");
        System.out.println("  选择率 " + String.format("%.2f%%", 100.0 * hitNaive / factRows)
                + "：dictGet 式只需 2 个维表条目 + " + probePush
                + " 次点查；hash join 要全量构建 " + dimRows + " 条哈希表");
        System.out.println("  选择率 100%：hash join 构建一次 + " + probes + " 次探测；"
                + "字典式要 " + factRows + " 次随机点查（缓存不友好）");
        System.out.println("  结论：小维表整表关联用 hash join；低选择率点查用字典；都不如宽表冗余。");

        System.out.println("【快照口径：63 章的下单价冗余】");
        System.out.println("  事实表存「下单时价格」快照列：GMV 口径稳定；JOIN 商品维现价 = "
                + "改价后历史订单 GMV 集体漂移（83 章价格链路同款教训）");
        System.out.println("  SINK=" + SINK + "（结果已消费，防死代码消除）");
    }
}
```

**课后练习**
1. 实现「分桶 JOIN」：把事实表与维表各按 item_id % 16 分桶，逐桶构建+探测，对比整表 JOIN 的哈希表峰值条数与总耗时，说明什么时候值得分桶。
2. 构造倾斜分布（一个 item 占 90%），分别用「整表 JOIN」与「热点键拆出单独算 + 长尾 UNION」两种方案跑，对比耗时并解释为什么热点键要让哈希表「单开一路」。
3. 思考题：为什么 ClickHouse 社区坚持「能宽表就不 JOIN」？从分布式广播、内存峰值、失败重试三个角度各写一条理由，并给「必须 JOIN」的场景保留清单。

### 94-08 分片、副本与分布式表

**知识点**
- **两层结构**：每台节点是**本地表**（MergeTree 真存数据）；集群层建 **Distributed 表**做路由与归并（本身不存数据）——查分布式表 = 分发到各分片 + 各自本地执行 + 结果归并（39 章分库分表中间件同思想）。
- **分片键三条件**（93 章 MongoDB 同款论证）：高基数（能散开）、低突变（不重搬）、查询常带（能点射）——行为事件按 `cityHash64(user_id)` 分片，同一用户钉在同一分片，用户级分析零广播；按 day 分片写入均匀但用户查询必广播。
- **广播代价账**：不带分片键的查询 = 每个分片全扫 + 结果归并——N 分片 × 全表行数就是网络与 CPU 的乘数；**点射**只动 1/N 的盘与内存。两个形态的代价表要算给业务听。
- **副本是异步的**：复制经 ZooKeeper 协调、异步回放（45 章 Raft/ZAB 呼应）——副本可查但**可能落后**；分工：导入走主、分析查询打副本，报表脚注写「延迟 ≤ N 秒」。
- **容量先算再分**：1 亿行 × 压缩后每行 ~20B ≈ 2GB——分片不是为快而分，是单机盘、内存、单次扫描时间到顶才分（39 章「单表数据量的代价」判断链）；分片数要让单片也能独立扛住典型查询。
- 易错点：直接对 Distributed 表 INSERT（数据随机散落、丢掉分片键裁剪）；分片数拍脑袋（每片也要能独立扛全扫）；把异步副本当强一致（读到旧数据还报 bug）。

**示例代码**
```java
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
```

**课后练习**
1. 把取模分片换成一致性哈希环（39-06），模拟 3 分片扩到 4 分片的数据迁移量：取模法要搬多少行、一致性哈希只搬多少行，写成对照表。
2. 写一个「广播 vs 点射」代价估算函数：输入分片数 N、总行数 R、选择率 s，输出两种形态的扫描行数与归并字节；用 5 组参数验证并给出「何时值得加二级聚合」的判断。
3. 思考题：为什么实时大屏能接受 day 分片的广播、而画像圈选必须 user 分片点射？从查询频率 × 单次代价的乘积角度反推两种负载的分片键选择。

### 94-09 变更与删除：Replacing/Collapsing 合并树

**知识点**
- **列存不做行级改写**：UPDATE/DELETE 是 **mutation**——后台把受影响的 part 整体重写、异步生效；一次改 1 行 = 重写一段 10 万行的列文件（77 章 B+ 树原地改页对比强烈）——设计上要**用追加 + 合并树语义替代改写**。
- **ReplacingMergeTree**：同主键多版本并存（version 列决胜负），后台合并时只留最大版本；但合并是异步的——**查询时可能读到多版本**，必须查询层按 (key, max(version)) 去重（或 FINAL，读时合并）——「最终一致读」的兜底要自己写。
- **GMV 翻倍事故**：订单改价 5 次留 5 个版本，忘去重的 sum 把同一笔订单算 5 遍——这是 ReplacingMergeTree 最经典的线上事故，去重必须落在查询模板里而不是「记得的时候」。
- **CollapsingMergeTree**：带 Sign 列（+1 建 / −1 撤），合并时正负对消——状态类数据（库存/余额/在线状态）的经典解；查询 `SUM(sign * value)` 取净值，对消前的中间态也要能算对。
- **两本账守恒**：写入流水账（+1/−1 逐笔）与状态账（净值）必须对平：`count(+1) - count(-1) == 状态行数` 且每笔 −1 都能找到来源 +1——84/85/86 章三本账纪律在列存里的同款实现，对账函数是兜底闸门。
- **删除的正确姿势**：按分区 DROP 是元数据操作（O(1)）；行级 DELETE 走 mutation 重写——**删除量大先想分区设计**（94-04 的分区在这里二次兑现）。
- 易错点：ReplacingMergeTree 查询忘去重（GMV 翻倍）；Collapsing 的 −1 无来源 +1（对账挂起、状态为负）；mutation 当常规手段天天跑（写放大 + 合并风暴）。

**示例代码**
```java
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ReplacingCollapsing {
    /** ReplacingMergeTree：同主键多版本 */
    record OrderVer(String orderId, int version, int amount) {
    }

    /** CollapsingMergeTree：Sign 流水 */
    record SignRow(String key, int sign, int value) {
    }

    public static void main(String[] args) {
        System.out.println("【ReplacingMergeTree：订单 o1 改价 5 次】");
        List<OrderVer> part = new ArrayList<>();
        String[] states = {"下单 100", "改价 90", "改价 80", "优惠 75", "改价 68"};
        int[] amounts = {100, 90, 80, 75, 68};
        for (int v = 1; v <= 5; v++) {
            part.add(new OrderVer("o1", v, amounts[v - 1]));
        }
        System.out.println("  原始查询（未去重）：" + part.size() + " 行 -> ");
        int badGmv = 0;
        for (OrderVer o : part) {
            badGmv += o.amount();
            System.out.println("    v" + o.version() + " amount=" + o.amount() + "（" + states[o.version() - 1] + "）");
        }
        System.out.println("  事故口径 sum(amount)=" + badGmv + " —— 同一笔订单算了 " + part.size() + " 遍（GMV 翻倍事故）");

        Map<String, OrderVer> dedup = new HashMap<>();
        for (OrderVer o : part) {
            OrderVer cur = dedup.get(o.orderId());
            if (cur == null || o.version() > cur.version()) {
                dedup.put(o.orderId(), o); // 查询层按 (key, max(version)) 去重
            }
        }
        OrderVer finalRow = dedup.get("o1");
        System.out.println("  正确口径（key, max(version) 去重）=" + dedup.size() + " 行，amount="
                + finalRow.amount() + "（FINAL 语义等价：读时合并）");

        System.out.println("【CollapsingMergeTree：库存流水】");
        List<SignRow> ledger = new ArrayList<>();
        ledger.add(new SignRow("sku1", 1, 100)); // 入库 100
        ledger.add(new SignRow("sku1", 1, 50));  // 入库 50
        ledger.add(new SignRow("sku1", -1, 100)); // 退货冲正 100
        ledger.add(new SignRow("sku2", -1, 80)); // 异常：无来源的 -1（漏撤）
        Map<String, long[]> net = new HashMap<>(); // key -> [sumSign, sumSignValue]
        for (SignRow r : ledger) {
            long[] st = net.computeIfAbsent(r.key(), k -> new long[2]);
            st[0] += r.sign();
            st[1] += r.sign() * r.value();
        }
        for (Map.Entry<String, long[]> e : net.entrySet()) {
            long stateRows = e.getValue()[0];
            long stateValue = e.getValue()[1];
            boolean ok = stateRows > 0; // 对账：count(+1) - count(-1) 必须 >= 0
            System.out.println("  " + e.getKey() + "：状态行=" + stateRows + "，净值=" + stateValue
                    + (ok ? "（对账通过）" : "（对账失败：count(+)-count(-)<0，存在漏撤或重放！）"));
        }
        System.out.println("  sku1 净值 = 100 + 50 - 100 = 50，流水账与状态账守恒；sku2 被 -1 打穿被对账函数抓住。");

        System.out.println("【mutation 的写放大】");
        int partRows = 10_000;
        int[] columnData = new int[partRows];
        for (int i = 0; i < partRows; i++) {
            columnData[i] = i;
        }
        // 改 1 行：列存 mutation 重写整个 part
        int rewritten = 0;
        int[] copy = new int[partRows];
        for (int i = 0; i < partRows; i++) {
            copy[i] = (i == 5000) ? -1 : columnData[i];
            rewritten++;
        }
        int btreeRows = 100; // B+ 树原地改 1 页（16KB 约 100 行）
        System.out.println("  改 1 行：列存重写 " + rewritten + " 行（整个 part），B+ 树原地改 ~" + btreeRows
                + " 行（1 页）——写放大 " + (rewritten / btreeRows) + " 倍");
        System.out.println("  工程结论：状态流转用 Sign/Version 追加， mutation 留给低频运维并走审批。");
    }
}
```

**课后练习**
1. 实现「FINAL 读时合并」与「后台合并完成后再查」两条路径，对 5 版本订单各算一次 GMV，对比两条路径的扫描行数，并写一条「什么时候必须 FINAL」的规则。
2. 用 CollapsingMergeTree 实现库存流水：入库/出库/盘点冲正全部成对写入；故意丢一笔 −1 让对账函数报错，再实现「从流水重建状态账」的修复程序（85 章盘点差异单同思路）。
3. 思考题：为什么改一行会毁掉整段压缩（改 1 行 → 解压整块 → 重压整块）？从字典与游程编码的块内依赖角度说明，并推导「mutation 频率上限」该怎么估。

### 94-10 批量导入与 CDC 数据链路

**知识点**
- **ClickHouse 害怕小 INSERT**：每次 INSERT 生成一个 part，后台合并追不上就抛 too many parts 拒写——**每秒 ≤1 次、每批 ≥1 万行**是官方推荐；攒批把 10 万次单条 INSERT 变 10 次万行批。
- **part 账是导入的生死账**：part 生成率 vs 合并率——单条 ×1 万/s ≫ 合并上限，必炸；万行批 ×10/s = 10 part/s，四路合并一路就压得住。**导入吞吐的上限由 part 数决定，不是网卡**。
- **CDC 链路四步**：业务库 binlog（28 章 MQ / 78 章事件驱动）→ Kafka 分区缓冲 → 消费端按 (表, 分区) 攒批 → 万行批 INSERT；**逐条转发是反模式**：上游 10 万 TPS 直接打死列存。
- **幂等重跑**：同批次带批次号，Replacing 语义或「已导入集合」去重——Kafka 的 at-least-once（62 章 Offset 三语义）必然重放，导入必须当幂等流水设计；重放后行数守恒、聚合对平，才算导入成功。
- **导入校验三步**：行数守恒（源 N = 去重后 N）、对平校验（导入后聚合 vs 源库聚合，91 章预聚合对平同款）、抽样核对字段——**导入是可对账的流水，不是跑完就完**。
- **冷热分层与 TTL**：热数据（7 天）SSD、冷数据落 HDD/对象存储，TTL 到期整 part 淘汰几乎零成本（46 章数据分层呼应）；分区按天设计让 TTL 与 DROP 都落在整目录上。
- 易错点：微服务逐条 INSERT（part 风暴）；CDC 单条转发；重试不带幂等键（数据翻倍）；分区过细 + 小批次 = part 数爆炸的乘法效应。

**示例代码**
```java
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public class IngestionBatching {
    static final int TOO_MANY_PARTS = 300;   // 合并上限
    static final int MERGE_RATE = 100;       // 后台每秒可消化 part 数

    public static void main(String[] args) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        int messages = 30_000;

        System.out.println("【模式 A：逐条 INSERT】");
        // 1 万条/秒的单条写入：part 生成率 10000/s，合并率 100/s
        int parts = 0, rejected = 0, accepted = 0;
        for (int sec = 0; sec < 3; sec++) {
            for (int i = 0; i < 10_000; i++) {
                parts++; // 每条一个 part
            }
            if (parts > TOO_MANY_PARTS) {
                rejected += parts - TOO_MANY_PARTS;
                accepted += TOO_MANY_PARTS;
                parts = TOO_MANY_PARTS;
            } else {
                accepted += parts;
            }
            parts = Math.max(0, parts - MERGE_RATE);
            System.out.println("  第 " + (sec + 1) + " 秒末：part 数=" + parts
                    + "（生成 10000/s vs 合并 " + MERGE_RATE + "/s）");
        }
        System.out.println("  结果：接受 " + accepted + " 条，拒绝 " + rejected
                + " 条 —— too many parts，导入吞吐被 part 数锁死");

        System.out.println("【模式 B：万行批 + 每秒一批】");
        parts = 0;
        accepted = 0;
        rejected = 0;
        for (int sec = 0; sec < 3; sec++) {
            parts++;               // 一批 = 1 个 part
            accepted += 10_000;    // 1 万行
            parts = Math.max(0, parts - MERGE_RATE);
            System.out.println("  第 " + (sec + 1) + " 秒末：part 数=" + parts
                    + "（生成 1/s，合并随时消化）");
        }
        System.out.println("  结果：接受 " + accepted + " 条，拒绝 " + rejected
                + " 条 —— 同样 1 万行/秒，part 账从崩盘变闲庭信步");

        System.out.println("【幂等重跑：批次重放不翻倍】");
        int batches = 10, rowsPerBatch = 3_000;
        Set<Long> imported = new HashSet<>(); // 已导入集合（Replacing 语义模拟）
        int srcSum = 0, loadedRows = 0, loadedSum = 0;
        for (int b = 0; b < batches; b++) {
            for (int r = 0; r < rowsPerBatch; r++) {
                int amount = rnd.nextInt(1000);
                srcSum += amount;
                imported.add((long) b << 32 | r);
            }
        }
        // 断点重放：第 5~7 批重复投递（Kafka at-least-once 必然发生）
        int replayRows = 0;
        for (int b = 5; b <= 7; b++) {
            for (int r = 0; r < rowsPerBatch; r++) {
                replayRows++;
                long key = (long) b << 32 | r;
                if (imported.contains(key)) {
                    continue; // 幂等：已导入跳过
                }
                imported.add(key);
            }
        }
        loadedRows = imported.size();
        System.out.println("  源头 " + batches + " 批 x " + rowsPerBatch + " 行 = "
                + batches * rowsPerBatch + " 行，重放 3 批共 " + replayRows + " 条重复投递");
        System.out.println("  无幂等会变成 " + (batches * rowsPerBatch + replayRows)
                + " 行（数据翻倍事故），带「已导入集合」后 = " + loadedRows + " 行，守恒="
                + (loadedRows == batches * rowsPerBatch));

        System.out.println("【导入校验】行数守恒=" + (loadedRows == batches * rowsPerBatch)
                + "；聚合对平用「导入后 sum == 源库 sum」在真实链路里再走一遍（91-09 同款）。");
    }
}
```

**课后练习**
1. 实现「异步攒批缓冲区」：容量与时间双阈值（满 1 万行或满 1 秒 flush），灌 5 万条模拟消息，统计两种阈值各触发几次、每批实际行数分布。
2. 设计导入断点续传：批次号递增 + 「已导入批次」持久化，模拟第 7 批失败后进程重启重跑，验证最终行数守恒且源 sum 与载入 sum 对平。
3. 思考题：为什么 Kafka 允许逐条写而 ClickHouse 要求万行批？从「段文件追加成本」与「part 合并成本」的差异推演，并给一条「什么数据适合先落 Kafka 再攒批入列存」的判断。

### 94-11 综合案例：行为分析查询平台端到端

**知识点**
- **场景**：91 章的行为事件（view→click→cart→order 四层）已积累 1 亿条，MySQL 全量漏斗 40 秒，大屏要亚秒——用本章六步搭「列存查询平台」：事件 → 攒批导入 → 明细 MergeTree → 物化视图 → 漏斗/留存查询 → 大屏口径。
- **建模决策回放**：主键 `(day, user)`（天级大屏前缀命中）、宽表冗余 city/category 快照（94-07 零 JOIN）、user 分片（画像点射）、日级物化视图（大屏查聚合态）——每个决策都由本章实验数据背书，不凭感觉。
- **五库分工收口**：交易 MySQL（20/39）、热点 Redis（25/81）、检索 ES（38）、详情评价 MongoDB（93）、大范围聚合 ClickHouse（94）——存储版图至此两侧齐备：OLTP 侧 + OLAP 侧。
- **端到端数字**：10 万模拟事件、万行批导入 part=10 恒定、漏斗/留存明细扫描量、GMV 明细 vs 物化视图两档耗时、对平校验三表一致——案例的每个结论都能在本文件里复算。
- **上线清单**：物化视图历史回填与对平、导入幂等演练（重放 3 批行数守恒）、副本滞后口径脚注、mutation 审批、TTL 冷热分层——照 94-01~94-10 的易错点逐条落成 checklist。
- 易错点：案例最常见翻车是「口径三处不一致」（明细/物化视图/预聚合）——上线前跑一次三表对平，任何一张不齐都不许发版。

**示例代码**
```java
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public class AnalyticsPlatformCase {
    static final int DAYS = 7, USERS = 5000, EVENTS = 100_000;
    static int[] day, user, step, amount, cityId;
    static Map<Integer, long[]> dailyMv = new HashMap<>(); // 日级物化视图: [gmv, orders]
    static long SINK;

    /** 事件权重递减：view 50% / click 25% / cart 15% / order 10%，产出真实形状的漏斗 */
    static int weightedStep(ThreadLocalRandom rnd) {
        double w = rnd.nextDouble();
        return w < 0.5 ? 0 : w < 0.75 ? 1 : w < 0.9 ? 2 : 3;
    }

    public static void main(String[] args) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();

        // 1) 事件生成（91-01 schema 通过后的合法事件），按天写入模拟主键 (day,user) 排序；
        //    每个用户有随机粘性 s∈[0.75,1.0]，第 d 天活跃概率 ≈ s×0.9^d（自然流失，留出真实留存曲线）
        day = new int[EVENTS];
        user = new int[EVENTS];
        step = new int[EVENTS];
        amount = new int[EVENTS];
        cityId = new int[EVENTS];
        java.util.List<java.util.Set<Integer>> active = new java.util.ArrayList<>();
        for (int d = 0; d < DAYS; d++) {
            java.util.Set<Integer> set = new HashSet<>();
            for (int u = 0; u < USERS; u++) {
                double stick = 0.75 + rnd.nextDouble() * 0.25;
                if (rnd.nextDouble() < stick * Math.pow(0.9, d)) {
                    set.add(u);
                }
            }
            active.add(set);
        }
        int idx = 0;
        for (int d = 0; d < DAYS; d++) {
            java.util.List<Integer> pool = new java.util.ArrayList<>(active.get(d));
            for (int k = 0; k < EVENTS / DAYS && idx < EVENTS && !pool.isEmpty(); k++, idx++) {
                day[idx] = d;
                user[idx] = pool.get(rnd.nextInt(pool.size()));
                step[idx] = weightedStep(rnd); // 0 view 1 click 2 cart 3 order（权重递减）
                amount[idx] = step[idx] == 3 ? 10 + rnd.nextInt(2000) : 0;
                cityId[idx] = rnd.nextInt(30);
            }
        }
        while (idx < EVENTS) { // 余量归入最后一天
            day[idx] = DAYS - 1;
            user[idx] = rnd.nextInt(USERS);
            step[idx] = weightedStep(rnd);
            amount[idx] = step[idx] == 3 ? 10 + rnd.nextInt(2000) : 0;
            cityId[idx] = rnd.nextInt(30);
            idx++;
        }

        // 2) 万行批导入 + 物化视图同步聚合（写时算）
        int batches = EVENTS / 10_000;
        int parts = batches; // 每批 1 个 part
        for (int i = 0; i < EVENTS; i++) {
            if (step[i] == 3) {
                long[] st = dailyMv.computeIfAbsent(day[i], k -> new long[2]);
                st[0] += amount[i];
                st[1]++;
            }
        }
        System.out.println("【导入账】" + EVENTS + " 条分 " + batches + " 批（1 万行/批），part 数=" + parts
                + "（恒定不涨，94-10 的账）");

        // 3) 漏斗查询：明细只扫 day=6 一个分区（分区裁剪）
        int from = -1, to = -1;
        for (int i = 0; i < EVENTS; i++) {
            if (day[i] == 6) {
                if (from < 0) {
                    from = i;
                }
                to = i;
            }
        }
        long st = System.nanoTime();
        Map<Integer, Integer> maxStep = new HashMap<>();
        int scanned = to - from + 1;
        for (int i = from; i <= to; i++) {
            maxStep.merge(user[i], step[i], Math::max);
        }
        int[] funnel = new int[4];
        for (int ms : maxStep.values()) {
            for (int k = 0; k <= ms; k++) {
                funnel[k]++;
            }
        }
        long funnelNs = System.nanoTime() - st;
        System.out.println("【漏斗（day=6）】扫 " + scanned + "/" + EVENTS + " 行（分区裁剪 "
                + String.format("%.0f%%", 100.0 * scanned / EVENTS) + "），耗时 " + funnelNs / 1000 + " us");
        System.out.println("  view=" + funnel[0] + " click=" + funnel[1] + " cart=" + funnel[2]
                + " order=" + funnel[3] + "，转化率 view->order="
                + String.format("%.1f%%", 100.0 * funnel[3] / funnel[0]));

        // 4) GMV 两档：明细查时算 vs 物化视图写时算
        st = System.nanoTime();
        long gmvDetail = 0, ordersDetail = 0;
        for (int i = 0; i < EVENTS; i++) {
            if (step[i] == 3) {
                gmvDetail += amount[i];
                ordersDetail++;
            }
        }
        long detailNs = System.nanoTime() - st;
        st = System.nanoTime();
        long gmvMv = 0, ordersMv = 0;
        for (long[] s : dailyMv.values()) {
            gmvMv += s[0];
            ordersMv += s[1];
        }
        long mvNs = System.nanoTime() - st;
        System.out.println("【GMV 两档】明细全扫 " + EVENTS + " 行 " + detailNs / 1000 + " us | "
                + "物化视图 " + dailyMv.size() + " 行聚合态 " + mvNs / 1000 + " us");
        System.out.println("  对平：GMV " + gmvMv + "==" + gmvDetail + " -> " + (gmvMv == gmvDetail)
                + "；订单数 " + ordersMv + "==" + ordersDetail + " -> " + (ordersMv == ordersDetail));

        // 5) 留存 cohort（91-04 口径）：首访日在 day0 的用户后续 6 天活跃
        int[] firstDay = new int[USERS];
        java.util.Arrays.fill(firstDay, -1);
        for (int i = 0; i < EVENTS; i++) {
            if (firstDay[user[i]] < 0 || day[i] < firstDay[user[i]]) {
                firstDay[user[i]] = day[i];
            }
        }
        Set<Integer> cohort = new HashSet<>();
        for (int u = 0; u < USERS; u++) {
            if (firstDay[u] == 0) {
                cohort.add(u);
            }
        }
        boolean[][] seen = new boolean[DAYS][USERS];
        for (int i = 0; i < EVENTS; i++) {
            seen[day[i]][user[i]] = true;
        }
        StringBuilder retLine = new StringBuilder();
        for (int d = 0; d < DAYS; d++) {
            int act = 0;
            for (int u : cohort) {
                if (seen[d][u]) {
                    act++;
                }
            }
            SINK += act;
            retLine.append("D").append(d).append("=")
                    .append(String.format("%.0f%%", 100.0 * act / cohort.size())).append(" ");
        }
        System.out.println("【留存】cohort(day0)=" + cohort.size() + " 人：" + retLine);

        // 6) 用户点查：user 分片路由（94-08 结论复用）
        int targetShard = (int) (((1234 * 0x9E3779B97F4A7C15L) >>> 40) % 3);
        int shardRows = 0;
        for (int i = 0; i < EVENTS; i++) {
            if ((int) (((user[i] * 0x9E3779B97F4A7C15L) >>> 40) % 3) == targetShard) {
                shardRows++;
            }
        }
        System.out.println("【画像点查】user=1234：user 分片点射 1/3 分片（扫 " + shardRows
                + " 行）vs day 分片广播 3/3（扫 " + EVENTS + " 行）");

        // 7) 一页纸决策表
        System.out.println("【决策表】");
        System.out.println("  主键 (day,user)  -> 天级查询裁剪到 1/7 分区，漏斗扫 " + scanned + " 行");
        System.out.println("  宽表冗余快照列   -> 漏斗/GMV/留存全程 0 次 JOIN");
        System.out.println("  日级物化视图     -> 大屏 GMV 查 " + dailyMv.size() + " 行聚合态，对平通过");
        System.out.println("  user_id 分片     -> 画像查询点射，扫描量 " + shardRows + " 行");
        System.out.println("  万行批导入       -> part=" + parts + " 恒定，重放幂等（94-10）");
        System.out.println("  五库分工         -> 交易 MySQL | 热点 Redis | 检索 ES | 半结构化 MongoDB | 分析 ClickHouse");
        System.out.println("  SINK=" + SINK + "（结果已消费，防死代码消除）");
    }
}
```

**课后练习**
1. 给案例补上「三出口对平」：明细直算、日级物化视图、按渠道物化视图三个口径同时输出 GMV/订单数/UV，任何不一致即打印告警并定位到差异维度（87-10 三出口纪律同款）。
2. 把漏斗查询扩展为「任意两步转化」（参数化 step 起止），对比「逐日扫明细」与「先物化视图取日聚合再补明细」两种实现的行为数差异，说明什么时候预聚合不够用。
3. 思考题：给平台加「15 分钟漏斗环比跌 30% 告警」（91-08），物化视图粒度选分钟级还是小时级？从告警延迟 × 存储成本 × part 数三个维度论证你的选择。

## 本章综合练习

### 综合题：行为分析查询平台的列式落地

**场景**

承接第 91 章的行为事件与第 93 章的存储分工之后，公司存储版图还差分析侧：浏览/点击/加购/下单四层事件已积累 1 亿条，MySQL 跑一次全量漏斗要 40 秒，经营大屏要求亚秒级，画像圈选要求点射不广播，导入链路要求可对账、可断点重跑。要求给出 ClickHouse 落地方案：建模、编码、预聚合、导入与分片架构，并用验证数据支撑每个决策。

**呼应**

列存引擎补齐分析侧存储版图：交易归 MySQL、热点归 Redis、检索归 ES、半结构化归 MongoDB、大范围聚合归 ClickHouse。

**任务**
1. 建模：设计事件明细表的分区（按天）与主键（(date, user_id) 或 (user_id, date)），对「某用户全史」与「某天全站漏斗」两个典型查询分别推演「分区→主键→granule」三层裁剪的扫描量，并说明宽表冗余 city/category 快照列的依据（94-04/94-07）。
2. 编码：对 event_name（低基数）、city（中基数）、ts（时间）、user_id（高基数）四列分别选择字典/RLE/Delta/不压缩，估算 1 亿行的压缩后大小与解压代价，说明压缩账要同时记磁盘节省与 CPU 成本（94-03）。
3. 加速：设计日级物化视图（GMV、订单数、UV），写清可加指标（sum/count）与非可加指标（uniq）的处理差异，并给出「历史回填 + 对平校验」的完整步骤（94-06）。
4. 链路：画出 CDC → 攒批 → 幂等导入的时序，算 part 生成率与合并率的账，说明「万行批 + 每秒一批」如何避免 too many parts，断点重跑如何保证行数守恒（94-10）。
5. 架构：给出五库分工图（MySQL/Redis/ES/MongoDB/ClickHouse）与分片键论证（user_id vs 日期按高基数、低突变、查询常带三条件打分），量化广播与点射两种形态的扫描/网络代价，并在报表脚注写明副本滞后口径（94-08）。

**验收清单**
- [ ] 每个建模决策都能用「分区→主键→granule」三层裁剪算出扫描量，而不是凭感觉说快。
- [ ] 四列编码选择附基数与压缩率数据，压缩账里同时出现磁盘节省与解压 CPU。
- [ ] 物化视图区分可加/非可加指标，UV 走 uniqState/uniqMerge 且误差在理论范围，历史回填后与明细对平。
- [ ] 导入链路有幂等键与断点续传设计，part 账（生成率 vs 合并率）有数字，重跑后行数守恒。
- [ ] 分片键三条件论证完整，广播与点射两种形态的扫描/网络代价都量化。
- [ ] 五库分工图完整，且每个库都写清「不做什么」（ClickHouse 不做行级改写与事务）。

## 本章关联
- 承接自：第20章 MySQL、第39章 分库分表、第42章 可观测性、第43章 实时计算、第46章 湖仓一体、第63章 维度建模、第91章 行为分析
- 铺垫：无（本章为收官章）
- 呼应：列存引擎补齐分析侧存储版图：交易归 MySQL、热点归 Redis、检索归 ES、半结构化归 MongoDB、大范围聚合归 ClickHouse。
