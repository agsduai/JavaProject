/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 82-01
 * 课名：灰度分流与稳定分桶
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】用“用户 ID 哈希取模 + 阈值”实现 5%→10%→25%→50%→100% 的灰度分流，验证 5% 用户集合完全包含在 10% 中，说明为什么不能用随机比例。
 *   - 【考核点】稳定哈希、阈值分流、子集关系验证、放量稳定性
 *   - 【易错点】用 Random 每次重新抽；阈值随档位变化导致用户被打散；哈希取模分布不均
 *   - 【提示】bucket = hash(userId) % 10000；命中条件 bucket < 阈值；先验证 5% ⊆ 10% 再放量
 * ============================================================
 */

package com.heima.practice.business;

// ==================== 示例代码 ====================

public class CanaryBucketRouter {
    static int bucket(String userId) {
        int hash = 0;
        for (char c : userId.toCharArray()) {
            hash = (hash * 31 + c) % 10_000;
        }
        return hash;
    }

    public static void main(String[] args) {
        int[] thresholds = {500, 1000, 2500, 5000, 10_000};
        for (int threshold : thresholds) {
            int selected = 0;
            for (int i = 0; i < 1000; i++) {
                if (bucket("user-" + i) < threshold) {
                    selected++;
                }
            }
            System.out.printf("阈值 %5d（%3.0f%%）：1000 个用户命中 %d 人%n",
                    threshold, threshold / 100.0, selected);
        }

        int inFive = 0;
        int inTen = 0;
        int violated = 0;
        for (int i = 0; i < 1000; i++) {
            String user = "user-" + i;
            boolean hitFive = bucket(user) < 500;
            boolean hitTen = bucket(user) < 1000;
            if (hitFive) {
                inFive++;
            }
            if (hitTen) {
                inTen++;
            }
            if (hitFive && !hitTen) {
                violated++;
            }
        }
        System.out.println("子集校验：5% 命中 " + inFive + " 人，10% 命中 " + inTen + " 人，违反 " + violated + " 人");
        System.out.println("结论：固定哈希分桶 + 阈值，放量时老用户稳定命中；随机比例会每次洗牌");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 实现“按地域 + 比例”的两级分流：先按城市白名单，再按分桶阈值，验证两级结果可复现。
 * 2. 把 hash 改成“% 1000”重跑，说明哈希空间变小后分布与稳定性的变化，并指出最隐蔽的事故是什么。
 * 3. 挑战：设计自动回滚判据：连续 2 个窗口错误率高于基线 50% 就回退，并说明为什么单一绝对阈值在大促会失效。
 * ============================================================
 */
