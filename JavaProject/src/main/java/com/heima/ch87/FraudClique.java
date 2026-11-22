/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：87-07
 * 课名：刷单团伙识别：连通分量
 * ------------------------------------------------------------
 * 知识点：
 *   - **单看一个账号都是「正常人」，团伙藏在关系里**：**同设备、同收货地址、同支付账号**是三类强关联——**两两建边、连通分量分组，团伙自动浮出水面**。
 *   - **并查集是连通分量的标准解法**：**union 合并 + find 查根 + 按根统计大小**，**近线性复杂度**，**第 34 章的图算法在业务里的直接应用**。
 *   - **团伙定义要有门槛**：**连通块大小 >= 3 才算团伙**，**双人关系可能是巧合（一家人、合租室友）**——**门槛是误伤与召回的平衡点**。
 *   - **关系强度分层**：**同设备 > 同支付账号 > 同收货地址 > 同 IP 段**，**弱关系（如同 IP）单独不建边**，**否则全网连成一片全是团伙**。
 *   - **团伙打击连坐要谨慎**：**团伙内账号共同扣分**，**但申诉独立**——**误伤一个正常账号的成本远高于漏掉一个水军**。
 *   - 易错点：弱关系直接建边（IP 段把全网连起来）；团伙大小无门槛；并查集没有按秩合并退化成 O(n)；连坐封号不留申诉；关系数据不设时效（三年前的同设备也算）。
 * ============================================================
 */

package com.heima.ch87;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class FraudClique {
    // 并查集（第 34 章图算法的业务应用）
    static class UnionFind {
        final Map<String, String> parent = new HashMap<>();
        final Map<String, Integer> size = new HashMap<>();

        String find(String x) {
            String root = x;
            while (!parent.get(root).equals(root)) {
                root = parent.get(root);
            }
            while (!parent.get(x).equals(root)) {          // 路径压缩
                String next = parent.get(x);
                parent.put(x, root);
                x = next;
            }
            return root;
        }

        void union(String a, String b) {
            String ra = find(a);
            String rb = find(b);
            if (ra.equals(rb)) {
                return;
            }
            if (size.get(ra) < size.get(rb)) {             // 按大小合并
                String t = ra;
                ra = rb;
                rb = t;
            }
            parent.put(rb, ra);
            size.put(ra, size.get(ra) + size.get(rb));
        }

        int sizeOf(String x) {
            return size.get(find(x));
        }
    }

    record Link(String accountA, String accountB, String relation) {
    }

    public static void main(String[] args) {
        List<Link> links = List.of(
                new Link("u1", "u2", "同设备 dev1"),
                new Link("u3", "u4", "同设备 dev2"),
                new Link("u3", "u5", "同设备 dev2"),
                new Link("u2", "u6", "同收货地址 addr1"),
                new Link("u3", "u7", "同收货地址 addr2"),
                new Link("u4", "u8", "同支付账号 pay1"),
                new Link("u11", "u12", "同支付账号 pay2"));
        List<String> accounts = List.of("u1", "u2", "u3", "u4", "u5", "u6", "u7",
                "u8", "u9", "u10", "u11", "u12");

        UnionFind uf = new UnionFind();
        for (String a : accounts) {
            uf.parent.put(a, a);
            uf.size.put(a, 1);
        }
        System.out.println("【1. 三类强关系建边（同 IP 段是弱关系，不建边）】");
        for (Link l : links) {
            uf.union(l.accountA(), l.accountB());
            System.out.printf("  %s - %s（%s）-> 合并%n", l.accountA(), l.accountB(), l.relation());
        }

        System.out.println();
        System.out.println("【2. 连通分量分组：团伙自动浮出水面】");
        Map<String, List<String>> groups = new HashMap<>();
        for (String a : accounts) {
            groups.computeIfAbsent(uf.find(a), k -> new ArrayList<>()).add(a);
        }
        int cliques = 0;
        int involved = 0;
        List<List<String>> pairs = new ArrayList<>();
        List<String> singles = new ArrayList<>();
        for (List<String> g : groups.values()) {
            if (g.size() >= 3) {
                cliques++;
                involved += g.size();
                System.out.printf("  团伙（%d 人）：%s -> 团伙内账号联动扣分（87-08），申诉独立%n",
                        g.size(), String.join("、", g));
            } else if (g.size() == 2) {
                pairs.add(g);
            } else {
                singles.addAll(g);
            }
        }
        System.out.printf("  双人对 %d 组（大小 2，可能是巧合，只观察不打击）：%s%n",
                pairs.size(), pairs.stream().map(g -> String.join("", g)).toList());
        System.out.printf("  独立账号 %d 个：%s%n", singles.size(), String.join("、", singles));

        System.out.println();
        System.out.println("【3. 统计：团伙的覆盖面】");
        System.out.printf("  12 个账号：团伙 %d 个共 %d 人（%.1f%%）、双人对 %d 组、独立 %d 人%n",
                cliques, involved, involved * 100.0 / accounts.size(), pairs.size(), singles.size());
        System.out.println("  u3-u4-u5 同设备再连 u7 同地址、u8 同支付——三个维度接力把 5 人团伙连成一片；");
        System.out.println("  u9/u10 无任何强关系，保持独立：宁可漏判也不误伤，打击只打连通块 >= 3 的团伙。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 新增一条边 u6-u9（同设备 dev3），重算连通分量，观察 {u1,u2,u6} 与 {u9} 合并后团伙结构怎么变。
 * 2. 把团伙门槛从 3 提到 4，重算团伙数与覆盖率，说明门槛提高漏掉了谁、保护了谁。
 * 3. 思考题：水军把每单换设备、换地址、换支付账号——三类强关系全部失效后，还有什么关系维度可建图？它的误伤风险在哪？
 * ============================================================
 */
