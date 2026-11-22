/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：88-08
 * 课名：质检抽检与评分
 * ------------------------------------------------------------
 * 知识点：
 *   - **质检两层：机检全量 + 人工抽检**：**机检管「可判定的硬规则」**（未用敬语、超时不回复、无结束语、禁语），**人工管「需要理解语境的软规则」**（方案是否合理、情绪是否安抚）——**两层各司其职**。
 *   - **机检规则是扣分制**：**未用敬语 -10、响应超时 -15、无结束语 -5、禁语直接不合格**——**扣分项都可从会话时间戳与文本自动判定**。
 *   - **抽检比例是成本与风险的平衡**：**机检全量兜底 + 人工抽 5% 深度评分**——**抽检样本要按「低分会话优先」倾斜，不是随机抽**。
 *   - **评分联动培训**：**<80 培训、80~85 关注、>=85 正常**——**质检的产出不是罚单，是培训清单与话术优化项**。
 *   - **禁语一票否决**：**「不归我管」「你自己看」直接不合格**——**与 87-02 敏感词同一机制：质量打分、合规一票**。
 *   - 易错点：机检只数关键词不管上下文；抽检纯随机（低分会话才是金矿）；质检结果不回流培训；扣分项与绩效强挂钩导致坐席逆向优化；禁语表不更新。
 * ============================================================
 */

package com.heima.ch88;

public class SessionQc {
    static final int NO_GREETING = 10;        // 未用敬语
    static final int TIMEOUT_REPLY = 15;      // 响应超时
    static final int NO_CLOSING = 5;          // 无结束语

    record Session(String id, boolean greeting, boolean timeoutReply, boolean closing, boolean forbidden) {
        int score() {
            if (forbidden) {
                return 0;
            }
            int s = 100;
            if (!greeting) {
                s -= NO_GREETING;
            }
            if (timeoutReply) {
                s -= TIMEOUT_REPLY;
            }
            if (!closing) {
                s -= NO_CLOSING;
            }
            return s;
        }

        String grade() {
            if (forbidden) {
                return "不合格（禁语）";
            }
            int s = score();
            return s < 80 ? "培训" : s < 85 ? "关注" : "正常";
        }
    }

    public static void main(String[] args) {
        Session[] sessions = new Session[20];
        for (int i = 0; i < 20; i++) {
            sessions[i] = new Session("S" + (i + 1), true, false, true, false);   // 默认满分
        }
        sessions[2] = new Session("S3", false, false, true, false);               // -10
        sessions[7] = new Session("S8", false, false, true, false);               // -10
        sessions[11] = new Session("S12", true, false, true, false);              // 满分
        sessions[13] = new Session("S14", true, true, false, false);              // -20 -> 80
        sessions[18] = new Session("S19", true, true, false, false);              // -20 -> 80

        System.out.println("【1. 机检规则（全量 20 会话）】");
        System.out.println("  未用敬语 -10    响应超时 -15    无结束语 -5    禁语一票不合格");
        System.out.println("  评分 = 100 - 扣分；<80 培训、80~85 关注、>=85 正常");

        System.out.println();
        System.out.println("【2. 机检结果】");
        int sum = 0;
        int training = 0;
        int watch = 0;
        int full = 0;
        for (Session s : sessions) {
            sum += s.score();
            if (s.score() == 100) {
                full++;
            }
            if (s.grade().equals("培训")) {
                training++;
            } else if (s.grade().equals("关注")) {
                watch++;
            }
            if (!s.grade().equals("正常")) {
                System.out.printf("  %-4s 评分 %d -> %s（机检命中：敬语 %s / 超时 %s / 结束语 %s）%n",
                        s.id(), s.score(), s.grade(),
                        s.greeting() ? "√" : "×", s.timeoutReply() ? "×" : "√",
                        s.closing() ? "√" : "×");
            }
        }
        System.out.printf("  其余 %d 条判「正常」（%d 条满分、2 条 90 分未用敬语）；平均分 %.2f%n",
                sessions.length - training - watch, full, sum * 1.0 / sessions.length);

        System.out.println();
        System.out.println("【3. 人工抽检 5%：低分会话优先】");
        System.out.printf("  20 会话抽 1 条 -> 抽 S14（机检 80 分，最接近培训线的金矿）；人工深度评分 92：");
        System.out.println();
        System.out.println("  超时是等用户上传凭证（合理），结束语其实有（表情包未识别）-> 复核改 95，机检规则加白名单");
        System.out.println("  抽检不是随机抽：机检低分的会话才是人工规则优化的金矿，随机抽 5% 大部分是重复确认。");

        System.out.println();
        System.out.println("【4. 评分联动培训：产出清单而不是罚单】");
        System.out.println("  S3/S8 未用敬语 -> 敬语提醒配置到工作台（软拦截）；S14/S19 响应节奏 -> 培训排期；");
        System.out.println("  质检的平均分是仪表盘，扣分项的分布才是方向盘——分布告诉我们下一周培训什么。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 新增机检规则「单会话转接 >= 3 次 -10」，设计触发样例并讨论转接多是不是坐席的错。
 * 2. 把抽检从 5% 改成「机检 <85 全抽 + 其余随机 1%」，重算抽检工作量，对比两种策略的金矿命中率。
 * 3. 思考题：禁语「不归我管」有时是事实（商家责任）——禁语一票否决会不会冤枉？话术库该怎么给替代说法？
 * ============================================================
 */
