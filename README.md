# 网上商城

综合实训二 · 题目七。Web 商品管理端和 Android 商城共用 Spring Boot API 与数据库。管理端静态页面随 JAR 部署，无需单独启动 Node 服务。后端支持商品管理、注册登录、购物车、下单及历史订单。Android 支持注册登录、搜索与分类、商品详情、快捷加购、购物车编辑、收货地址、两种下单方式与订单查询，见[开发计划](docs/开发计划.md)。

## 启动后端

在仓库根目录使用 JDK 17 和 Maven 3.9 执行以下命令。

```powershell
Set-Location mall-server
mvn clean package
$env:MALL_ADMIN_KEY = [guid]::NewGuid().ToString('N')
$env:MALL_ADMIN_KEY
java -jar target/mall-server-0.1.0-SNAPSHOT.jar
```

## 管理商品

1. 打开 [Web 商品管理](http://localhost:8080/admin.html)，输入上面打印的管理密钥。密钥仅保存在页面内存，刷新后重新输入。每次重新执行生成命令会更换密钥。未设置 MALL_ADMIN_KEY 时管理接口关闭。仅在可信开发网络使用 HTTP，公网部署前须启用 HTTPS。
2. 点击「新增商品」，输入名称、自定义分类、售价和库存，可选填原价、简介和封面（JPEG/PNG，最大 3 MB，宽高各不超过 4096 像素）。选择立即上架或暂不上架后保存。
3. [商城商品接口](http://localhost:8080/api/products) 只显示上架商品。管理台可按名称、分类和状态筛选，编辑时不传新图会保留原图。下架保留数据库记录，支持重新上架。封面为公开资源，勿上传私密文件。
4. 新库没有固定商品。旧库升级前先备份，新增 published 字段默认为 false，旧商品需在管理台确认后上架。商品和封面分别存于 products 和 product_images。详见 [接口示例](docs/API_TEST.http)。

默认 H2 文件库放在启动目录的 data 下，重启保留数据。空表自动写入演示账号 admin / 123456。该账号不能登录管理台。账号密码以 BCrypt 哈希保存，可通过消费者登录接口获取令牌。仅限本地调试。需要临时库时参考 application.properties 的注释。

切换 MySQL 时，在新环境执行 [init.sql](mall-server/sql/init.sql) 创建 mall 库及六张表。设置 DB_USER、DB_PASSWORD，可选 DB_URL。执行 `java -jar target/mall-server-0.1.0-SNAPSHOT.jar --spring.profiles.active=mysql --spring.jpa.hibernate.ddl-auto=validate`。默认不写入测试数据。已在 MySQL 9.4.0 验证，旧库升级请先备份并单独检查表结构。

## 消费者接口与验证

- 在 mall-server 运行 `mvn test`，CatalogTest 和 ShoppingTest 使用独立 H2 内存库，不写入日常演示数据。可在测试库上按顺序运行 [API_TEST.http](docs/API_TEST.http) 中的请求，脚本通过命名响应传递令牌与 ID。VS Code REST Client 需要从带有相同 MALL_ADMIN_KEY 的环境启动。
- 注册后调用登录接口。登录返回 token、userId 和 username。购物车和订单接口使用 `Authorization: Bearer <token>`。令牌在服务端内存中有效 24 小时，可用 mall.token-seconds 调整。退出登录会撤销当前令牌，服务重启后所有用户需要重新登录。
- 购物车项 id 与 productId 不同。结算时传已勾选的 cartItemIds，立即购买时传 productId 和 quantity。两种方式都要提供 receiver、phone、address 和 requestId。每次新提交生成独立 UUID，网络重试保留原请求号与完整内容。同用户同号同内容返回已有订单，换内容则返回 409。
- 商品价格、库存、销量及总额由服务端维护。历史订单详情包含 items 快照。购物车列表保留下架标记，用户可移除失效项。下单成功会扣库存，不包含支付或物流。

## 运行 Android

1. Android Studio 打开 mall-android，安装 SDK 36，使用 JDK 17 或 21 同步 Gradle。命令行构建需要配置 ANDROID_HOME 或 local.properties 中的 sdk.dir。
2. 在 mall-android 下执行 `.\gradlew.bat :app:assembleDebug`，或直接 Run 到 API 26 以上模拟器。APK 位于 app/build/outputs/apk/debug/app-debug.apk。
3. 默认模拟器通过 10.0.2.2:8080 访问宿主机。真机与电脑连接同一局域网，在 network/ApiConfig.java 换成电脑局域网 IP 后重新构建。明文 HTTP 仅供本地联调。
4. 首次进入点击「立即注册」，用新账号登录。默认 H2 也可以使用 admin / 123456。登录后关闭重开 App，应直接回到首页。令牌保存在本机 SharedPreferences，卸载应用会清除它。
5. 在管理台发布不同分类的商品，切回 App 检查首页价格与销量，在「分类」选择分类筛选。「购物车」读取登录用户的购物车，空车点击「去逛逛」返回首页。「我的」显示用户名与 ID，退出后按返回键不能回到账号页面。
6. 重启后端使内存令牌失效，切到「购物车」触发 401，应清除会话并返回登录页。仅断网时保留会话，列表提供重试。
7. 运行自动化用例时请用独立测试库，测试会注册临时用户。在电脑 8080 端口启动后端，只连接一台全新测试模拟器，然后在 mall-android 执行 `.\\gradlew.bat :app:connectedDebugAndroidTest`。

## 验收商品浏览和立即购买

1. 在测试库的 Web 后台发布至少两件不同分类的有库存商品。首页点击推荐位或商品卡片打开详情，原价高于售价时显示划线价。推荐位选择有货且销量最高的商品。
2. 在搜索栏输入部分名称，点击搜索或键盘搜索键，再用上方分类筛选。清空搜索后恢复目录。分类页左侧选择分类，右侧展示匹配商品。后台调整商品后在列表下拉刷新。
3. 点击商品卡片的购物车图标或详情页「加入购物车」，检查购物车数量。点「立即购买」进入确认页，输入数量、收货人、电话和地址，点击「提交订单」会真实写入订单并扣减库存。测试请使用独立测试库。提交后进入历史订单，直接购买不会清空购物车。暂未接入支付。
4. 成功加载完整目录后停止后端，刷新列表并打开商品详情。检查离线标识、购买与加购禁用。缓存仅含商品信息，图片由 Glide 缓存。恢复后端后按「重新加载」，原登录令牌可能需要重新登录。
5. 自动化测试的三条商品与交易用例仅在显式传入 `-Pandroid.testInstrumentationRunnerArguments.testCatalog=true` 时启用。请单独启动空白临时库，按顺序发布 Memo Pad（Stationery）、Atlas（Books）和 Pencil（Stationery），均填写简介 Notebook、库存 10、价格 10.50。测试会实际创建临时用户、购物车和订单，每次运行应重建测试库。

## 验收购物车、地址与历史订单

1. 在「我的 → 收货地址」保存本机默认地址。每个账号独立保存一份。未设置时，结算页预填演示地址，请在下单前核对。结算页临时修改不会覆盖默认地址。
2. 加购三件不同商品，检查购物车数量加减、取消全选和恢复全选。下架及库存不足的条目不可结算。勾选其中两种，确认仅选中商品参与合计。
3. 点「去结算」，核对商品清单、金额及地址。确认后在后台改价再提交，应提示金额变化，刷新后需再次确认。客户端传 expectedTotal，后端按实际价格重新计算并比对，金额不一致时返回 409 并回滚。
4. 成功后自动进入历史订单，选择订单核对下单时的商品、价格、数量和收货信息。返回购物车，未选商品应保留。点击删除并确认，空车可返回首页。
5. 在「我的 → 历史订单」再次查看。退出登录并换账号，检查购物车、地址与历史订单互不显示。订单仅记录下单，不代表已付款。

## 验收与预览

[前后端全链路验收清单](docs/前后端全链路验收Checklist.md) 记录十项核心场景与复测步骤。查看 [Android 首页](docs/preview/home.png)、[深色结算](docs/preview/dark-checkout.png) 和 [Web 管理台](docs/preview/web.png)。管理端可以按上架状态、库存为零和分类筛选，点击「刷新数据」同步库存与销量。

## 工程入口

[架构与部署](docs/架构与部署.md) 列出了各包职责、下单调用链和两种数据库启动方式。课堂演示可参考[答辩演示提纲](docs/答辩演示提纲.md)。

- mall-server/src/main 下包含应用入口、六组实体和仓库、初始化器、统一响应及异常处理、跨域配置、商品管理、封面与查询控制器、static/admin.html 等 Web 资源与两套数据库配置。消费者接口由 AuthController、CartController、OrderController 提供，CheckoutService 负责结算事务。
- mall-android 下包含 Gradle Wrapper、app 模块、清单、按业务分包的 ui、adapter、model、network 和 res 资源。Glide 加载上传的封面，未上传时显示通用包裹图标。
- docs 下保留原始需求、分日任务和验收计划。课程指导书原件仅保留在本地。
