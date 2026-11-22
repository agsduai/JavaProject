/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：84-04
 * 课名：包装计费与运费模板
 * ------------------------------------------------------------
 * 知识点：
 *   - **运费模板只有「区域组 × 计费规则」两个维度**：**区域组把省打包**，**计费规则只有首重 + 续重 + 附加费三件东西**——**再复杂的报价也是这三件的组合**。
 *   - **计费重取「实重与体积重的较大者」**：**体积重 = 长×宽×高(cm) ÷ 6000**，**羽绒被这类轻抛货实重 1.8kg 能按 24kg 计费**——**大促前必须把轻抛货的报价算清**。
 *   - **进位方向永远向上**：**不足 1kg 进 1kg、不足 0.5kg 进 0.5kg**——**向下进位承运商亏损，向上进位用户吃亏，规则必须公示**。
 *   - **地址匹配要有兜底**：**省 → 区域组匹配不到时用「默认模板」并打标人工复核**，**不能报错拒单**——**地址库永远比现实滞后**。
 *   - **免邮门槛要排除偏远区域组**：**偏远件运费比商品毛利还高**，**全量免邮会把运费补贴变成主要成本**。
 *   - 易错点：体积重用浮点算出现 19.99999；续重按实重算忘了取整；模板改了把老订单一起重算；偏远附加费忘了叠加；免邮判的是原价不是应付。
 * ============================================================
 */

package com.heima.ch84;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class FreightCalc {
    record Zone(String name, Set<String> provinces, long firstFen, long addPerKgFen,
                long surchargeFen, boolean freeShippingAllowed) {
    }

    record Parcel(String id, String desc, int weightG, int lenCm, int widCm, int hgtCm) {
        // 体积重(kg) = 长×宽×高(cm) / 6000，换算成克即 / 6
        int volumeWeightG() {
            return lenCm * widCm * hgtCm / 6;
        }

        int billingG() {
            return Math.max(weightG, volumeWeightG());
        }
    }

    static String yuan(long fen) {
        return String.format("%.2f", fen / 100.0);
    }

    // 计费重量：进位方向永远向上（整 kg 档）
    static int billingKg(Parcel p) {
        return (p.billingG() + 999) / 1000;
    }

    static long freight(Zone zone, int kg) {
        long base = zone.firstFen() + (long) (kg - 1) * zone.addPerKgFen();
        return base + zone.surchargeFen();
    }

    public static void main(String[] args) {
        Map<String, Zone> zones = new LinkedHashMap<>();
        zones.put("华东", new Zone("华东", Set.of("上海市", "江苏省", "浙江省", "安徽省"),
                600, 100, 0, true));
        zones.put("华北", new Zone("华北", Set.of("北京市", "天津市", "河北省"),
                800, 200, 0, true));
        zones.put("偏远", new Zone("偏远", Set.of("新疆维吾尔自治区", "西藏自治区", "青海省", "甘肃省"),
                1500, 600, 500, false));
        Zone fallback = new Zone("默认", Set.of(), 1000, 300, 0, true);

        System.out.println("【1. 运费模板：区域组 × 首重 / 续重 / 附加费】");
        for (Zone z : zones.values()) {
            System.out.printf("  %-4s 首重 1kg %s，续重 %s/kg%s%s  免邮 %s%n",
                    z.name(), yuan(z.firstFen()), yuan(z.addPerKgFen()),
                    z.surchargeFen() > 0 ? "，附加费 " + yuan(z.surchargeFen()) : "",
                    "            ",
                    z.freeShippingAllowed() ? "允许" : "不允许");
        }
        System.out.printf("  %-4s 首重 1kg %s，续重 %s/kg（地址库没匹配上时的保底价）%n",
                fallback.name(), yuan(fallback.firstFen()), yuan(fallback.addPerKgFen()));

        System.out.println();
        System.out.println("【2. 地址 → 区域组匹配（含兜底）】");
        for (String province : List.of("浙江省", "河北省", "甘肃省", "月球省")) {
            Zone hit = null;
            for (Zone z : zones.values()) {
                if (z.provinces().contains(province)) {
                    hit = z;
                    break;
                }
            }
            if (hit != null) {
                System.out.printf("  %-10s -> %-4s（首重 %s，续重 %s/kg）%n",
                        province, hit.name(), yuan(hit.firstFen()), yuan(hit.addPerKgFen()));
            } else {
                System.out.printf("  %-10s -> %-4s（首重 %s），打标「地址待人工复核」%n",
                        province, fallback.name(), yuan(fallback.firstFen()));
            }
        }
        System.out.println("  兜底不是报错拒单：地址库永远比现实滞后，保底价 + 人工复核比丢单便宜。");

        System.out.println();
        System.out.println("【3. 计费重：实重 vs 体积重，取大者】");
        List<Parcel> parcels = List.of(
                new Parcel("P1", "洗衣液 2 瓶", 3400, 40, 30, 20),
                new Parcel("P2", "手机壳", 600, 20, 15, 10),
                new Parcel("P3", "实木书桌", 8000, 60, 50, 40),
                new Parcel("P4", "羽绒被（轻抛货）", 1800, 70, 50, 40));
        System.out.printf("  %-3s %-14s %9s %12s %10s%n", "包裹", "内容", "实重", "体积重", "计费重");
        for (Parcel p : parcels) {
            System.out.printf("  %-3s %-14s %8.1fkg %11.2fkg %9dkg%n",
                    p.id(), p.desc(), p.weightG() / 1000.0,
                    p.volumeWeightG() / 1000.0, billingKg(p));
        }
        System.out.println("  羽绒被实重 1.8kg、体积重 23.33kg -> 计费 24kg：轻抛货按实重报价必亏，按体积重报才算得平。");

        System.out.println();
        System.out.println("【4. 运费计算：进位向上 + 续重 + 附加费】");
        String[] dest = {"浙江省", "浙江省", "甘肃省", "浙江省"};
        for (int i = 0; i < parcels.size(); i++) {
            Parcel p = parcels.get(i);
            Zone z = zones.getOrDefault(zoneName(dest[i], zones), fallback);
            int kg = billingKg(p);
            long f = freight(z, kg);
            System.out.printf("  %s %s -> %s：%dkg = 首重 %s + 续重 %dkg × %s%s = %s%n",
                    p.id(), p.desc(), z.name(), kg, yuan(z.firstFen()), kg - 1,
                    yuan(z.addPerKgFen()),
                    z.surchargeFen() > 0 ? " + 附加费 " + yuan(z.surchargeFen()) : "",
                    yuan(f));
        }

        System.out.println();
        System.out.println("【5. 计费档位粗细：整 kg 档 vs 0.5kg 档（2.3kg 包裹发华东）】");
        int kg = 3;                                  // 整 kg 档：2.3 进位成 3
        long perKg = 100;
        long halfKgPrice = 60;
        long perKgFee = zones.get("华东").firstFen() + (kg - 1) * perKg;
        int halfSteps = (int) Math.ceil((2.3 - 1) / 0.5);   // 续 1.3kg = 3 个 0.5kg 档
        long halfFee = zones.get("华东").firstFen() + halfSteps * halfKgPrice;
        System.out.printf("  整 kg 档：首重 %s + 续 %d 档 × %s = %s%n",
                yuan(zones.get("华东").firstFen()), kg - 1, yuan(perKg), yuan(perKgFee));
        System.out.printf("  0.5kg 档：首重 %s + 续 %d 档 × %s = %s（细档让用户少付 %s）%n",
                yuan(zones.get("华东").firstFen()), halfSteps, yuan(halfKgPrice),
                yuan(halfFee), yuan(perKgFee - halfFee));
        System.out.println("  档位越细用户越划算、承运商核算越贵——同一系统内只能选一种并公示。");

        System.out.println();
        System.out.println("【6. 免邮门槛：华东/华北满 99 包邮，偏远永远不免】");
        long[] payables = {12000, 9800};
        for (long payable : payables) {
            boolean free = payable >= 9900;
            System.out.printf("  应付 %s 元发华东：%s（运费 %s）%n", yuan(payable),
                    free ? "免邮" : "不免邮", free ? "0.00" : yuan(zones.get("华东").firstFen()));
        }
        long remotePayable = 20000;
        System.out.printf("  应付 %s 元发甘肃：%s（偏远组不免邮，照收 %s）%n",
                yuan(remotePayable), "不免邮",
                yuan(freight(zones.get("偏远"), billingKg(parcels.get(2)))));
        System.out.println("  偏远件的运费常常比商品毛利还高：免邮规则必须把偏远区域组排除在外。");
    }

    static String zoneName(String province, Map<String, Zone> zones) {
        for (Map.Entry<String, Zone> e : zones.entrySet()) {
            if (e.getValue().provinces().contains(province)) {
                return e.getKey();
            }
        }
        return "默认";
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 新增「首重 3kg」模板：3kg 内统一 8 元，验证 2.8kg 与 3.2kg 两个包裹的运费跳变点在哪里。
 * 2. 把体积重系数从 6000 改成 9000，重算 P3 与羽绒被的计费重，说明哪种货受影响最大。
 * 3. 思考题：免邮门槛按「应付金额」判时，用户下单 99 元免邮后又部分退货到 90 元，运费要不要追回？追回的话从哪笔退款里扣？
 * ============================================================
 */
