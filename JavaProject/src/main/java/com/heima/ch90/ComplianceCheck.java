/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：90-09
 * 课名：出海合规与上架校验
 * ------------------------------------------------------------
 * 知识点：
 *   - **出海合规是「上架前的闸门」**：**禁售清单、材质披露、目的国认证、年龄限制**——**上架时拦住比口岸扣押便宜一个量级**（与 90-05 退单同理）。
 *   - **禁售清单按目的国配置**：**同一商品在 A 国合法、B 国禁售**——**清单维度是「商品 × 目的国」**，**不是全局一刀切**。
 *   - **多语言披露是硬要求**：**成分表/警示语必须有目的国语言版本**——**缺德语警示语在德国下架**，**翻译完整度是上架字段之一**。
 *   - **认证标志按目的国**：**欧盟 CE、美国 FCC、日本 PSE**——**认证缺失的商品只能在无该认证要求的市场卖**。
 *   - **数据合规随订单走**：**欧盟用户数据存欧盟区（GDPR 数据本地化）**，**数据分区与订单路由一起设计**——**合规不是法务的事，是架构约束**。
 *   - 易错点：禁售清单全局化；披露翻译漏检；认证标志不校验目的国；欧盟数据回传国内机房；年龄限制商品无年龄门槛。
 * ============================================================
 */

package com.heima.ch90;

import java.util.ArrayList;
import java.util.List;

public class ComplianceCheck {
    record Product(String id, String name, String destCountry, List<String> materials,
                   List<String> languages, List<String> certs, boolean ageRestricted) {
    }

    record CheckResult(String id, List<String> violations, boolean pass) {
    }

    static final MapLike FORBIDDEN = new MapLike(
            new String[][]{{"DE", "激光笔"}, {"US", "电子烟"}, {"JP", "活体动物"}});
    static final String[] REQUIRED_CERTS = {"CE", "FCC", "PSE"};

    /** 目的国禁售清单（商品 × 目的国维度） */
    static final class MapLike {
        final String[][] rows;

        MapLike(String[][] rows) {
            this.rows = rows;
        }

        boolean forbidden(String country, String name) {
            for (String[] row : rows) {
                if (row[0].equals(country) && name.contains(row[1])) {
                    return true;
                }
            }
            return false;
        }
    }

    static CheckResult check(Product p) {
        List<String> violations = new ArrayList<>();
        if (FORBIDDEN.forbidden(p.destCountry(), p.name())) {
            violations.add("目的国禁售：" + p.destCountry() + " 禁售该品类");
        }
        if (p.materials().isEmpty()) {
            violations.add("材质披露缺失（成分表必须填写）");
        }
        String needCert = switch (p.destCountry()) {
            case "DE" -> "CE";
            case "US" -> "FCC";
            case "JP" -> "PSE";
            default -> null;
        };
        if (needCert != null && !p.certs().contains(needCert)) {
            violations.add("缺少目的国认证：" + needCert);
        }
        for (String lang : requiredLanguage(p.destCountry())) {
            if (!p.languages().contains(lang)) {
                violations.add("披露语言缺失：" + lang);
            }
        }
        if (p.ageRestricted() && !p.certs().contains("AGE_GATE")) {
            violations.add("年龄限制商品未配置年龄门槛");
        }
        return new CheckResult(p.id(), violations, violations.isEmpty());
    }

    static List<String> requiredLanguage(String country) {
        return switch (country) {
            case "DE" -> List.of("de", "en");
            case "US" -> List.of("en");
            case "JP" -> List.of("ja");
            default -> List.of("en");
        };
    }

    public static void main(String[] args) {
        Product[] products = {
                new Product("P1", "电动玩具车", "US", List.of("ABS 塑料"),
                        List.of("en"), List.of("FCC"), false),
                new Product("P2", "激光笔", "DE", List.of(), List.of("en"), List.of(), false),
                new Product("P3", "咖啡机", "DE", List.of("不锈钢"), List.of("de", "en"),
                        List.of("CE"), false),
                new Product("P4", "酒具礼盒", "JP", List.of("玻璃"), List.of("ja"),
                        List.of(), true)};

        System.out.println("【1. 上架合规校验：禁售 / 披露 / 认证 / 语言 / 年龄 五道闸】");
        for (Product p : products) {
            CheckResult r = check(p);
            System.out.printf("  %-3s %-10s -> %s%n", p.id(), p.name(),
                    r.pass() ? "通过上架" : "拦截");
            for (String v : r.violations()) {
                System.out.printf("       × %s%n", v);
            }
        }

        System.out.println();
        System.out.println("【2. 数据合规：欧盟订单数据存欧盟区】");
        System.out.println("  GDPR：欧盟用户的订单/地址/支付数据落欧盟机房，国内只存脱敏统计——");
        System.out.println("  数据分区随订单路由一起设计（第 68 章隐私工程在出海场景的落地）。");

        System.out.println();
        System.out.println("【3. 拦截的经济学：上架拦 vs 口岸扣】");
        System.out.println("  上架拦截成本 = 一次表单校验；口岸扣押成本 = 仓储费 + 退运费 + 商家投诉——");
        System.out.println("  合规闸门越靠前越便宜，与 90-05「实名校验前置」同一经济学。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给禁售清单加「品类 + 材质」双条件（如德国禁售含铅量超标的玩具），设计校验并验证。
 * 2. 把五道闸做成「可插拔校验链」（85-09 架构），新增一道「目的国税率提示」校验验证扩展性。
 * 3. 思考题：合规校验拦截率上升——是清单更新了还是商家在钻空子？怎么用拦截原因分布区分这两种情况？
 * ============================================================
 */
