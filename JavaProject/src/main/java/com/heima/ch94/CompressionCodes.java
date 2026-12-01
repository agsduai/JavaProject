/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：94-03
 * 课名：压缩编码三件套：字典、RLE、Delta
 * ------------------------------------------------------------
 * 知识点：
 *   - **列存第二个红利：一列内取值高度相似**——低基数字段（event_name 就 8 个值）用**字典编码**：值表 + 紧凑 id 数组，原始 6 字节字符串压成 1 字节 id。
 *   - **RLE（游程编码）**：连续同值段压成「值 + 次数」——排序后的状态列、日期列天然长游程；**游程长度用可变长整数**，短游程不亏太多。
 *   - **Delta 编码**：时间戳/自增 ID 相邻差值很小，存首值 + 差值数组再**位打包**——8 字节时间戳常压到 1~2 字节；39 章雪花 ID、93 章 ObjectId 的「天然有序」在这里都能吃上红利。
 *   - **按列基数选编码**：基数 ≤ 几百 → 字典；排序后游程长 → RLE；单调 → Delta；**高基数（user_id、URL）谁都不讨好，留原始或上通用压缩**——编码选择是决策不是信仰。
 *   - **真实引擎的对应物**：ClickHouse 的 `LowCardinality(T)` 就是字典编码、`DoubleDelta/T64` 就是 Delta 家族、热数据用 LZ4、冷数据用 ZSTD 通用压缩兜底——编码在写入时按列自动选择，迷你实现与真实引擎一一对得上。
 *   - **压缩不只是省盘**：解压后的块直接进向量化计算，压缩让「磁盘→内存→CPU 缓存」每一级的有效带宽都翻倍——扫描快的一半功劳在编码（94-02/94-05 连起来看）。
 *   - 与已学章节的呼应：ch46 Parquet 的字典/RLE、ch92 位图与人群包压缩「0/1 压 1 bit、稀疏存数组、稠密存位图」——都是「按数据形态选表示法」。
 *   - 易错点：给高基数列建字典（字典膨胀 + 构建慢）；忘记字典 id 只在单个 part 内有效（part 合并要重建字典）；只看压缩率不看解压 CPU—— archival 压缩(如 ZSTD 高档)适合冷数据，热数据要选解压快的。
 * ============================================================
 */

package com.heima.ch94;

// ==================== 示例代码 ====================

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

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给字典编码实现「part 合并」：两份各自独立的字典与 id 数组，合并成一份新字典并重映射 id，统计合并前后字节变化，说明为什么字典 id 不能跨 part 直接比较。
 * 2. 对同一列分别做 RLE 与字典编码，推导「平均游程 × 值宽度」与「基数 × id 宽度」哪个更小的判定式，并用 3 个不同基数的列验证结论。
 * 3. 思考题：Delta 编码为什么必须配合位打包才能吃到红利？只存定长 8 字节差值能省多少？举一个「差值分布突变」导致退化 4 字节的场景。
 * ============================================================
 */

