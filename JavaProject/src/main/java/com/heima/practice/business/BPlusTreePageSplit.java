/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 77-01
 * 课名：B+ 树页分裂模拟
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】按页容量 4 模拟 B+ 树叶子页的顺序插入，记录每次分裂的左右页与分裂次数，说明为什么随机插入会加剧分裂并影响写放大。
 *   - 【考核点】页容量约束、插入与分裂、分裂次数统计、写放大解释
 *   - 【易错点】先分裂再插入；分裂点取错导致页利用率低；忽略父节点指针更新
 *   - 【提示】页满（size > ORDER）时取中点分裂：左半留原页、右半进新页；分裂点通常取 size/2
 * ============================================================
 */

package com.heima.practice.business;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.List;

public class BPlusTreePageSplit {
    static final int ORDER = 4;

    public static void main(String[] args) {
        int[] insertKeys = {10, 20, 30, 40, 50, 60, 70};
        List<List<Integer>> leaves = new ArrayList<>();
        leaves.add(new ArrayList<>());
        int splits = 0;

        for (int key : insertKeys) {
            List<Integer> page = leaves.get(leaves.size() - 1);
            page.add(key);
            if (page.size() > ORDER) {
                int mid = page.size() / 2;
                List<Integer> right = new ArrayList<>(page.subList(mid, page.size()));
                page.subList(mid, page.size()).clear();
                leaves.add(right);
                splits++;
                System.out.println("插入 " + key + " 触发分裂：左页 " + page + "，右页 " + right);
            } else {
                System.out.println("插入 " + key + " -> 当前页 " + page);
            }
        }

        System.out.println("页数量：" + leaves.size() + "，分裂次数：" + splits);
        System.out.println("代价：写新页 + 更新父指针 + 复制一半数据，即“写放大”");
        System.out.println("顺序插入只分裂尾部；随机插入会打到各个页，分裂与页利用率下降更严重");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把 ORDER 改成 8 重跑，说明页容量变大后树高与分裂次数的变化。
 * 2. 改用随机序列（固定种子）插入 20 个 key，统计分裂次数与各页利用率，与顺序插入对比。
 * 3. 挑战：估算一次页分裂的额外 IO（写新页 + 写父节点 + 写 WAL），说明为什么大事务批量插入要按主键顺序。
 * ============================================================
 */
