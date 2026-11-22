/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：92-11
 * 课名：用户画像平台实战串联
 * ------------------------------------------------------------
 * 知识点：
 *   - **画像平台 = 字典 -> 归并 -> 加工 -> 存储 -> 圈选**：**把 92-01~92-10 串成一条流水线**——**少了任何一环，画像都「不可信、不可用」**。
 *   - **端到端闭环**：**先定义标签字典（92-02），再归并 OneID（92-03），滚动加工行为标签（92-04），衰减兴趣（92-05），状态机标生命周期（92-06），实时增量（92-07），落宽表（92-08），建倒排/位图（92-09/92-10）圈选**。
 *   - **同源贯穿全程**：**标签名、枚举值、口径在字典里只定义一次**——**加工、存储、圈选都读同一份字典**。
 *   - **可解释是底线**：**圈选出的人群要能说出「命中了哪些标签、各多少人」**——**黑盒人群包没法投放**。
 *   - **分场景取舍**：**实时用幂等 + 快照（92-07），离线用 T+1 批算 + 滚动窗口（92-04）**——**不是所有标签都要实时**。
 *   - 易错点：只堆算法不建字典；OneID 未对齐就加工；宽表倒排混用；圈选不解释；实时离线口径分裂。
 * ============================================================
 */

package com.heima.ch92;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public class ProfileCase {
    record Crowd(String name, Set<String> tags, Set<Long> users) {
    }

    public static void main(String[] args) {
        System.out.println("【1. 标签字典（同源起点，92-02）】");
        Set<String> genderEnum = Set.of("男", "女", "未知");
        System.out.println("  gender 枚举白名单 = " + genderEnum);

        System.out.println();
        System.out.println("【2. OneID 归并（92-03）】");
        Map<Long, Long> oneId = new HashMap<>();
        // 手机号 1001、设备 2001、登录 3001 是同一个用户，归并到 OneID=1
        oneId.put(1001L, 1L); oneId.put(2001L, 1L); oneId.put(3001L, 1L);
        oneId.put(1002L, 2L);
        System.out.println("  多端 ID -> OneID：" + oneId);

        System.out.println();
        System.out.println("【3. 加工 + 存储（92-04~92-08）】");
        Map<Long, Map<String, String>> wide = new LinkedHashMap<>();
        wide.put(1L, Map.of("gender", "女", "city", "杭州", "lifecycle", "活跃", "interest", "数码"));
        wide.put(2L, Map.of("gender", "男", "city", "北京", "lifecycle", "活跃", "interest", "运动"));
        for (Map.Entry<Long, Map<String, String>> e : wide.entrySet()) {
            System.out.println("  OneID=" + e.getKey() + " 宽表画像 = " + e.getValue());
        }

        System.out.println();
        System.out.println("【4. 圈选（92-09/92-10）】");
        Map<String, Set<Long>> inverted = new HashMap<>();
        for (Map.Entry<Long, Map<String, String>> e : wide.entrySet()) {
            for (Map.Entry<String, String> t : e.getValue().entrySet()) {
                String key = t.getKey() + "=" + t.getValue();
                inverted.computeIfAbsent(key, k -> new HashSet<>()).add(e.getKey());
            }
        }
        Set<Long> crowd = new HashSet<>(inverted.getOrDefault("gender=女", Set.of()));
        crowd.retainAll(inverted.getOrDefault("city=杭州", Set.of()));
        Crowd c = new Crowd("杭州女性活跃用户", Set.of("gender=女", "city=杭州"), crowd);
        System.out.println("  人群「" + c.name() + "」命中标签 " + c.tags() + " -> 用户 " + c.users());

        System.out.println();
        System.out.println("【5. 可解释投放】");
        System.out.println("  圈选结果可解释：命中「性别=女」+「城市=杭州」，共 " + c.users().size() + " 人，可放心投放。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把上面的端到端流水线补全：加 OneID 冲突裁决、实时幂等去重、兴趣衰减 TopN 三个环节。
 * 2. 设计一个「圈选条件表达式」数据结构，支持 AND/OR/NOT 三种运算，并输出命中标签与人数。
 * 3. 思考题：实时标签与离线标签并存时，圈选「高价值活跃用户」该读实时还是离线？如何保证两者口径可对平？
 * ============================================================
 */

/*
 * ============================================================
 * 本章综合练习（无参考答案）
 * ------------------------------------------------------------
 * 【场景】
 * 某电商平台要上线「高价值女性用户」精准投放：给「女性、近 30 天活跃、近 30 天累计消费超过 500 元、兴趣为数码或美妆」的用户打一个组合人群包，投放站内广告。数据来自埋点、订单、实名认证三套系统，且存在同一用户多端登录（手机、网页、App）的情况。
 *
 * 【呼应】画像收口前序增长/观测/数仓/会员，为推荐与投放闭环。
 * 【任务】
 * 1. 定义标签字典：gender（枚举，白名单校验）、is_active_30d（布尔，实时）、gmv_30d_fen（数值，>=0，单位分）、interest（枚举，白名单校验），写明口径、来源、版本。
 * 2. 用并查集把「手机、网页、App」三端 ID 归并到唯一 OneID，并处理弱关联（设备指纹）的门槛。
 * 3. 用滚动窗口计算近 30 天活跃与近 30 天累计消费金额（金额用分存，不除零、不溢出）。
 * 4. 用时间衰减 + TF-IDF 给兴趣标签加权，选出「数码 / 美妆」TopN。
 * 5. 构建倒排索引，圈选「gender=女 AND is_active_30d=true AND gmv_30d_fen>=50000 AND (interest=数码 OR interest=美妆)」，输出命中人群、命中标签、人数。
 * 6. 用位图压缩人群包，并给人群包加元信息（人群名、标签条件、人数、生成时间）。
 *
 * 【验收清单】
 * [ ] 标签字典枚举白名单能拦截非法值（如 gender=男性、gmv_30d_fen=负数）
 * [ ] OneID 归并能合并多端 ID，且弱关联低于门槛时不误并
 * [ ] 滚动窗口「近 30 天」边界正确，旧天滑出窗口后统计正确
 * [ ] 兴趣加权后「小众但精准」的类目能浮到 TopN
 * [ ] 圈选结果人数正确，且能说出命中哪些标签、各多少人
 * [ ] 位图人群包包含元信息，投放方拿到即可用、可追溯
 * [ ] 全流程金额用分（long）存储，0 error 0 warning 编译通过
 * ============================================================
 */
