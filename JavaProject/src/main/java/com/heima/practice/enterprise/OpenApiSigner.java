/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 64-01
 * 课名：开放平台签名与防重放
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】实现开放接口签名：参数按键排序拼接后加 secret 做 SHA-256，服务端校验签名、时间窗与 nonce；演示篡改参数、重放 nonce 两类攻击被拒。
 *   - 【考核点】参数规范化、MessageDigest、时间窗、nonce 去重
 *   - 【易错点】拼接顺序不固定导致签名不稳定；不校验时间窗；nonce 不落地去重
 *   - 【提示】先按键名字典序排序再拼；签名串里必须包含 timestamp 与 nonce；服务端保存已用 nonce 并校验时间差
 * ============================================================
 */

package com.heima.practice.enterprise;

// ==================== 示例代码 ====================

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class OpenApiSigner {
    static String sign(Map<String, String> params, String secret) throws Exception {
        List<String> keys = new ArrayList<>(params.keySet());
        keys.sort(Comparator.naturalOrder());
        StringBuilder raw = new StringBuilder();
        for (String key : keys) {
            if (raw.length() > 0) {
                raw.append('&');
            }
            raw.append(key).append('=').append(params.get(key));
        }
        raw.append("&secret=").append(secret);

        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] bytes = digest.digest(raw.toString().getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder();
        for (byte b : bytes) {
            hex.append(String.format("%02x", b));
        }
        return hex.toString();
    }

    public static void main(String[] args) throws Exception {
        Map<String, String> request = new LinkedHashMap<>();
        request.put("appId", "app-1001");
        request.put("nonce", "n-20261127");
        request.put("timestamp", "1764200000");
        request.put("amount", "9900");
        String secret = "s3cr3t";

        String signature = sign(request, secret);
        System.out.println("参与签名：" + request);
        System.out.println("签名（前 16 位）：" + signature.substring(0, 16) + "...");

        Map<String, String> tampered = new LinkedHashMap<>(request);
        tampered.put("amount", "1");
        System.out.println("篡改金额后签名一致？" + sign(tampered, secret).equals(signature));

        Set<String> usedNonce = new HashSet<>(Set.of("n-20261127"));
        System.out.println("重放 nonce 被拒？" + usedNonce.contains(request.get("nonce")));

        long serverNow = 1764200100L;
        long ts = Long.parseLong(request.get("timestamp"));
        System.out.println("时间窗 300s 内？" + (Math.abs(serverNow - ts) <= 300));
        System.out.println("结论：签名防篡改、nonce 防重放、时间窗防旧请求，三者缺一不可");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把 secret 换成“双密钥并行期”：新旧两把密钥都能验签，旧密钥下线后旧签名被拒，输出迁移时间线。
 * 2. 实现“签名 + 请求体摘要”：当参数放在 body 里时，对 body 的 SHA-256 也纳入签名，说明为什么不能只签 URL。
 * 3. 挑战：构造一个“抓包原样重发”的攻击时序，说明只做签名不做 nonce/时间窗时为什么仍不安全；再给出两层防御。
 * ============================================================
 */
