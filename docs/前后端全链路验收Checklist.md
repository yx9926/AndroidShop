# 网上商城前后端全链路验收 Checklist

## 最终验收汇总

| 版本和日期 | 验证来源 | 结果 |
|---|---|---|
| Batch 3 · 2026-12-16 | Maven / H2、API 37 Espresso、临时 MySQL 9.4 | 服务端 18 项、Android 联网 17 项及断网 1 项通过。新库 13 表，旧轮播库增量升级两次保留记录 |
| Batch 3.1 · 2026-12-18 | Maven package / Surefire，独立 H2 | 18 项通过，0 失败、错误、跳过 |
| Batch 3.1 · 2026-12-18 | API 37 独立包 AndroidJUnitRunner | 联网阶段 19 项通过、offlineBanner 条件跳过，断网后单独通过，共 20 项。Lint 0 错误、153 警告 |
| 订单权限 · 2026-12-25 | Maven / H2、API 37 独立测试包 | 后端 19 项通过。立即购买与购物车结算各验证商家发货和未发货两种情况，共 4 次通过。发货由电脑端调用管理接口。Lint 0 错误、151 条警告 |

未覆盖生产数据库、实体手机、真实 HTTPS 与 OSS、正式签名。下列早期数据仅作历史对照。

## 历史记录 · 2026 年 12 月 14 日 · 第六至第七阶段

### 当时的验收环境与范围

- 服务端使用 JDK 17 构建，Maven 执行 CatalogTest 和 ShoppingTest，共 5 个测试方法。数据库为隔离的 H2 内存库。
- 客户端使用 Pixel 10 模拟器（Android 17），Espresso 执行 SessionNavigationTest。最终 Gradle 报告共 5 个测试方法，无失败、错误或跳过。另在深色模式、360dp 宽度、120% 字体下运行了 5 条基础用例并检查截图。
- 管理端在 Edge 中以 1120×720 和 375×812 两种视口操作。所有商品均在测试库中发布，测试结束后丢弃。截图中的包裹图为未上传图片时的本地占位图。
- 第七阶段分层后重新运行后端及模拟器测试，各 5 项通过。另在隔离的 MySQL 9.4.0 实例连续执行两次 init.sql，以 validate 模式启动 JAR，按 API_TEST.http 执行 19 个请求并核对预期结果。测试商品初始库存 15，单价 25.50 元，生成 2 笔订单后合计 76.50 元，剩余 12 件。模拟器使用 H2 后端，MySQL 验证使用 HTTP 接口。
- 下表按业务场景记录多组测试的合并结果。未覆盖物理真机、MySQL 8或真实支付。测试订单的金额代表商品合计。

### 当时的十项核心用例

| 编号 | 操作 | 验收标准和结果 | 验证方式 |
| --- | --- | --- | --- |
| 01 | 注册账号、重复注册，再尝试错误和正确密码 | 通过。重名返回 409，密码错误返回 401，注册成功回填用户名，可登录 | 后端、模拟器 |
| 02 | 登录后退出、使用失效令牌访问购物车、切换账号查询订单 | 通过。过期会话清除并回到登录页，其他用户不可读取订单或操作购物车项 | 后端、模拟器 |
| 03 | 空库发布自定义分类商品，编辑价格、替换封面、上下架和筛选 | 通过。公开接口仅展示已上架商品，后台按分类和售罄状态筛选，窄屏可直接编辑 | 后端、浏览器 |
| 04 | 首页输入 Memo 搜索，切换到 Books 分类，打开详情 | 通过。显示匹配商品、价格和简介；完整缓存仍有三件商品 | 模拟器 |
| 05 | 重复加购、调数量、全选、取消勾选、删除最后一项 | 通过。同款合并，金额随选择更新，空车可返回首页 | 后端、模拟器 |
| 06 | 保存默认地址，在三种商品中勾选两种，共三件，连续点击提交 | 通过。地址带入，合计 31.50 元，仅一张订单、两条明细，未选商品保留 | 模拟器 |
| 07 | 已加购商品通过详情页立即购买一件 | 通过。库存减少一件，购物车不变，成功后进入订单列表 | 模拟器 |
| 08 | 竞争最后一件库存、多商品缺货、提交金额与当前价格不一致、重复请求 | 通过。只有一人抢到最后一件，失败不扣库存，相同请求只生成一笔订单 | 后端 |
| 09 | 查询历史订单、打开详情，再对商品改价 | 通过。新订单在前，明细保留成交单价、数量和收货信息 | 后端、模拟器 |
| 10 | 模拟服务不可达，分别检查空缓存和已有缓存，恢复网络后重试；检查页面重建、横竖屏切换、深色与输入地址 | 通过。空缓存可重试，离线详情禁购；联网后恢复，重建后保留个人页，输入地址时仍能看到提交按钮 | 模拟器、截图 |

## 复测步骤

1. 在 mall-server 目录运行 mvn package。仅使用全新测试模拟器和专用 H2 内存库。以下 PowerShell 命令仅供测试，管理密钥随机生成且不写入文件。

   ```powershell
   if (Get-NetTCPConnection -LocalPort 18081 -State Listen -ErrorAction SilentlyContinue) { throw "测试端口已占用，请核对进程" }
   $env:MALL_ADMIN_KEY = [guid]::NewGuid().ToString("N")
   $env:MALL_ADMIN_KEY
   java -jar target/mall-server-0.1.0-SNAPSHOT.jar --server.address=127.0.0.1 --server.port=18081 --spring.datasource.url=jdbc:h2:mem:b31isolated --mall.seed=false
   ```

   在另一个窗口执行 `Get-NetTCPConnection -LocalPort 18081 -State Listen`，确认 OwningProcess 与本次启动日志中的 PID 一致且使用上述内存库。若不一致立即停止测试。管理页面为 http://127.0.0.1:18081/admin.html 。隔离测试包固定连接 10.0.2.2:18081，禁止使用日常业务库，重启此服务会清空测试数据。
2. 单独测试 Android 前重建空库，依次发布 Memo Pad、Atlas 和 Pencil。前后两件属于 Stationery，中间属于 Books。三件均设置单价 10.50、库存 10、简介 Notebook。将前两件按顺序配置为轮播，启用 testCatalog 参数。断网用例需单独在断网模拟器上使用 offlineDevice=true 运行。
3. 连接测试模拟器，在 mall-android 目录执行下列命令。报告位于 app/build/reports/androidTests/connected/debug/index.html。后端在 mall-server 目录执行 mvn test，报告位于 target/surefire-reports。
4. Web 手动复测可在另一临时库新增一件有库存和一件零库存商品，分别尝试上下架、修改售价、分类筛选、售罄筛选与清空筛选，点击刷新核对库存和销量。售罄指库存为零，可能同时处于上架状态。

```powershell
.\gradlew.bat -PisolatedTests=true :app:connectedDebugAndroidTest '-Pandroid.testInstrumentationRunnerArguments.testCatalog=true'
```

### 订单角色复测

默认交易用例检查买家付款后显示「待发货」、无发货或收货按钮，仍可申请退款。跨端联调时在上面的命令追加 `'-Pandroid.testInstrumentationRunnerArguments.waitForMerchant=true'`。立即购买和购物车结算两条用例各等待商家最多 90 秒。待 App 显示「待发货」后，在隔离库 Web 订单管理中对相应订单点击「模拟发货」。App 刷新后继续验证收货、完成、评价和售后。管理密钥只用于 Web 管理端。

## 页面实测截图

[登录](preview/login.png) · [首页](preview/home.png) · [商品详情](preview/detail.png) · [购物车](preview/cart.png) · [深色结算页](preview/dark-checkout.png) · [订单详情](preview/order.png)

[Web 管理台](preview/web.png) · [手机宽度管理台](preview/mobile.png) · [编辑弹窗](preview/editor.png)

## Batch 3 复验步骤

- 在独立库下单，核对管理端的可补货数量。分别取消、超过 30 分钟关闭、支付后申请退款并审批，核对库存、销量、优惠券及重复操作保护。
- 设置两条不同排期，在前台等待排期切换并从后台恢复，核对管理预览与公开接口。关闭全局开关时检查公开接口返回 OFF。
- 在隔离应用中切换服务地址，核对会话与商品缓存隔离。重建首页并检查轮播位置，确认下架和售罄商品消失。
