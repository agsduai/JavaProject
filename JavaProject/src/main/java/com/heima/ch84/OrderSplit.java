/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：84-01
 * 课名：履约全景与订单拆单
 * ------------------------------------------------------------
 * 知识点：
 *   - **履约从「支付成功」开始，是一条六段链路**：**订单 → 拆单 → 寻仓 → 波次拣货 → 出库交接 → 干线运输 → 派送签收**，**任何一环超时都会变成客诉与赔付**；**拆单是履约的第一刀，切错了后面全错**。
 *   - **拆单的三个常见触发条件**：**仓不同（SKU 分布在多仓）、温层不同（生鲜冷链必须独立）、承运方式不同（大件走专线）**；**同仓同温层的 SKU 合并，省的是运费与交接次数**。
 *   - **拆单粒度就是退款粒度**：**用户退一件生鲜，退的是「生鲜子单」的钱**；**没有子单，退款只能按行分摊，冷链运费跟常温运费混在一起算不清**。
 *   - **父单优惠必须跟着拆单分摊下去**：**用最大余额法按子单原价比例摊，摊完严格守恒**，否则「子单实付之和 ≠ 父单应付」，对账立刻对不上。
 *   - **运费按子单独立算**：**拆单后每个子单各自判包邮门槛，总运费可能比不拆单高**，**差额是平台补贴决策，不能悄悄加给用户**。
 *   - 易错点：拆单后子单状态互不感知导致进度条乱跳；优惠按子单数量均摊而不是按金额比例摊；部分退款时把运费一起退了；子单没有独立单号导致客服查不到。
 *   - 关联：承接第67章 地理空间、第78章 事件驱动、第51章 支付；为第85章 库存、第86章 账务、第90章 多币种铺路。
 * ============================================================
 */

package com.heima.ch84;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class OrderSplit {
    enum Kind {NORMAL, FRESH, BULK}

    record Sku(String id, String name, long priceFen, String warehouse, Kind kind) {
    }

    // 子单：拆单结果的最小履约单位，分摊额在下单时就定死
    record SubOrder(String id, List<Sku> skus, long subtotalFen, long allocFen, long freightFen) {
        long paidFen() {
            return subtotalFen - allocFen;
        }

        long dueFen() {
            return paidFen() + freightFen;
        }
    }

    static String yuan(long fen) {
        return String.format("%.2f", fen / 100.0);
    }

    // 拆单规则：同仓常温合并；生鲜（冷链）必须独立子单；大件必须独立子单
    static List<List<Sku>> split(List<Sku> items) {
        Map<String, List<Sku>> byWarehouse = new LinkedHashMap<>();
        List<Sku> fresh = new ArrayList<>();
        List<Sku> bulk = new ArrayList<>();
        for (Sku s : items) {
            if (s.kind() == Kind.FRESH) {
                fresh.add(s);
            } else if (s.kind() == Kind.BULK) {
                bulk.add(s);
            } else {
                byWarehouse.computeIfAbsent(s.warehouse(), k -> new ArrayList<>()).add(s);
            }
        }
        List<List<Sku>> out = new ArrayList<>();
        for (List<Sku> group : byWarehouse.values()) {
            out.add(group);
        }
        if (!fresh.isEmpty()) {
            out.add(fresh);
        }
        if (!bulk.isEmpty()) {
            out.add(bulk);
        }
        return out;
    }

    static long subtotal(List<Sku> skus) {
        long s = 0;
        for (Sku k : skus) {
            s += k.priceFen();
        }
        return s;
    }

    // 最大余额法：把 discountFen 按子单原价占比摊到子单，摊完严格守恒
    // 与第 83 章行级分摊同一个算法，这里作用在「子单」粒度
    static long[] allocate(long discountFen, List<List<Sku>> subOrders) {
        long total = 0;
        long[] bases = new long[subOrders.size()];
        long[] rems = new long[subOrders.size()];
        for (int i = 0; i < subOrders.size(); i++) {
            total += subtotal(subOrders.get(i));
        }
        long given = 0;
        for (int i = 0; i < subOrders.size(); i++) {
            long num = discountFen * subtotal(subOrders.get(i));
            bases[i] = num / total;
            rems[i] = num % total;
            given += bases[i];
        }
        long left = discountFen - given;
        boolean[] bumped = new boolean[subOrders.size()];
        while (left > 0) {
            int best = -1;
            for (int i = 0; i < rems.length; i++) {
                if (!bumped[i] && (best < 0 || rems[i] > rems[best])) {
                    best = i;
                }
            }
            bases[best]++;
            bumped[best] = true;
            left--;
        }
        return bases;
    }

    public static void main(String[] args) {
        List<Sku> items = new ArrayList<>();
        items.add(new Sku("S1", "衬衫", 19900, "华东仓", Kind.NORMAL));
        items.add(new Sku("S2", "牛仔裤", 8900, "华东仓", Kind.NORMAL));
        items.add(new Sku("S3", "冷鲜牛乳", 12900, "生鲜仓", Kind.FRESH));
        items.add(new Sku("S4", "实木书桌", 89900, "华北仓", Kind.BULK));
        items.add(new Sku("S5", "洗衣液", 5900, "华东仓", Kind.NORMAL));

        long subtotal = subtotal(items);
        long discount = 10000;      // 满 1000 减 100
        System.out.println("【1. 父单 P-20261120-001 的商品与仓分布】");
        for (Sku s : items) {
            System.out.printf("  %-3s %-6s %9s  %-5s  %s%n",
                    s.id(), s.name(), yuan(s.priceFen()), s.warehouse(),
                    switch (s.kind()) {
                        case NORMAL -> "常温";
                        case FRESH -> "生鲜（冷链）";
                        case BULK -> "大件（专线）";
                    });
        }
        System.out.printf("  原价小计 %s 元，父单优惠 %s 元%n", yuan(subtotal), yuan(discount));

        List<List<Sku>> groups = split(items);
        System.out.println();
        System.out.println("【2. 拆单：同仓常温合并，生鲜/大件强制独立】");
        System.out.printf("  拆成 %d 个子单%n", groups.size());
        for (int i = 0; i < groups.size(); i++) {
            List<Sku> g = groups.get(i);
            String kind = g.get(0).kind() == Kind.FRESH ? "（冷链独立）"
                    : g.get(0).kind() == Kind.BULK ? "（大件专线独立）" : "（同仓常温合并）";
            StringBuilder ids = new StringBuilder();
            for (Sku s : g) {
                if (ids.length() > 0) {
                    ids.append(" + ");
                }
                ids.append(s.id()).append(" ").append(s.name());
            }
            System.out.printf("  子单%d [%s]  %s  小计 %s%n",
                    i + 1, g.get(0).warehouse(), ids, yuan(subtotal(g)));
        }

        long[] allocs = allocate(discount, groups);
        long allocSum = 0;
        for (long a : allocs) {
            allocSum += a;
        }
        System.out.println();
        System.out.println("【3. 父单优惠 100 元按子单原价比例分摊（最大余额法）】");
        for (int i = 0; i < groups.size(); i++) {
            long sub = subtotal(groups.get(i));
            System.out.printf("  子单%d 原价 %9s  占比 %5.2f%%  摊得优惠 %7s  实付 %9s%n",
                    i + 1, yuan(sub), sub * 100.0 / subtotal, yuan(allocs[i]),
                    yuan(sub - allocs[i]));
        }
        System.out.printf("  摊得优惠合计 %s 元，与父单优惠 %s 元差 %d 分 -> %s%n",
                yuan(allocSum), yuan(discount), allocSum - discount,
                allocSum == discount ? "严格守恒" : "不守恒，对账必挂");

        // 运费：常温满 99 包邮；生鲜冷链固定 15 元；大件专线固定 60 元
        List<SubOrder> subOrders = new ArrayList<>();
        for (int i = 0; i < groups.size(); i++) {
            long paid = subtotal(groups.get(i)) - allocs[i];
            long freight = switch (groups.get(i).get(0).kind()) {
                case FRESH -> 1500;
                case BULK -> 6000;
                case NORMAL -> paid >= 9900 ? 0 : 800;
            };
            subOrders.add(new SubOrder("SUB-" + (i + 1), groups.get(i),
                    subtotal(groups.get(i)), allocs[i], freight));
        }
        System.out.println();
        System.out.println("【4. 每个子单独立计运费】");
        long freightSum = 0;
        long dueSum = 0;
        for (SubOrder so : subOrders) {
            freightSum += so.freightFen();
            dueSum += so.dueFen();
            String f = so.freightFen() == 0 ? "包邮"
                    : so.freightFen() == 1500 ? "冷链 15.00" : "专线 60.00";
            System.out.printf("  %-6s 实付 %9s  运费 %9s  应付合计 %9s%n",
                    so.id(), yuan(so.paidFen()), f, yuan(so.dueFen()));
        }
        System.out.printf("  运费合计 %s 元；用户总支付 %s 元 = 原价 %s - 优惠 %s + 运费 %s%n",
                yuan(freightSum), yuan(dueSum), yuan(subtotal), yuan(discount), yuan(freightSum));
        System.out.printf("  校验：%s == %s -> %s%n", yuan(dueSum),
                yuan(subtotal - discount + freightSum),
                dueSum == subtotal - discount + freightSum ? "对得上" : "对不上");
        System.out.println("  拆单后运费 75.00 比单仓发货贵得多，差额是平台的补贴决策——但绝不能悄悄加回用户头上。");

        System.out.println();
        System.out.println("【5. 拆单粒度 = 退款粒度】");
        SubOrder freshSub = subOrders.get(1);
        System.out.printf("  退掉生鲜子单 %s（冷鲜牛乳）：%s%n", freshSub.id(), yuan(freshSub.paidFen()));
        System.out.println("  退的是「子单实付」119.62，冷链运费 15.00 因非质量问题不退；");
        System.out.println("  若没有子单，退款要按行分摊，冷链与常温运费混在一起，客服说不清、财务对不平。");
        System.out.println("  同时三个子单状态独立：生鲜已签收、常温已签收、大件还在干线——订单页要合并展示「最慢的节点」。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把 S4 改成「华东仓」的大件，验证拆单数从 3 变 2，并重算优惠分摊是否仍然守恒。
 * 2. 给拆单加一条规则「子单原价超过 5000 元必须保价，保价费 0.5% 计入子单应付」，算出哪个子单要保价、保价费多少。
 * 3. 思考题：拆单后三个子单物流进度不同，订单页进度条该取「最慢的子单」还是「最新的节点」？两种选择各自的客服成本是什么？
 * ============================================================
 */
