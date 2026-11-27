/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 68-01
 * 课名：分级脱敏与日志防泄漏
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】实现结构化字段（手机号、身份证、邮箱）的脱敏规则，并对自由文本套用同一套规则兜底，最后校验脱敏后的日志不再包含明文手机号。
 *   - 【考核点】正则替换、分组引用、自由文本兜底、泄漏自检
 *   - 【易错点】只脱敏结构化字段，忽略日志正文；正则写错导致脱一半；脱敏后未做断言
 *   - 【提示】手机号保留前 3 后 4；身份证保留前 6 后 4；自由文本先做手机号替换再统一检查
 * ============================================================
 */

package com.heima.practice.enterprise;

// ==================== 示例代码 ====================

import java.util.LinkedHashMap;
import java.util.Map;

public class DataMaskingPipeline {
    static String maskPhone(String text) {
        return text.replaceAll("(\\d{3})\\d{4}(\\d{4})", "$1****$2");
    }

    static String maskIdCard(String text) {
        return text.replaceAll("(\\d{6})\\d{8}(\\w{4})", "$1********$2");
    }

    static String maskEmail(String text) {
        int at = text.indexOf('@');
        if (at <= 1) {
            return text;
        }
        return text.charAt(0) + "***" + text.substring(at - 1);
    }

    public static void main(String[] args) {
        Map<String, String> log = new LinkedHashMap<>();
        log.put("phone", "13812345678");
        log.put("idCard", "110101199001011234");
        log.put("email", "zhangsan@example.com");
        log.put("note", "客户反馈手机号 13812345678 打不通，身份证 110101199001011234 已核验");

        System.out.println("原始：" + log);
        String phone = maskPhone(log.get("phone"));
        String idCard = maskIdCard(log.get("idCard"));
        String email = maskEmail(log.get("email"));
        String note = maskIdCard(maskPhone(log.get("note")));
        System.out.println("脱敏：phone=" + phone + "，idCard=" + idCard + "，email=" + email);
        System.out.println("自由文本：" + note);

        boolean phoneLeak = note.contains("13812345678");
        boolean idLeak = note.contains("110101199001011234");
        System.out.println("正文是否仍有明文手机号：" + phoneLeak + "，明文身份证：" + idLeak);
        System.out.println("结论：结构化字段按列脱敏，自由文本必须用同一套规则兜底，最后用断言自检");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 增加“地址脱敏”（保留到街道、门牌打码）与“银行卡保留 BIN 前 6 后 4”，并说明各自为什么这样设计。
 * 2. 写一个日志安全断言工具：输入一行日志，检测手机号/身份证/长 token 模式，命中则告警。
 * 3. 挑战：讨论“输入时脱敏”与“输出前脱敏”的差异，举一个输入时脱敏破坏业务的例子，并给出你的落点选择。
 * ============================================================
 */
