/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：91-06
 * 课名：路径分析
 * ------------------------------------------------------------
 * 知识点：
 *   - **路径分析看「用户按什么顺序走」**：**漏斗是预设路径的完成率**，**路径分析是真实路径的 TopN**——**两者互补：漏斗验证设计，路径发现意外**。
 *   - **路径取「首 K 步」防爆炸**：**完整路径组合指数增长**，**取会话内前 3 步做 TopN**——**「首页 -> 搜索 -> 详情」这类主干路径一眼可见**。
 *   - **去连续重复**：**同页面连续刷新算一步**——**不去重的话「首页×20」霸榜**。
 *   - **路径分sök化按入口拆**：**搜索进入与活动页进入的主干路径不同**——**按入口拆 TopN 才能发现真问题**。
 *   - **路径分析发现「意外路径」**：**「详情 -> 详情 -> 详情」连续跳转说明搜索结果不精准**——**这是漏斗永远发现不了的洞察**。
 *   - 易错点：全路径 TopN（组合爆炸）；不去连续重复；不分入口；把「路径」当「漏斗」比转化率；样本量太小就下结论。
 * ============================================================
 */

package com.heima.ch91;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class PathAnalysis {
    record PathStat(List<String> prefix, int count) {
        String key() {
            return String.join(" -> ", prefix);
        }
    }

    public static void main(String[] args) {
        // 10 个会话的页面序列（已按 91-02 切分）
        List<List<String>> sessions = List.of(
                List.of("首页", "搜索", "详情", "下单"),
                List.of("首页", "搜索", "详情", "详情", "下单"),
                List.of("首页", "搜索", "详情", "下单"),
                List.of("首页", "活动页", "详情", "下单"),
                List.of("首页", "搜索", "搜索", "详情"),
                List.of("首页", "搜索", "详情"),
                List.of("首页", "活动页", "详情"),
                List.of("首页", "搜索", "详情", "下单"),
                List.of("首页", "活动页", "首页", "搜索", "详情"),
                List.of("首页", "搜索", "详情", "下单"));
        int k = 3;

        System.out.println("【1. 首 " + k + " 步路径 TopN（连续重复去重，首页 -> 详情 -> 详情 算 2 步）】");
        Map<String, PathStat> stats = new LinkedHashMap<>();
        for (List<String> session : sessions) {
            List<String> prefix = new ArrayList<>();
            String last = null;
            for (String page : session) {
                if (!page.equals(last)) {          // 连续重复去重
                    prefix.add(page);
                    last = page;
                }
                if (prefix.size() == k) {
                    break;
                }
            }
            String key = String.join(" -> ", prefix);
            PathStat old = stats.get(key);
            stats.put(key, new PathStat(new ArrayList<>(prefix), old == null ? 1 : old.count() + 1));
        }
        List<PathStat> top = new ArrayList<>(stats.values());
        top.sort(Comparator.comparingInt(PathStat::count).reversed());
        int rank = 1;
        for (PathStat p : top) {
            System.out.printf("  Top%d（%2d 会话，%2.0f%%）：%s%n",
                    rank++, p.count(), p.count() * 100.0 / sessions.size(), p.key());
        }

        System.out.println();
        System.out.println("【2. 意外路径：漏斗发现不了的洞察】");
        System.out.println("  「首页 -> 搜索 -> 搜索 -> 详情」：连续两次搜索说明第一次搜索结果不精准——");
        System.out.println("  漏斗只数「到没到详情」，路径分析才能发现「为什么绕了远路」。");

        System.out.println();
        System.out.println("【3. 与漏斗的分工】");
        System.out.println("  漏斗（91-03）：预设路径的完成率，验证设计；路径（本课）：真实路径 TopN，发现意外；");
        System.out.println("  「详情 -> 详情」连续跳转是搜索排序的优化信号（87-10 的排序权重联动）。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把 k 改成 4，重算 TopN，观察路径数量怎么爆炸、为什么「首 K 步」是必要约束。
 * 2. 新增「按入口拆分」（搜索进入 vs 活动页进入），分别输出 Top3 路径。
 * 3. 思考题：路径 TopN 里「首页 -> 活动页 -> 首页」来回横跳——这是导航设计问题还是活动入口太深？怎么用数据判别？
 * ============================================================
 */
