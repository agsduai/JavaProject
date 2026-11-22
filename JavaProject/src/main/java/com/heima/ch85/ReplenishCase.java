/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：85-11
 * 课名：综合案例：大促后补货闭环
 * ------------------------------------------------------------
 * 知识点：
 *   - **补货闭环是一条六段流水线**：**同步校准 -> ABC/健康 -> ROP 触发 -> 采购执行 -> 在途跟踪 -> 收货上架**，**中间任何一段掉链子，最后都对不了账**。
 *   - **三本账贯穿始终**：**实物账（期初-销售+入库=期末）、可售账（实物-预占-占用）、在途账（三段之和=PO 未关闭量）**——**调拨在三个仓库之间移动实物但不改变总量**。
 *   - **同步校准是闭环的第一步**：**大促流量大，推送丢失概率高**，**先校准再触发，否则补货单建立在错的账上**。
 *   - **异常要在闭环里闭环**：**拒收批全检挽回 98.5% 的好货**，**缺口由调拨兜底**，**校准差异留痕**——**异常不是流程外的事，是流程内的一站**。
 *   - **对账对的是「恒等式」不是「总数差不多」**：**每个恒等式都能定位到具体环节**，**实物账断了查出入库，可售账断了查预占，在途账断了查 ASN**。
 *   - 易错点：校准与触发并发跑；退供的 2 件计入实物入库；调拨两头都记库存（重复）；拒收整批退回（98.3% 的好货跟着走）；对账只对总额不对恒等式。
 * ============================================================
 */

package com.heima.ch85;

public class ReplenishCase {
    static final int LEAD_DAYS = 4;
    static final double DAILY = 40;
    static final double SS = 22;

    public static void main(String[] args) {
        System.out.println("【1. 同步校准：大促后先对账，再谈补货】");
        long center = 152;
        long wmsSnapshot = 150;
        long calibDiff = wmsSnapshot - center;
        System.out.printf("  北京仓 M1 冷鲜牛乳：中心 %d vs WMS 快照 %d -> 校准 %+d 件（大促推送丢了一笔扣减）%n",
                center, wmsSnapshot, calibDiff);
        center = wmsSnapshot;
        System.out.println("  校准留痕：差异 -2 记入校准账，实物账联动可售重算——先有准的账，才有对的补货单。");

        System.out.println();
        System.out.println("【2. ABC 与健康：5 个 SKU 分层（大促后快照）】");
        String[][] abcs = {
                {"M1 冷鲜牛乳", "A", "150/40 = 3.8 天", "健康"},
                {"M2 保温杯", "B", "300/6 = 50 天", "缓慢"},
                {"M3 洗衣液", "B", "500/8 = 62.5 天", "缓慢（A 类标准下超龄，B 类可接受）"},
                {"M4 实木书桌", "C", "500/8 = 62.5 天", "缓慢"},
                {"M5 手机壳", "C", "260/2 = 130 天", "滞销"}};
        for (String[] r : abcs) {
            System.out.printf("  %-10s %s类  周转 %s  %s%n", r[0], r[1], r[2], r[3]);
        }
        System.out.println("  M5 手机壳滞销：不补货，进清仓清单——ABC 分层决定「谁值得补」。");

        System.out.println();
        System.out.println("【3. ROP 触发：现有 + 在途 vs ROP = 日均 x L + SS】");
        double rop = DAILY * LEAD_DAYS + SS;
        System.out.printf("  M1（北京）：ROP = %.0f x %d + %.0f = %.0f；现有 %d + 在途 0 = %d -> %s%n",
                DAILY, LEAD_DAYS, SS, rop, center, center,
                center < rop ? "触发补货" : "不触发");
        double rop2 = 12 * 6 + 8;
        System.out.printf("  M2（广州）：ROP = 12 x 6 + 8 = %.0f；现有 60 + 在途 0 = 60 -> %s%n",
                rop2, 60 < rop2 ? "触发补货" : "不触发");
        double rop3 = 120 * 3 + 45;
        System.out.printf("  M3（上海）：ROP = 120 x 3 + 45 = %.0f；现有 500 + 在途 100 = 600 -> %s%n",
                rop3, 600 >= rop3 ? "不触发（在途顶住了）" : "触发补货");
        System.out.println("  M4/M5 按 ABC 分层不在补货范围。共触发 2 张补货单。");

        System.out.println();
        System.out.println("【4. 采购执行：MOQ、分批到货、抽检拒收】");
        double targetM1 = rop + DAILY * 7;
        long qtyM1 = (long) Math.ceil(targetM1 - center);
        System.out.printf("  PO-85-01：M1 补 %d 件（目标水位 %.0f - 现有 %d），MOQ 300 满足，北岭牧场 @9.80 -> ORDERED%n",
                qtyM1, targetM1, center);
        System.out.println("  PO-85-02：M2 补 200 件（水位 164 凑不满 MOQ 200，按 MOQ 起订多压 36 件）-> ORDERED");
        System.out.println();
        System.out.println("  PO-85-01 第一批 130 件到货：批 130 -> 抽样 n=32，Ac=0，Re=1；检出 1 件不良 -> 拒收转全检");
        System.out.printf("  全检 130 件挑出 2 件不良 -> %d 件合格上架，2 件退供应商索赔（不良率 %.2f%% > AQL 1.0）%n",
                128, 2 * 100.0 / 130);
        System.out.printf("  PO-85-01 未关闭 = %d - %d - %d = %d 件（第二批在途）-> PARTIAL%n",
                qtyM1, 128L, 2L, qtyM1 - 128 - 2);
        System.out.println("  拒收不是整批退回：98.5% 的好货照常上架，断货不等人。");

        System.out.println();
        System.out.println("【5. 调拨兜底：广州仓 M1 可售见底，上海仓匀 117 件】");
        long gzPhysical = 15;
        long gzReserved = 12;
        long gzAvail = gzPhysical - gzReserved;
        long shPhysical = 200;
        long shSafety = 60;
        long gzTarget = 120;
        long transfer = gzTarget - gzAvail;
        System.out.printf("  广州可售 %d - %d = %d 件，缺口 %d 件；上海可调 %d - %d = %d 件 -> 调 %d 件（2 天到）%n",
                gzPhysical, gzReserved, gzAvail, transfer,
                shPhysical, shSafety, shPhysical - shSafety, transfer);
        System.out.printf("  上海调后 %d 件 >= 安全库存 %d -> 通过；广州收货后 %d 件，可售恢复到 %d%n",
                shPhysical - transfer, shSafety, gzPhysical + transfer, gzPhysical + transfer - gzReserved);

        System.out.println();
        System.out.println("【6. 三本账对账：M1 的本期闭环】");
        long bjOpen = center;
        long bjSold = 60;
        long bjIn = 128;
        long bjClose = bjOpen - bjSold + bjIn;
        System.out.println("  实物账（M1 三仓合计，调拨是内部转移不改总量）：");
        long openTotal = bjOpen + shPhysical + gzPhysical;
        long closeTotal = bjClose + (shPhysical - transfer) + (gzPhysical + transfer);
        System.out.printf("    期初 %d + %d + %d = %d 件%n", bjOpen, shPhysical, gzPhysical, openTotal);
        System.out.printf("    期末 %d(京 %d-%d+%d) + %d(沪) + %d(广) = %d 件%n",
                bjClose, bjOpen, bjSold, bjIn, shPhysical - transfer, gzPhysical + transfer, closeTotal);
        System.out.printf("    校验：期初 %d - 销售 %d + 入库 %d = %d -> %s（退供的 2 件走采购账，不入实物账）%n",
                openTotal, bjSold, bjIn, openTotal - bjSold + bjIn,
                closeTotal == openTotal - bjSold + bjIn ? "守恒" : "不守恒");
        System.out.println("  可售账：");
        long bjReserved = 45;
        long availTotal = closeTotal - bjReserved - gzReserved;
        System.out.printf("    实物 %d - 预占（京 %d + 广 %d）- 占用 0 = 可售 %d；行级 %d + %d + %d = %d -> %s%n",
                closeTotal, bjReserved, gzReserved, availTotal,
                bjClose - bjReserved, shPhysical - transfer, gzPhysical + transfer - gzReserved,
                (bjClose - bjReserved) + (shPhysical - transfer) + (gzPhysical + transfer - gzReserved),
                availTotal == (bjClose - bjReserved) + (shPhysical - transfer) + (gzPhysical + transfer - gzReserved)
                        ? "守恒" : "不守恒");
        System.out.println("  在途账：");
        long poOpen1 = qtyM1 - 128 - 2;
        long inFlight = poOpen1 + 200;
        System.out.printf("    PO-85-01 第二批 %d（运输在途）+ PO-85-02 %d（未发）= %d 件 == PO 未关闭合计 %d -> %s%n",
                poOpen1, 200, inFlight, poOpen1 + 200,
                inFlight == poOpen1 + 200 ? "守恒" : "不守恒");
        System.out.println("  指标：拒收批挽回率 128/130 = 98.5%；调拨时效 2 天；校准修正 -2 件留痕；M5 进清仓清单。");
        System.out.println("  三个恒等式各自闭环，任何一笔对不上都能定位到：出入库查实物账、预占查可售账、ASN 查在途账。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把北京仓销售出库改成 100 件，重算期末与三个恒等式，验证实物账仍然守恒。
 * 2. 给 PO-85-01 第二批 192 件改成「到货 185 件、短装 7 件（3.6% 超 2% 阈值）」，走差异单流程并重算在途账。
 * 3. 思考题：如果校准（-2）和 ROP 触发（150 < 182）在同一个秒内并发执行，补货量会差 2 件——先校准后触发为什么必须是硬顺序？
 * ============================================================
 */

/*
 * ============================================================
 * 本章综合练习（无参考答案）
 * ------------------------------------------------------------
 * 【场景】
 * 大促后第一周：日销回落到平日 1.2 倍，8 个区域仓 + 2 个生鲜仓共 4000 个 SKU，1200 家供应商，本月补货预算 800 万。运营要求「有货率 > 98%、周转 < 35 天、滞销占比 < 5%」，财务要求「每一笔入库都能对到采购单、每一笔差异都有差异单」。请设计补货中台的核心链路并给出验证数据。
 * 【呼应】库存贯穿账务与跨境。
 * 【任务】
 * 1. 立两本账：定义实物账与销售账（可售 = 实物 - 预占 - 占用），给出盘点差异单流程，验证「可售合计 = 实物合计 - 预占合计 - 占用合计」的恒等式。
 * 2. 通同步：设计版本号单调合并 + 全量校准触发规则（连续缺口 >= 2 或 24 小时），演示乱序、重复、丢失三种消息的处理与校准差异账。
 * 3. 算补货：ABC 分类、周转天数、移动平均/指数平滑选型（用 MAE 比较）、SS = z·σ·√L、ROP 与补货量、EOQ 参考批量，每个公式给出实测数字。
 * 4. 执行闭环：采购单状态机与供应商评分（准时率/合格率/价格分）、MOQ 与份额分配、在途三段账本与 ASN 核对、收货三单匹配与 GB/T 2828.1 抽样（Ac/Re）、拒收转全检。
 * 5. 对三本账：实物账（期初-销售+入库=期末）、可售账（实物-预占-占用）、在途账（三段之和=PO 未关闭量）各出一组守恒校验，任何一笔对不上都能定位到环节。
 * 【验收清单】
 * [ ] 两本账定义清晰，盘点差异必须走差异单，可售恒等式有实测数字。
 * [ ] 同步合并能处理乱序/重复/丢失三种消息，校准触发规则可复现且校准频率有告警。
 * [ ] 预测选型用 MAE 数据说话，SS/ROP/EOQ 三个公式都用同一套参数算出来。
 * [ ] 采购、在途、收货三段各自有状态机与阈值（份额上限、短装 2%、Ac/Re），异常处理有证据。
 * [ ] 三个恒等式全部守恒，对不上时能定位到具体环节而不是「大概没问题」。
 * ============================================================
 */
