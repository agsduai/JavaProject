/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：92-03
 * 课名：用户 ID 映射与跨端统一（OneID）
 * ------------------------------------------------------------
 * 知识点：
 *   - **一个真实用户有多端标识**：**手机号、邮箱、设备ID、登录ID、第三方ID**——**不对齐，同一个人的标签散成多份**。
 *   - **强关联 vs 弱关联**：**登录（同账号）是强关联直接合并**，**设备指纹是弱关联要置信度门槛**——**弱关联乱合并会把人「并错」**。
 *   - **并查集归并 OneID**：**把「ID 对」喂给 DSU，连通分量即一个 OneID**（与 87-07 团伙连通同源）——**路径压缩后 find 近似 O(1)**。
 *   - **冲突消解**：**一个手机号挂多个 OneID 时按「登录时间最新」合并**——**合并策略要写死，不能靠运气**。
 *   - **OneID 是画像的主键**：**所有标签都挂 OneID**，**终端 ID 只是 OneID 的别名表**。
 *   - 易错点：设备ID直接当主键；弱关联无门槛合并；合并后旧 ID 没建别名索引；冲突时不做时间裁决。
 * ============================================================
 */

package com.heima.ch92;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class OneIdMapping {
    static class DSU {
        int[] parent, rank;

        DSU(int n) {
            parent = new int[n];
            rank = new int[n];
            for (int i = 0; i < n; i++) parent[i] = i;
        }

        int find(int x) {
            if (parent[x] != x) parent[x] = find(parent[x]);
            return parent[x];
        }

        void union(int a, int b) {
            int ra = find(a), rb = find(b);
            if (ra == rb) return;
            if (rank[ra] < rank[rb]) {
                int t = ra; ra = rb; rb = t;
            }
            parent[rb] = ra;
            if (rank[ra] == rank[rb]) rank[ra]++;
        }
    }

    record IdPair(String a, String b, String link, long ts) {
    }

    public static void main(String[] args) {
        String[] ids = {"phone", "email", "device", "login", "wechat", "device2"};
        Map<String, Integer> idx = new HashMap<>();
        for (int i = 0; i < ids.length; i++) idx.put(ids[i], i);

        IdPair[] pairs = {
                new IdPair("phone", "email", "登录", 100),
                new IdPair("phone", "login", "登录", 101),
                new IdPair("device", "phone", "设备指纹", 50),
                new IdPair("wechat", "login", "登录", 102),
                new IdPair("device2", "device", "设备指纹", 51)};

        System.out.println("【1. 强关联（登录）直接合并，弱关联（设备指纹）需门槛】");
        DSU dsu = new DSU(ids.length);
        for (IdPair p : pairs) {
            boolean strong = p.link().equals("登录");
            if (strong || p.ts() >= 60) {
                dsu.union(idx.get(p.a()), idx.get(p.b()));
                System.out.printf("  合并 %s<->%s（%s，强度 %d）%n", p.a(), p.b(), p.link(), p.ts());
            } else {
                System.out.printf("  跳过 %s<->%s（%s 弱关联强度 %d < 60，防并错）%n", p.a(), p.b(), p.link(), p.ts());
            }
        }

        System.out.println();
        System.out.println("【2. 连通分量 -> OneID】");
        Map<Integer, Set<String>> groups = new HashMap<>();
        for (String id : ids) {
            int root = dsu.find(idx.get(id));
            groups.computeIfAbsent(root, k -> new HashSet<>()).add(id);
        }
        int oneId = 1;
        for (Set<String> g : groups.values()) {
            System.out.println("  OneID-" + (oneId++) + " = " + g + "（" + g.size() + " 个终端）");
        }

        System.out.println();
        System.out.println("【3. 别名表：终端 ID -> OneID】");
        for (String id : ids) {
            int root = dsu.find(idx.get(id));
            System.out.printf("  %-8s -> OneID-根节点 %d%n", id, root);
        }
        System.out.println("  画像主键是 OneID，终端 ID 只是别名——新终端接入时先查别名表，避免重复建画像。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把「设备指纹」关联强度从 50 提到 70（超过门槛），重跑并查集，观察 device 是否并进 OneID。
 * 2. 设计「一个手机号挂多个 OneID」的冲突场景，实现「按登录时间最新」裁决合并。
 * 3. 思考题：并查集「离线归并」与「实时增量归并」各有什么取舍？增量归并如何保证不把弱关联误并？
 * ============================================================
 */
