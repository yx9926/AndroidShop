# 网上商城

综合实训二 · 题目七。Web 商品管理端和 Android 商城共用 Spring Boot API 与数据库。管理端静态页面随 JAR 部署，无需单独启动 Node 服务。后端支持商品管理、注册登录、购物车、下单及历史订单。Android 支持注册登录、搜索与分类、商品详情、快捷加购、购物车编辑、收货地址、两种下单方式与订单查询，见[开发计划](docs/开发计划.md)。

## 本机联调快捷启动

本机开发用 MySQL 3306 的 root 连接 mall 库，仅在本机测试时使用。启动脚本优先使用本机 JDK 17，在 127.0.0.1:8080 监听。首次运行前先在 mall-server 执行 `mvn package`，之后在仓库根目录执行以下命令。

```powershell
.\mall-server\start-local.ps1 -WithOss
```

按顺序输入 MySQL 密码、独立的 Web 管理密钥、RAM AccessKey ID、AccessKey Secret。凭证仅供本次运行使用。Bucket 和地域优先使用 `-Bucket`、`-Region` 参数，其次读取环境变量 `OSS_BUCKET`、`OSS_REGION` 和本机 `mall-server/oss.local.json` 的同名参数字段。缺少时交互输入。请勿提交真实配置或在本机 JSON 中保存密钥。换 Bucket 时同步修改[RAM 策略](docs/oss-ram-policy.json)中的资源路径。省略 `-WithOss` 可跳过 OSS 输入。

启动时运行 sql/init.sql 补齐缺失的表，Hibernate 校验现有结构。日志在 mall-server/target/local-server.log。请保留窗口，按 Ctrl+C 停止服务。使用 [本机管理页](http://127.0.0.1:8080/admin.html) 和 Android 模拟器的 10.0.2.2:8080 联调。当前回环地址不接受局域网真机直连。

## 启动后端

在仓库根目录使用 JDK 17 和 Maven 3.9 执行以下命令。

```powershell
Set-Location mall-server
mvn clean package
$env:MALL_ADMIN_KEY = [guid]::NewGuid().ToString('N')
$env:MALL_ADMIN_KEY
java -jar target/mall-server-0.1.0-SNAPSHOT.jar
```

## 配置阿里云 OSS 商品封面

新图通过服务端上传到私有 Bucket。原有数据库图片继续读取，不需要改表或手动迁移。未配置 OSS 也能启动服务和保存不带新图的商品。

1. 在阿里云 OSS 控制台创建或选用私有 Bucket，记录名称和地域 ID。服务端按地域拼接公网 HTTPS Endpoint。
2. 使用专用 RAM 身份，授权 `oss:PutObject`、`oss:GetObject` 和 `oss:DeleteObject`，资源限定为 `acs:oss:*:*:你的Bucket名称/androidshop/covers/*`。请勿给该前缀设置自动过期规则，历史订单可能仍在使用旧图。
3. 在启动后端的同一个 PowerShell 窗口中，于上文 `java -jar` 之前执行以下命令。仅在本机填写，勿将密钥写进源码、Android、网页或 Git。

```powershell
$env:OSS_REGION = Read-Host '地域 ID'
$env:OSS_BUCKET = Read-Host 'Bucket 名称，不含域名或路径'
$env:OSS_ACCESS_KEY_ID = Read-Host 'RAM AccessKey ID'
$env:OSS_ACCESS_KEY_SECRET = [System.Net.NetworkCredential]::new('', (Read-Host 'RAM AccessKey Secret' -AsSecureString)).Password
```

如果使用 STS 临时凭证，还需设置 `OSS_SESSION_TOKEN`。更换凭证后重启后端。通过 IDE 启动时，在后端运行配置的环境变量中设置同名字段。参考[阿里云 OSS Java SDK](https://help.aliyun.com/en/oss/developer-reference/oss-java-sdk/)。

4. 打开管理台，上传 PNG 或 JPEG，检查 Bucket 的 `androidshop/covers/` 目录出现新对象。在浏览器打开商品返回的 `/api/covers/oss-<UUID>` 相对路径，再在 Android 刷新商品页。两端均通过后端公开读取封面，无需开放 Bucket 的公共读权限。
5. 返回 503 时查看提示，检查后端进程是否收到变量。502 时检查地域、权限、凭证、网络和后端日志中的 OSS 错误码。404 表示封面不存在或 ID 不合法。替换图片后如出现清理失败日志，需核对 products 和 order_items 的 cover 引用再处理残留对象。

## 管理商品

1. 打开 [Web 商品管理](http://localhost:8080/admin.html)，输入上面打印的管理密钥。密钥仅保存在页面内存，刷新后重新输入。每次重新执行生成命令会更换密钥。未设置 MALL_ADMIN_KEY 时管理接口关闭。仅在可信开发网络使用 HTTP，公网部署前须启用 HTTPS。
2. 点击「新增商品」，输入名称、自定义分类、售价和库存，可选填原价、简介和封面（JPEG/PNG，最大 3 MB，宽高各不超过 4096 像素）。选择立即上架或暂不上架后保存。
3. [商城商品接口](http://localhost:8080/api/products) 只显示上架商品。管理台可按名称、分类和状态筛选，编辑时不传新图会保留原图。下架保留数据库记录，支持重新上架。封面为公开资源，勿上传私密文件。
4. 新库没有固定商品。旧库升级前先备份，新增 published 字段默认为 false，旧商品需在管理台确认后上架。商品存于 products，旧图保留在 product_images，新图写入 OSS。编辑时管理台提交打开表单时的 expectedStock，库存冲突返回 409，请刷新列表再编辑。详见 [接口示例](docs/API_TEST.http)。

默认 H2 文件库放在启动目录的 data 下，重启保留数据。空表自动写入演示账号 admin / 123456。该账号不能登录管理台。账号密码以 BCrypt 哈希保存，可通过消费者登录接口获取令牌。仅限本地调试。需要临时库时参考 application.properties 的注释。

切换 MySQL 时，在新环境执行 [init.sql](mall-server/sql/init.sql) 创建 mall 库及六张表。设置 DB_USER、DB_PASSWORD，可选 DB_URL。执行 `java -jar target/mall-server-0.1.0-SNAPSHOT.jar --spring.profiles.active=mysql --spring.jpa.hibernate.ddl-auto=validate`。默认不写入测试数据。已在 MySQL 9.4.0 验证，旧库升级请先备份并单独检查表结构。

## 消费者接口与验证

- 在 mall-server 运行 `mvn test`，CatalogTest 和 ShoppingTest 使用独立 H2 内存库，不写入日常演示数据。可在测试库上按顺序运行 [API_TEST.http](docs/API_TEST.http) 中的请求，脚本通过命名响应传递令牌与 ID。VS Code REST Client 需要从带有相同 MALL_ADMIN_KEY 的环境启动。
- 注册后调用登录接口。登录返回 token、userId 和 username。购物车和订单接口使用 `Authorization: Bearer <token>`。令牌摘要保存在数据库中，默认有效 24 小时，可用 mall.token-seconds 调整。退出登录会撤销当前令牌，服务重启后连接同一持久库可继续使用未过期令牌。
- 购物车项 id 与 productId 不同。结算时传已勾选的 cartItemIds，立即购买时传 productId 和 quantity。两种方式都要提供 receiver、phone、address 和 requestId。每次新提交生成独立 UUID，网络重试保留原请求号与完整内容。同用户同号同内容返回已有订单，换内容则返回 409。
- 商品价格、库存、销量及总额由服务端维护。历史订单详情包含 items 快照。购物车列表保留下架标记，用户可移除失效项。下单成功会扣库存。Android 买家可模拟付款、申请退款、确认收货、完成订单和评价。发货与退款审核仅在 Web 订单管理中操作，详见[模拟订单流程与角色权限](docs/模拟订单流程.md)。

## 运行 Android

1. Android Studio 打开 mall-android，安装 SDK 36，使用 JDK 17 或 21 同步 Gradle。命令行构建需要配置 ANDROID_HOME 或 local.properties 中的 sdk.dir。
2. 在 mall-android 下执行 `.\gradlew.bat :app:assembleDebug`，或直接 Run 到 API 26 以上模拟器。APK 位于 app/build/outputs/apk/debug/app-debug.apk。
3. 默认模拟器通过 10.0.2.2:8080 访问宿主机。真机与电脑连接同一局域网，在 network/ApiConfig.java 换成电脑局域网 IP 后重新构建。明文 HTTP 仅供本地联调。
4. 首次进入点击「立即注册」，用新账号登录。默认 H2 也可以使用 admin / 123456。登录后关闭重开 App，应直接回到首页。令牌按完整服务地址分区保存在本机 SharedPreferences，升级后首次需要重新登录，卸载应用会清除它。
5. 在管理台发布不同分类的商品，切回 App 检查首页价格与销量，在「分类」选择分类筛选。「购物车」读取登录用户的购物车，空车点击「去逛逛」返回首页。「我的」显示用户名与 ID，退出后按返回键不能回到账号页面。
6. 用同一数据库重启后端验证登录保持，再通过退出接口撤销该令牌，切到「购物车」触发 401，应清除会话并返回登录页。仅断网时保留会话，列表提供重试。
7. 运行自动化用例时请用独立测试库，测试会注册临时用户。按[验收清单](docs/前后端全链路验收Checklist.md)在专用端口 18081 启动独立 H2 内存测试服务，确认进程归属，禁止复用日常 8080 服务，只连接一台全新测试模拟器，然后在 mall-android 执行 `.\\gradlew.bat -PisolatedTests=true :app:connectedDebugAndroidTest`。

## 验收商品浏览和立即购买

1. 在测试库的 Web 后台发布至少两件不同分类的有库存商品。首页点击推荐位或商品卡片打开详情，原价高于售价时显示划线价。推荐位选择有货且销量最高的商品。
2. 在搜索栏输入部分名称，点击搜索或键盘搜索键，再用上方分类筛选。清空搜索后恢复目录。分类页左侧选择分类，右侧展示匹配商品。后台调整商品后在列表下拉刷新。
3. 点击商品卡片的购物车图标或详情页「加入购物车」，检查购物车数量。点「立即购买」进入确认页，输入数量、收货人、电话和地址，点击「提交订单」会真实写入订单并扣减库存。测试请使用独立测试库。提交后进入历史订单，直接购买不会清空购物车。暂未接入支付。
4. 成功加载完整目录后停止后端，刷新列表并打开商品详情。检查离线标识、购买与加购禁用。缓存仅含商品信息，图片由 Glide 缓存。恢复后端后按「重新加载」，原登录令牌可能需要重新登录。
5. 自动化测试的三条商品与交易用例仅在显式传入 `-Pandroid.testInstrumentationRunnerArguments.testCatalog=true` 时启用。请单独启动空白临时库，按顺序发布 Memo Pad（Stationery）、Atlas（Books）和 Pencil（Stationery），均填写简介 Notebook、库存 10、价格 10.50。测试会实际创建临时用户、购物车和订单，每次运行应重建测试库。

## 验收购物车、地址与历史订单

1. 在「我的 → 收货地址」保存本机默认地址。每个账号独立保存一份。未设置时，结算页预填演示地址，请在下单前核对。结算页临时修改不会覆盖默认地址。
2. 加购三件不同商品，检查购物车数量加减、取消全选和恢复全选。下架及库存不足的条目不可结算。勾选其中两种，确认仅选中商品参与合计。
3. 点「去结算」，核对商品清单、金额及地址。确认后在后台改价再提交，应提示金额变化，刷新后需再次确认。所有结算请求必传 expectedTotal，购物车还需传 expectedPrices（购物车项 ID 到单价的映射）。后端逐项核价并复算总额，金额不一致时返回 409 并回滚。请同步更新 Android 客户端和后端。
4. 成功后自动进入历史订单，选择订单核对下单时的商品、价格、数量和收货信息。返回购物车，未选商品应保留。点击删除并确认，空车可返回首页。
5. 在「我的 → 历史订单」再次查看。退出登录并换账号，检查购物车、地址与历史订单互不显示。订单仅记录下单，不代表已付款。

## 验收与预览

[前后端全链路验收清单](docs/前后端全链路验收Checklist.md) 记录十项核心场景与复测步骤。查看 [Android 首页](docs/preview/home.png)、[深色结算](docs/preview/dark-checkout.png) 和 [Web 管理台](docs/preview/web.png)。管理端可以按上架状态、库存为零和分类筛选，点击「刷新数据」同步库存与销量。

## 工程入口

[架构与部署](docs/架构与部署.md) 列出了各包职责、下单调用链和两种数据库启动方式。课堂演示可参考[答辩演示提纲](docs/答辩演示提纲.md)。

- mall-server/src/main 下包含应用入口、六组实体和仓库、初始化器、统一响应及异常处理、跨域配置、商品管理、封面与查询控制器、static/admin.html 等 Web 资源与两套数据库配置。消费者接口由 AuthController、CartController、OrderController 提供，CheckoutService 负责结算事务。
- mall-android 下包含 Gradle Wrapper、app 模块、清单、按业务分包的 ui、adapter、model、network 和 res 资源。Glide 加载上传的封面，未上传时显示通用包裹图标。
- docs 下保留原始需求、分日任务和验收计划。课程指导书原件仅保留在本地。
