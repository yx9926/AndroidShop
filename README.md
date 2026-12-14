# 网上商城

综合实训二 · 题目七。Web 商品管理端和 Android 商城共用 Spring Boot API 与数据库。管理端静态页面随 JAR 部署，无需单独启动 Node 服务。后端支持商品管理、注册登录、购物车、下单及历史订单。Android 当前支持商品浏览，登录和交易页面待接入，见[开发计划](docs/开发计划.md)。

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

切换 MySQL 8 时先建 UTF-8 数据库 mall，设置环境变量 DB_USER、DB_PASSWORD，可选 DB_URL。执行 `java -jar target/mall-server-0.1.0-SNAPSHOT.jar --spring.profiles.active=mysql`。默认不写入测试数据，需要时设置 MALL_SEED=true。当前使用 Hibernate update 建表，仅用于开发。

## 消费者接口与验证

- 在 mall-server 运行 `mvn test`，CatalogTest 和 ShoppingTest 使用独立 H2 内存库，不写入日常演示数据。可在测试库上按顺序运行 [API_TEST.http](docs/API_TEST.http) 中的请求，脚本通过命名响应传递令牌与 ID。VS Code REST Client 需要从带有相同 MALL_ADMIN_KEY 的环境启动。
- 注册后调用登录接口。登录返回 token、userId 和 username。购物车和订单接口使用 `Authorization: Bearer <token>`。令牌在服务端内存中有效 24 小时，可用 mall.token-seconds 调整。退出登录会撤销当前令牌，服务重启后所有用户需要重新登录。
- 购物车项 id 与 productId 不同。结算时传已勾选的 cartItemIds，立即购买时传 productId 和 quantity。两种方式都要提供 receiver、phone、address 和 requestId。每次新提交生成独立 UUID，网络重试保留原请求号与完整内容。同用户同号同内容返回已有订单，换内容则返回 409。
- 商品价格、库存、销量及总额由服务端维护。历史订单详情包含 items 快照。购物车列表保留下架标记，用户可移除失效项。下单成功会扣库存，不包含支付或物流。

## 运行 Android

1. Android Studio 打开 mall-android，安装 SDK 36，使用 JDK 17 或 21 同步 Gradle。命令行构建需要配置 ANDROID_HOME 或 local.properties 中的 sdk.dir。
2. 在 mall-android 下执行 `.\gradlew.bat :app:assembleDebug`，或直接 Run 到 API 26 以上模拟器。APK 位于 app/build/outputs/apk/debug/app-debug.apk。
3. 默认模拟器通过 10.0.2.2:8080 访问宿主机。真机与电脑连接同一局域网，在 network/ApiConfig.java 换成电脑局域网 IP 后重新构建。明文 HTTP 仅供本地联调。
4. 在管理台发布商品，将 App 切回前台，检查双列商品、价格与销量。停掉服务再重开应用，应显示重试按钮。恢复服务点击重新加载，再切换深色模式检查文字可读性。

## 工程入口

- mall-server/src/main 下包含应用入口、六组实体和仓库、初始化器、统一响应及异常处理、跨域配置、商品管理、封面与查询控制器、static/admin.html 等 Web 资源与两套数据库配置。消费者接口由 AuthController、CartController、OrderController 提供，CheckoutService 负责结算事务。
- mall-android 下包含 Gradle Wrapper、app 模块、清单、ui、adapter、model、network 和 res 资源。Glide 加载上传的封面，未上传时显示通用包裹图标。
- docs 下保留原始需求、分日任务和验收计划。课程指导书原件仅保留在本地。
