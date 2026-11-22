# 商家结算与平台账务设计（com.heima.ch86）

`package com.heima.ch86`

| 编号 | 课名 | 文件 |
| --- | --- | --- |
| 86-01 | 结算全景与四种钱 | [SettlementOverview.java](SettlementOverview.java) |
| 86-02 | 佣金计算与费率阶梯 | [CommissionCalc.java](CommissionCalc.java) |
| 86-03 | 优惠成本分摊 | [SubsidySplit.java](SubsidySplit.java) |
| 86-04 | 售后与结算冲抵 | [SettlementClawback.java](SettlementClawback.java) |
| 86-05 | 结算单生成与账期 | [SettlementBill.java](SettlementBill.java) |
| 86-06 | 商家对账与差异 | [MerchantRecon.java](MerchantRecon.java) |
| 86-07 | 提现与风控 | [WithdrawRisk.java](WithdrawRisk.java) |
| 86-08 | 发票与结算凭证 | [InvoiceFlow.java](InvoiceFlow.java) |
| 86-09 | 资金安全三道闸 | [SettlementGuard.java](SettlementGuard.java) |
| 86-10 | 结算报表与经营指标 | [SettlementMetrics.java](SettlementMetrics.java) |
| 86-11 | 综合案例：一个结算周期的全链路 | [SettlementCase.java](SettlementCase.java) |

> 练习题在每课文件末尾的注释块中，无参考答案。

## 本章综合练习

### 综合题：结算中台的半月周期落地

**场景**

平台半月结算周期（11-16 ~ 11-30）结束：3000 家商家、42 万笔订单、用户实付 2.1 亿，联合券/平台券/商家券并存，售后率 8%。财务要求「每一张结算单都能从用户实付一路回溯到打款凭证，三方守恒分毫不差」，运营要求「take rate、售后率、补贴消耗三个指标按商家可下钻」。请设计结算中台的核心链路并给出验证数据。

**任务**
1. 立四科目的账：货款、佣金、服务费、补贴各回各的账，验证「用户实付 = 商家实收 + 平台净收」在单笔、单商家、全局三层都守恒。
2. 算佣金：品类费率 + 月销阶梯分段递进 + 最低佣金 + 费率兜底，给出「分段递进 vs 两种全额口径」的差额对比。
3. 摊优惠：联合券按合同比例拆平台/商家承担，商家承担部分按子单最大余额法分摊，佣金基数与分摊同源，验证守恒。
4. 冲售后：整行退与比例退的四科目冲抵（货款/佣金/服务费/补贴追回），尾差进取整科目，换货不动钱，负结算挂账。
5. 闭环资金：结算单状态机与账期、商家对账三类差异自动分流、提现风控打分 + 80% 限额 + 准备金三道闸串联、发票蓝红守恒，最后用「用户实付净 = 商家实收 + 平台净收」关账。

**验收清单**
- [ ] 四科目分账清晰，三层守恒（单笔/单商家/全局）都有实测数字，任何一层对不上能定位到科目。
- [ ] 佣金阶梯分段递进且口径唯一，费率兜底与最低佣金都有验证。
- [ ] 优惠分摊与佣金基数同源，平台承担进营销预算账，商家结算单里看不到平台的补贴。
- [ ] 售后四科目联动冲抵，尾差有科目吸收，负结算挂账不打负款。
- [ ] 提现三道闸串联且有证据链，发票蓝红守恒，take rate 可按商家下钻。

> 同一道题也写在 [SettlementCase.java](SettlementCase.java) 文件末尾的注释块中，无参考答案；完整笔记见 [第86章-商家结算与平台账务设计.md](../../../../../../../黑马Java课程笔记/第86章-商家结算与平台账务设计.md) 的「本章综合练习」一节。
