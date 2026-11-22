/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：84-06
 * 课名：电子面单与地址结构化
 * ------------------------------------------------------------
 * 知识点：
 *   - **地址解析是「带上下文的逐级最大匹配」**：**省 → 市 → 区逐级收窄候选**，**上级错了下级全错**——**全局查「朝阳区」会同时命中北京和长春，带上市才有唯一解**。
 *   - **简称表与直辖市是地址库的两个特例**：**用户写「浙江」你要知道是浙江省**，**写「北京市」省和市是同一个字段**——**特例不进规则、进字典**。
 *   - **无省地址靠「市反查省」兜底**：**杭州市只属于浙江省，反查即可补全**；**反查不到才打标人工复核**。
 *   - **面单号 = 前缀 + 场地码 + 序号 + 校验位**：**校验位防「抄错、按错一位」这类高频错**，**用 Luhn 加权和一行代码搞定**。
 *   - **校验位防不了「整段错号」**：**错号恰好通过校验的概率是 1/10**，**所以面单还要「包裹扫码比对」做精确闸**——**校验位是概率闸，扫码是精确闸**。
 *   - 易错点：地址解析直接全局查区名；面单序号从 0 开始对账错位；一单多包的包裹号不带序号后缀无法对账；简称匹配被「山东」（省）与「山东路」（路名）撞车。
 * ============================================================
 */

package com.heima.ch84;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

public class WaybillAddress {
    // 省 → 简称；直辖市省与市同名字段
    static final Map<String, String> PROVINCE_ABBREV = new LinkedHashMap<>();
    // 市 → 所属省；市 → 简称
    static final Map<String, String> CITY_PROVINCE = new LinkedHashMap<>();
    static final Map<String, String> CITY_ABBREV = new LinkedHashMap<>();
    // 市 → 区列表；区 → 市列表（用于重名检测）
    static final Map<String, List<String>> CITY_DISTRICTS = new LinkedHashMap<>();
    static final Map<String, List<String>> DISTRICT_CITIES = new LinkedHashMap<>();
    static final Set<String> MUNICIPALITY = Set.of("北京市", "上海市", "天津市", "重庆市");

    static {
        PROVINCE_ABBREV.put("浙江省", "浙江");
        PROVINCE_ABBREV.put("广东省", "广东");
        PROVINCE_ABBREV.put("吉林省", "吉林");
        PROVINCE_ABBREV.put("北京市", "北京");
        PROVINCE_ABBREV.put("新疆维吾尔自治区", "新疆");

        CITY_PROVINCE.put("北京市", "北京市");
        CITY_PROVINCE.put("杭州市", "浙江省");
        CITY_PROVINCE.put("宁波市", "浙江省");
        CITY_PROVINCE.put("深圳市", "广东省");
        CITY_PROVINCE.put("广州市", "广东省");
        CITY_PROVINCE.put("长春市", "吉林省");
        CITY_PROVINCE.put("乌鲁木齐市", "新疆维吾尔自治区");
        CITY_ABBREV.put("杭州市", "杭州");
        CITY_ABBREV.put("深圳市", "深圳");

        CITY_DISTRICTS.put("北京市", List.of("朝阳区", "海淀区"));
        CITY_DISTRICTS.put("杭州市", List.of("西湖区", "滨江区"));
        CITY_DISTRICTS.put("宁波市", List.of("海曙区"));
        CITY_DISTRICTS.put("深圳市", List.of("南山区", "福田区"));
        CITY_DISTRICTS.put("广州市", List.of("天河区"));
        CITY_DISTRICTS.put("长春市", List.of("朝阳区", "南关区"));
        CITY_DISTRICTS.put("乌鲁木齐市", List.of("天山区"));
        for (Map.Entry<String, List<String>> e : CITY_DISTRICTS.entrySet()) {
            for (String d : e.getValue()) {
                DISTRICT_CITIES.computeIfAbsent(d, k -> new ArrayList<>()).add(e.getKey());
            }
        }
    }

    record Parsed(String input, String province, String city, String district,
                  String detail, String note) {
    }

    public static void main(String[] args) {
        System.out.println("【1. 标准地址解析：省 -> 市 -> 区 -> 详细地址，逐级收窄】");
        print(parse("浙江省杭州市西湖区文三路100号2幢301室"));

        System.out.println();
        System.out.println("【2. 简称与直辖市：特例进字典，不进规则】");
        print(parse("浙江杭州西湖区文三路100号"));
        print(parse("北京市朝阳区朝阳路11号院"));
        System.out.println("  「浙江」命中简称表，「北京市」省与市同名——这两个特例写死在字典里最省事。");

        System.out.println();
        System.out.println("【3. 无省反查与重名区：上级上下文决定唯一解】");
        print(parse("杭州市西湖区文三路100号"));
        print(parse("长春市朝阳区红旗街2号"));
        System.out.println("  「杭州市」反查出浙江省，「长春市朝阳区」在长春市内唯一——");
        Parsed ambiguous = parse("朝阳区朝阳路11号");
        System.out.printf("  但没有上下文直接查「朝阳区」：%s%n", ambiguous.note());
        System.out.println("  「朝阳区」在全国有 " + DISTRICT_CITIES.get("朝阳区").size()
                + " 个（" + String.join("、", DISTRICT_CITIES.get("朝阳区")) + "），必须先定市再找区。");

        System.out.println();
        System.out.println("【4. 面单号：前缀 + 场地码 + 8 位序号 + Luhn 校验位】");
        String site = "7311";    // 华东场地码
        String s1 = "00012345";
        String s2 = "00012346";
        System.out.printf("  序号 %s -> 面单 SF%s-%s-%d（校验位 %d）%n",
                s1, site, s1, checkDigit(s1), checkDigit(s1));
        System.out.printf("  序号 %s -> 面单 SF%s-%s-%d（校验位 %d，连续单号校验位会变）%n",
                s2, site, s2, checkDigit(s2), checkDigit(s2));
        String wrong = "00012545";               // 抄单时把 3 抄成 5
        System.out.printf("  录入校验：抄成 %s 时算出校验位 %d，与面单上的 %d 不符 -> 拒绝录入%n",
                wrong, checkDigit(wrong), checkDigit(s1));
        System.out.println("  Luhn 加权和能抓住「错一位」与「相邻换位」两类高频错；整段抄错只有 1/10 概率漏网，还要靠扫码比对。");

        System.out.println();
        System.out.println("【5. 一子单多包裹：面单序号连续 + 包裹序号后缀】");
        String subOrder = "SUB-2-20261120-001";
        String[] serials = {"00012345", "00012346", "00012347"};
        for (int i = 0; i < serials.length; i++) {
            System.out.printf("  包裹 %d/%d：包裹号 %s-%d  面单 SF%s-%s-%d%n",
                    i + 1, serials.length, subOrder, i + 1, site, serials[i], checkDigit(serials[i]));
        }
        System.out.println("  三张面单序号连续、校验位各不相同；包裹号带「-包序」后缀，退款只退其中一包也能对上账。");
    }

    static void print(Parsed p) {
        System.out.printf("  输入「%s」%n", p.input());
        System.out.printf("    -> 省：%s  市：%s  区：%s  详细：%s%s%n",
                p.province(), p.city(), p.district(), p.detail(),
                p.note().isEmpty() ? "" : "（" + p.note() + "）");
    }

    static Parsed parse(String input) {
        String rest = input;
        // 1. 省：全称优先（长的先试，避免「新疆」抢先吃掉「新疆维吾尔自治区」）
        List<String> provinceNames = new ArrayList<>(PROVINCE_ABBREV.keySet());
        provinceNames.sort((a, b) -> b.length() - a.length());
        String province = null;
        for (String name : provinceNames) {
            if (rest.startsWith(name)) {
                province = name;
                rest = rest.substring(name.length());
                break;
            }
            String ab = PROVINCE_ABBREV.get(name);
            if (ab != null && rest.startsWith(ab)) {
                province = name;
                rest = rest.substring(ab.length());
                break;
            }
        }
        // 2. 市：只在省范围内找；没省则全市范围找，命中后反查省
        String city = null;
        for (Map.Entry<String, String> e : CITY_PROVINCE.entrySet()) {
            String c = e.getKey();
            if (province != null && !e.getValue().equals(province)) {
                continue;
            }
            if (rest.startsWith(c)) {
                city = c;
                rest = rest.substring(c.length());
                break;
            }
            String ab = CITY_ABBREV.get(c);
            if (ab != null && rest.startsWith(ab)) {
                city = c;
                rest = rest.substring(ab.length());
                break;
            }
        }
        if (city != null && province == null) {
            province = CITY_PROVINCE.get(city);      // 市反查省
        }
        if (province != null && city == null && MUNICIPALITY.contains(province)) {
            city = province;                         // 直辖市：省即市
        }
        // 3. 区：带市上下文找；没有市则全局找，多个候选即歧义
        String district = null;
        String note = "";
        TreeSet<String> cityQualified = new TreeSet<>();
        for (Map.Entry<String, List<String>> e : DISTRICT_CITIES.entrySet()) {
            if (!rest.startsWith(e.getKey())) {
                continue;
            }
            for (String c : e.getValue()) {
                if (city == null || c.equals(city)) {
                    cityQualified.add(e.getKey() + "@" + c);
                }
            }
        }
        if (cityQualified.size() == 1) {
            district = cityQualified.first().split("@")[0];
            rest = rest.substring(district.length());
        } else if (cityQualified.size() > 1) {
            note = "区名重名：" + String.join(" / ", cityQualified) + "，需要市上下文";
        }
        return new Parsed(input,
                province == null ? "未识别" : province,
                city == null ? "未识别" : city,
                district == null ? "未识别" : district,
                rest.isEmpty() ? "（无）" : rest, note);
    }

    // Luhn 加权和：偶数位乘 2 超过 9 减 9，校验位 = (10 - 和 mod 10) mod 10
    static int checkDigit(String serial8) {
        int sum = 0;
        for (int i = 0; i < serial8.length(); i++) {
            int d = serial8.charAt(i) - '0';
            if (i % 2 == 0) {
                d *= 2;
                if (d > 9) {
                    d -= 9;
                }
            }
            sum += d;
        }
        return (10 - sum % 10) % 10;
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把「文三路100号2幢301室」再切出「楼栋 / 单元 / 门牌」三段，写出规则并验证「2单元301」与「301室2单元」两种写法。
 * 2. 新增重名区「鼓楼区」（南京/福州/开封/徐州都有），说明解析为什么必须逐级带上文、全局匹配会出什么问题。
 * 3. 思考题：面单校验位防得住「抄错一位」，防得住「整段抄错」吗？为什么真实系统还要「面单扫码 + 包裹扫码」双重比对？
 * ============================================================
 */
