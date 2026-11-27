/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 67-01
 * 课名：GeoHash 编码与九宫格邻居
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】实现 GeoHash 编码（base32），给定经纬度输出指定精度的编码，并计算上下左右与四个对角共 8 个邻居编码，说明跨格边界为什么要查邻居。
 *   - 【考核点】二分区间编码、base32 映射、邻域偏移、边界说明
 *   - 【易错点】经纬度顺序写反；精度位数与网格大小对应错；只查中心格导致漏点
 *   - 【提示】经度先、纬度后交替二分；邻居用“中心坐标 ± 一个小步长”重新编码得到；步长按精度取近似值
 * ============================================================
 */

package com.heima.practice.enterprise;

// ==================== 示例代码 ====================

public class GeohashNeighbors {
    static final String BASE32 = "0123456789bcdefghjkmnpqrstuvwxyz";

    static String encode(double lat, double lng, int precision) {
        double latMin = -90.0;
        double latMax = 90.0;
        double lngMin = -180.0;
        double lngMax = 180.0;
        boolean evenBit = true;
        int bit = 0;
        int ch = 0;
        StringBuilder hash = new StringBuilder();
        while (hash.length() < precision) {
            if (evenBit) {
                double mid = (lngMin + lngMax) / 2;
                if (lng >= mid) {
                    ch = (ch << 1) | 1;
                    lngMin = mid;
                } else {
                    ch = ch << 1;
                    lngMax = mid;
                }
            } else {
                double mid = (latMin + latMax) / 2;
                if (lat >= mid) {
                    ch = (ch << 1) | 1;
                    latMin = mid;
                } else {
                    ch = ch << 1;
                    latMax = mid;
                }
            }
            evenBit = !evenBit;
            bit++;
            if (bit == 5) {
                hash.append(BASE32.charAt(ch));
                bit = 0;
                ch = 0;
            }
        }
        return hash.toString();
    }

    public static void main(String[] args) {
        double lat = 39.9042;
        double lng = 116.4074;
        System.out.println("中心点 geohash(7)：" + encode(lat, lng, 7));

        double step = 0.0012;
        double[][] offsets = {
                {0, 0}, {step, 0}, {-step, 0}, {0, step}, {0, -step},
                {step, step}, {step, -step}, {-step, step}, {-step, -step}};
        StringBuilder neighbors = new StringBuilder();
        for (double[] offset : offsets) {
            neighbors.append(encode(lat + offset[0], lng + offset[1], 7)).append(' ');
        }
        System.out.println("九宫格编码：" + neighbors);

        String center = encode(lat, lng, 7);
        int samePrefix = 0;
        for (double[] offset : offsets) {
            if (encode(lat + offset[0], lng + offset[1], 7).substring(0, 4).equals(center.substring(0, 4))) {
                samePrefix++;
            }
        }
        System.out.println("前 4 位与中心相同的邻居数：" + samePrefix + "（越靠边界越少，所以必须查邻居）");
        System.out.println("结论：geohash 前缀代表网格，网格边界处的点会被拆到相邻格里，查询要扫九宫格");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把精度从 7 改成 5，重算九宫格，说明精度位数与网格边长（约 4.9km vs 153m）的对应关系。
 * 2. 用“前缀匹配”做范围查询：给定中心点与半径，估算需要扫描的格子数量并写出筛选逻辑。
 * 3. 挑战：对比 geohash 与 R 树：从“前缀可索引”“边界漏点”“动态更新”三个角度给出选型结论。
 * ============================================================
 */
