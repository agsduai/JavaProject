/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：84-08
 * 课名：签收验证与虚假签收识别
 * ------------------------------------------------------------
 * 知识点：
 *   - **签收不是终点，可信的签收才是**：**未派送先签收、秒签、远距离签、批量同秒签**是虚假签收的四个典型形态，**每一个都能用数据规则抓出来**。
 *   - **规则要打分而不是一票否决**：**单条规则都有误伤面（门卫代收就是秒签、驿站就是远距离）**，**多条规则叠加过阈值才判**，**中间分数进观察名单而不是直接拉黑**。
 *   - **证据链决定申诉成败**：**判虚假必须同时给出「缺什么节点、签收时刻、GPS 距离、是否白名单」四要素**——**只有分数没有证据的处罚，快递员申诉一定赢**。
 *   - **妥投率有两个口径**：**签收率（节点到了）与无虚假妥投率（节点到了且可信）**，**对外汇报必须用后者**，**否则虚假签收会把服务分刷上去**。
 *   - **观察名单是缓冲带**：**分数不到虚假但有可疑特征的快递员进观察**，**累计再犯才升级**——**直接判死会把「真实送达但录入晚」的正常单误杀**。
 *   - 易错点：用签收 GPS 距离一票否决（驿站本来就近 5km）；阈值写死不看业务类型（生鲜必须秒签）；批量点签没按「快递员 + 时间窗 + 坐标」聚合就抓不到。
 * ============================================================
 */

package com.heima.ch84;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DeliveryProof {
    // signType: SELF 本人 / STATION 驿站 / LOCKER 快递柜 / GUARD 门卫代收
    record Delivery(String id, String courier, String dispatch, String sign,
                    int gpsM, String signType, boolean stationWhite) {
        int minutes(String t) {                      // "08:10" -> 分钟数
            return Integer.parseInt(t.substring(0, 2)) * 60 + Integer.parseInt(t.substring(3));
        }
    }

    record Scored(Delivery d, boolean r1, boolean r2, boolean r3, boolean r4, int total) {
        String grade() {
            if (total >= 60) {
                return "虚假嫌疑";
            }
            if (total >= 30) {
                return "观察";
            }
            return "正常";
        }
    }

    static final int R1_WEIGHT = 40;    // 派送到签收 < 5 分钟
    static final int R2_WEIGHT = 30;    // GPS > 2000m 且非白名单驿站
    static final int R3_WEIGHT = 70;    // 派送节点缺失直接签收
    static final int R4_WEIGHT = 15;    // 同快递员 5 分钟内同坐标签收 >= 5 单

    public static void main(String[] args) {
        List<Delivery> deliveries = List.of(
                new Delivery("D1", "C1", "08:10", "08:16", 300, "SELF", false),
                new Delivery("D2", "C1", "08:18", "08:18", 800, "SELF", false),
                new Delivery("D3", "C1", null, "09:00", 100, "SELF", false),
                new Delivery("D4", "C1", "09:30", "09:40", 3500, "STATION", true),
                new Delivery("D5", "C2", "09:31", "09:34", 3200, "SELF", false),
                new Delivery("D6", "C2", "10:00", "10:01", 150, "GUARD", false),
                new Delivery("D7", "C2", "10:00", "10:01", 150, "GUARD", false),
                new Delivery("D8", "C2", "10:00", "10:01", 150, "GUARD", false),
                new Delivery("D9", "C2", "10:00", "10:01", 150, "GUARD", false),
                new Delivery("D10", "C2", "10:00", "10:01", 150, "GUARD", false),
                new Delivery("D11", "C2", "10:30", "10:55", 400, "LOCKER", false),
                new Delivery("D12", "C2", "14:00", "14:20", 900, "SELF", false));

        System.out.println("【1. 12 单派送数据（派送时刻 / 签收时刻 / GPS 距离 / 签收类型）】");
        for (Delivery d : deliveries) {
            System.out.printf("  %-4s 快递员 %s  派送 %-5s  签收 %-5s  GPS %5dm  %-7s 驿站白名单 %s%n",
                    d.id(), d.courier(),
                    d.dispatch() == null ? "（缺）" : d.dispatch(), d.sign(), d.gpsM(),
                    typeName(d.signType()), d.stationWhite() ? "是" : "否");
        }

        Map<String, Integer> batch = countBatch(deliveries);
        List<Scored> scored = new ArrayList<>();
        for (Delivery d : deliveries) {
            scored.add(score(d, batch));
        }

        System.out.println();
        System.out.println("【2. 逐单打分：R1 秒签 / R2 远距 / R3 缺派送 / R4 批量点签】");
        System.out.printf("  %-4s  %s  %s  %s  %s  %s  %s%n",
                "单号", "R1(40)", "R2(30)", "R3(70)", "R4(15)", "总分", "判级");
        for (Scored s : scored) {
            System.out.printf("  %-4s  %-6s  %-6s  %-6s  %-6s  %3d   %s%n",
                    s.d().id(),
                    s.r1() ? "命中" : "-", s.r2() ? "命中" : "-",
                    s.r3() ? "命中" : "-", s.r4() ? "命中" : "-",
                    s.total(), s.grade());
        }

        System.out.println();
        System.out.println("【3. 判级清单：虚假嫌疑 / 观察 / 正常】");
        int fake = 0;
        int watch = 0;
        int normal = 0;
        for (Scored s : scored) {
            switch (s.grade()) {
                case "虚假嫌疑" -> fake++;
                case "观察" -> watch++;
                default -> normal++;
            }
        }
        System.out.printf("  虚假嫌疑 %d 单（>=60 分，转人工裁决）：%s%n", fake, idsOf(scored, "虚假嫌疑"));
        System.out.printf("  观察 %d 单（30~59 分，进观察名单）：%s%n", watch, idsOf(scored, "观察"));
        System.out.printf("  正常 %d 单（<30 分）：%s%n", normal, idsOf(scored, "正常"));
        System.out.println("  单条规则都只给 15~70 分：门卫秒签（R1=40）和驿站远距（R2=30）单独都不判死，叠加过线才升级。");

        System.out.println();
        System.out.println("【4. 证据链：判虚假必须给出可申诉的四要素】");
        for (Scored s : scored) {
            if (!s.grade().equals("虚假嫌疑")) {
                continue;
            }
            List<String> ev = new ArrayList<>();
            if (s.r3()) {
                ev.add("派送节点缺失，未派送直接签收");
            }
            if (s.r1()) {
                ev.add("派送 " + s.d().dispatch() + " -> 签收 " + s.d().sign()
                        + "，间隔 " + (s.d().minutes(s.d().sign()) - s.d().minutes(s.d().dispatch())) + " 分钟（<5）");
            }
            if (s.r2()) {
                ev.add("签收 GPS 距收货地址 " + s.d().gpsM() / 1000.0 + "km 且非白名单驿站");
            }
            System.out.printf("  %s（%d 分）证据：%s%n", s.d().id(), s.total(), String.join("；", ev));
        }
        System.out.println("  有证据才能处罚：快递员拿照片、轨迹回放就能申诉，规则错误能被纠回来。");

        System.out.println();
        System.out.println("【5. 妥投率两个口径：「签收了」不等于「妥投了」】");
        int total = scored.size();
        int signed = total;
        int trusted = normal + watch;         // 观察单暂计可信，复核不通过再扣
        System.out.printf("  签收率（节点口径）：        %d/%d = %.1f%%%n", signed, total, signed * 100.0 / total);
        System.out.printf("  无虚假妥投率（可信口径）：  %d/%d = %.1f%%（虚假嫌疑 %d 单不计入）%n",
                trusted, total, trusted * 100.0 / total, fake);
        System.out.printf("  两个口径差 %.1f 个百分点 —— 差的就是「数据可信度」，对外服务分必须用可信口径%n",
                signed * 100.0 / total - trusted * 100.0 / total);
        System.out.println("  观察名单是缓冲带：C2 的 5 单批量点签只进观察，累计再犯才升级，避免误伤「真实送达但录入晚」。");
    }

    static Scored score(Delivery d, Map<String, Integer> batch) {
        boolean r1 = d.dispatch() != null
                && d.minutes(d.sign()) - d.minutes(d.dispatch()) < 5;
        boolean r2 = d.gpsM() > 2000 && !(d.signType().equals("STATION") && d.stationWhite());
        boolean r3 = d.dispatch() == null;
        boolean r4 = batch.getOrDefault(d.id(), 0) > 0;
        int total = (r1 ? R1_WEIGHT : 0) + (r2 ? R2_WEIGHT : 0) + (r3 ? R3_WEIGHT : 0) + (r4 ? R4_WEIGHT : 0);
        return new Scored(d, r1, r2, r3, r4, total);
    }

    // 批量点签：同一快递员、同一 5 分钟窗、同一坐标，签收 >= 5 单
    static Map<String, Integer> countBatch(List<Delivery> deliveries) {
        Map<String, List<Delivery>> groups = new LinkedHashMap<>();
        for (Delivery d : deliveries) {
            String bucket = d.courier() + "|" + (d.minutes(d.sign()) / 5) + "|" + d.gpsM();
            groups.computeIfAbsent(bucket, k -> new ArrayList<>()).add(d);
        }
        Map<String, Integer> flagged = new LinkedHashMap<>();
        for (List<Delivery> g : groups.values()) {
            if (g.size() >= 5) {
                for (Delivery d : g) {
                    flagged.put(d.id(), g.size());
                }
            }
        }
        return flagged;
    }

    static String idsOf(List<Scored> scored, String grade) {
        StringBuilder sb = new StringBuilder();
        for (Scored s : scored) {
            if (s.grade().equals(grade)) {
                if (sb.length() > 0) {
                    sb.append(" ");
                }
                sb.append(s.d().id());
            }
        }
        return sb.length() == 0 ? "（无）" : sb.toString();
    }

    static String typeName(String t) {
        return switch (t) {
            case "SELF" -> "本人签收";
            case "STATION" -> "驿站代收";
            case "LOCKER" -> "快递柜";
            default -> "门卫代收";
        };
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把 R1 的阈值从 5 分钟收紧到 3 分钟，重算判级，观察哪些单从正常掉进观察、判级比例怎么变。
 * 2. 给驿站白名单加距离上限（白名单驿站也要求 GPS < 5km），重算 D4，说明这条补充规则防的是什么。
 * 3. 思考题：快递员批量点签有时是「真实送达但来不及逐单录」，把这些人全判虚假会误伤谁？申诉机制应该要求什么证据？
 * ============================================================
 */
