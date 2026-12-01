/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：93-07
 * 课名：事务与写关注
 * ------------------------------------------------------------
 * 知识点：
 *   - **单文档原子性是文档库的第一设计原则**：一次 updateOne 对一个文档天然原子——**把「必须一起变」的字段组织进同一文档**（余额+冻结额、计数器+版本号），是最便宜的「事务」。
 *   - **多文档事务（4.0+）**：startSession → startTransaction → commit/abort，跨集合/跨文档 ACID；但锁与快照开销大——**能用单文档建模就不要开事务**（与 45 章共识代价、51 章资金事务同理）。
 *   - **writeConcern 写关注**：`w:1` 主节点确认即返回（快，故障时可能丢已确认写）；`w:majority` 多数派确认（慢，但已确认写不会被选举回滚）——**就是 45 章 Quorum 读写在写路径的应用**。
 *   - **readConcern 读关注**：`local` 可能读到未多数派确认的数据；`majority` 只读已确认数据；`snapshot` 事务内一致性快照——与 77 章 MVCC 的读视图同一思想。
 *   - **retryable writes**：网络抖动时驱动自动重试一次写操作，靠 `_id` 保证幂等——业务仍要自己兜底（27 章幂等清单照样适用）。
 *   - **因果一致性**：读己之写场景（改完头像马上看）可让读跟随上次写的时间戳路由——比强制读主更省，比放任延迟更稳。
 *   - 易错点：事务里做 RPC/慢计算（长时间占住快照）；无脑全开 w:majority（写延迟近乎翻倍）；以为「文档库不用管事务」把转账拆成两次 updateOne；用事务替代建模（该嵌入的不嵌入）。
 * ============================================================
 */

package com.heima.ch93;

// ==================== 示例代码 ====================

import java.util.LinkedHashMap;
import java.util.Map;

public class TransactionAndWriteConcern {
    static class Account {
        String name;
        long balanceFen;
        Account(String name, long balanceFen) {
            this.name = name;
            this.balanceFen = balanceFen;
        }
        @Override
        public String toString() {
            return name + "=" + balanceFen + "分";
        }
    }

    public static void main(String[] args) {
        // 1) 单文档原子性：余额+冻结额一起变，一次 updateOne 完成
        System.out.println("【单文档原子性】账户文档 {balance, frozen} 一次 $inc 同时改两个字段");
        Map<String, Object> account = new LinkedHashMap<>();
        account.put("user", "u1");
        account.put("balance", 10000);
        account.put("frozen", 0);
        System.out.println("  冻结 3000：balance -= 3000, frozen += 3000（同一文档同一原子操作）");
        account.put("balance", (Integer) account.get("balance") - 3000);
        account.put("frozen", (Integer) account.get("frozen") + 3000);
        System.out.println("  " + account + " <- 不可能看到改了一半的状态");

        // 2) 多文档转账：没有事务 vs 有事务
        System.out.println();
        System.out.println("【多文档转账】A -> B 各 2000 分");
        Account a = new Account("A", 5000);
        Account b = new Account("B", 1000);

        System.out.println("  无事务（第一次 update 成功、进程崩溃）：");
        a.balanceFen -= 2000;
        System.out.println("    A 已扣，B 未加 -> " + a + ", " + b + "  <- 2000 分凭空消失");
        System.out.println("  有事务（两步同一事务）：");
        Account a2 = new Account("A", 5000);
        Account b2 = new Account("B", 1000);
        a2.balanceFen -= 2000;
        boolean crash = false;
        if (!crash) {
            b2.balanceFen += 2000;
            System.out.println("    commit -> " + a2 + ", " + b2);
        } else {
            System.out.println("    abort -> " + a2 + ", " + b2 + "（回到 5000/1000）");
        }

        // 3) writeConcern 的账本
        System.out.println();
        System.out.println("【writeConcern】");
        System.out.printf("  %-12s 写延迟 ~%dms | 已确认写在主故障时 %s%n", "w:1", 2, "可能被回滚丢失");
        System.out.printf("  %-12s 写延迟 ~%dms | 已确认写在主故障时 %s%n", "w:majority", 5, "多数派持有，不丢");
        System.out.println("  选择：日志/埋点用 w:1；资金/库存关键写用 w:majority（45 章 Quorum）");

        // 4) readConcern
        System.out.println();
        System.out.println("【readConcern】local 快但可能读到未确认数据；majority 稳；事务内用 snapshot");
        System.out.println("  口诀：读报表 local，读资金 majority，事务内 snapshot");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把「账户 + 流水」设计成文档模型：余额变更用单文档原子更新，流水独立集合追加写入；模拟「扣款成功、写流水失败」的故障，给出用事务或补偿修复的两版方案并比较。
 * 2. 实现一个带重试的 updateOne 封装：网络异常（模拟抛 IllegalStateException）时最多重试 2 次，用 _id + 版本号字段保证重试不重复生效（对应 retryable writes 原理）。
 * 3. 思考题：为什么「秒杀库存」即使文档库也常把库存文档 + 扣减日志分开存再对账，而不是全部塞一个文档？从单文档大小、更新频率、审计三个角度分析。
 * ============================================================
 */

