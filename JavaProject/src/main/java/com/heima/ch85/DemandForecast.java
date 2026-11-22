/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：85-04
 * 课名：需求预测与安全库存
 * ------------------------------------------------------------
 * 知识点：
 *   - **预测是补货的输入，误差是补货的成本**：**移动平均（MA）只看窗口均值**，**指数平滑（EWMA）按 α 加权追新**——**序列平稳选 MA，趋势/突变多选 EWMA，用 MAE 数据说话**。
 *   - **MAE 是预测的体检指标**：**逐日误差取绝对值再平均**，**同样必须用同一窗口比较**，**窗口不同没有可比性**。
 *   - **安全库存抗的不是「平均需求」，是「波动」**：**SS = z × σ × √L**，**z 由服务水平定（95% → 1.65）**，**σ 是需求标准差**，**L 是补货周期（天）**——**三项任何一项错，安全库存就失效**。
 *   - **服务水平不是越高越好**：**95% → 98% 只多覆盖 3% 的缺货场景，安全库存却要多压 24%**——**每一档服务水平都有价格，要按品类毛利定**。
 *   - **√L 说明补货周期是平方根级放大器**：**周期从 3 天拖到 12 天，√L 翻一倍**，**缩短补货周期比压安全库存划算得多**。
 *   - 易错点：σ 用总体公式（除 n）而不是样本公式（除 n−1）；预测窗口与比较窗口不一致；z 值拍脑袋；L 用「希望的天数」而不是「真实的采购+入库周期」。
 * ============================================================
 */

package com.heima.ch85;

public class DemandForecast {
    static final double[] SALES = {82, 78, 90, 85, 95, 88, 92, 84, 79, 91, 86, 94, 89, 87};
    static final int WINDOW = 7;          // MA 窗口
    static final double ALPHA = 0.3;      // EWMA 平滑系数
    static final int LEAD_TIME = 3;       // 补货周期（天）：下单 -> 到货上架

    public static void main(String[] args) {
        double mean = 0;
        for (double v : SALES) {
            mean += v;
        }
        mean /= SALES.length;
        System.out.println("【1. 14 天日销量序列（SKU-M01 冷鲜牛乳）】");
        for (int i = 0; i < SALES.length; i++) {
            System.out.printf("  第 %2d 天：%5.0f  %s%n", i + 1, SALES[i],
                    SALES[i] > mean ? "高于均值" : SALES[i] < mean ? "低于均值" : "等于均值");
        }
        System.out.printf("  均值 %.2f 件/天，序列在均值附近随机波动、无明显趋势%n", mean);

        System.out.println();
        System.out.println("【2. 移动平均 MA7：明天 = 最近 7 天均值】");
        double ma7Mae = 0;
        int ma7Count = 0;
        for (int i = WINDOW; i < SALES.length; i++) {
            double sum = 0;
            for (int k = i - WINDOW; k < i; k++) {
                sum += SALES[k];
            }
            double forecast = sum / WINDOW;
            double err = Math.abs(SALES[i] - forecast);
            ma7Mae += err;
            ma7Count++;
            System.out.printf("  预测第 %2d 天 = %6.2f（用第 %d~%d 天），实际 %5.0f，误差 %.2f%n",
                    i + 1, forecast, i - WINDOW + 1, i, SALES[i], err);
        }
        ma7Mae /= ma7Count;
        System.out.printf("  MAE(MA7) = %.2f 件（同一窗口 %d 天）%n", ma7Mae, ma7Count);

        System.out.println();
        System.out.println("【3. 指数平滑 EWMA（α=0.3）：F(t) = α·A(t-1) + (1-α)·F(t-1)】");
        double[] f = new double[SALES.length];
        f[0] = SALES[0];
        for (int i = 1; i < SALES.length; i++) {
            f[i] = ALPHA * SALES[i - 1] + (1 - ALPHA) * f[i - 1];
        }
        for (int i = 0; i < SALES.length; i++) {
            System.out.printf("  第 %2d 天：预测 %6.2f  实际 %5.0f%s%n",
                    i + 1, f[i], SALES[i],
                    i >= WINDOW ? String.format("  误差 %.2f", Math.abs(SALES[i] - f[i])) : "（预热期）");
        }
        double ewmaMae = 0;
        for (int i = WINDOW; i < SALES.length; i++) {
            ewmaMae += Math.abs(SALES[i] - f[i]);
        }
        ewmaMae /= ma7Count;
        System.out.printf("  MAE(EWMA) = %.2f 件（与 MA7 同窗口比较）%n", ewmaMae);
        System.out.println(ma7Mae < ewmaMae
                ? "  结论：MA7 更准——序列均值平稳、波动随机，EWMA 的「追新」反而被 95/94 两个尖峰拉偏。"
                : "  结论：EWMA 更准——序列有趋势，加权追新跟得上。");

        System.out.println();
        System.out.println("【4. 需求标准差 σ 与安全库存 SS = z·σ·√L】");
        double sqSum = 0;
        for (double v : SALES) {
            sqSum += (v - mean) * (v - mean);
        }
        double sigma = Math.sqrt(sqSum / (SALES.length - 1));     // 样本标准差：除 n-1
        System.out.printf("  σ（样本标准差，除 n-1）= %.2f 件%n", sigma);
        double z = 1.65;
        double ss = z * sigma * Math.sqrt(LEAD_TIME);
        System.out.printf("  服务水平 95%% -> z = %.2f；补货周期 L = %d 天 -> √L = %.3f%n",
                z, LEAD_TIME, Math.sqrt(LEAD_TIME));
        System.out.printf("  SS = %.2f × %.2f × %.3f = %.2f -> 向上取整 %d 件%n",
                z, sigma, Math.sqrt(LEAD_TIME), ss, (int) Math.ceil(ss));
        System.out.println("  σ 抗的是「每天卖多少的波动」，√L 抗的是「到货前要撑几天」——两个因子缺一不可。");

        System.out.println();
        System.out.println("【5. 服务水平的价格：90% / 95% / 98% 的 SS 对比】");
        double[] zs = {1.28, 1.65, 2.05};
        int[] ssRounded = new int[zs.length];
        for (int i = 0; i < zs.length; i++) {
            ssRounded[i] = (int) Math.ceil(zs[i] * sigma * Math.sqrt(LEAD_TIME));
            System.out.printf("  服务水平 %.0f%%（z=%.2f）-> SS = %d 件%n",
                    i == 0 ? 90.0 : i == 1 ? 95.0 : 98.0, zs[i], ssRounded[i]);
        }
        System.out.printf("  95%% -> 98%% 只多覆盖 3%% 的缺货场景，SS 却从 %d 涨到 %d（+%d 件，+%.0f%%）%n",
                ssRounded[1], ssRounded[2], ssRounded[2] - ssRounded[1],
                (ssRounded[2] - ssRounded[1]) * 100.0 / ssRounded[1]);
        System.out.println("  服务水平每加一档都有持有成本，按品类毛利定档：高毛利急缺的定 98%，低毛利定 90%。");
        System.out.println("  L 是平方根级放大器：周期 3 天拖到 12 天，√L 从 1.73 涨到 3.46，SS 直接翻倍——");
        System.out.println("  所以缩短补货周期（85-07 在途管理）比一味压安全库存划算得多。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把 α 改成 0.6 重算 MAE(EWMA)，说明 α 越大对尖峰越敏感还是越迟钝、什么时候该调大。
 * 2. 把 L 从 3 天改成 12 天，重算 SS，验证「√L 翻倍、SS 翻倍」这句话。
 * 3. 思考题：大促当天销量是平日的 8 倍，用历史 14 天算出的 σ 完全失效——大促备货该怎么另算？说出你的口径。
 * ============================================================
 */
