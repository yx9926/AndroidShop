# 网上商城

综合实训二 · 题目七。Android 原生 Java 客户端通过 HTTP/JSON 访问 Spring Boot 服务。当前可以浏览商品，注册、登录和交易流程见[开发计划](docs/开发计划.md)。

## 启动后端

在仓库根目录使用 JDK 17 和 Maven 3.9 执行以下命令。

```powershell
Set-Location mall-server
mvn clean package
java -jar target/mall-server-0.1.0-SNAPSHOT.jar
```

浏览器打开 [商品列表](http://localhost:8080/api/products)，首次应返回 code 200 和 16 件商品。也可在新终端执行以下命令。

```powershell
curl.exe -G http://localhost:8080/api/products --data-urlencode "category=数码" --data-urlencode "keyword=耳机"
```

预期只返回无线蓝牙耳机。更多请求见 [API_TEST.http](docs/API_TEST.http)。

默认 H2 文件库放在启动目录的 data 下，重启保留数据。空表自动写入演示账号 admin / 123456 和商品。账号密码以 BCrypt 哈希保存，登录接口待开发。仅限本地调试。需要临时库时参考 application.properties 的注释。

切换 MySQL 8 时先建 UTF-8 数据库 mall，设置环境变量 DB_USER、DB_PASSWORD，可选 DB_URL。执行 `java -jar target/mall-server-0.1.0-SNAPSHOT.jar --spring.profiles.active=mysql`。默认不写入测试数据，需要时设置 MALL_SEED=true。当前使用 Hibernate update 建表，仅用于开发。

## 运行 Android

1. Android Studio 打开 mall-android，安装 SDK 36，使用 JDK 17 或 21 同步 Gradle。命令行构建需要配置 ANDROID_HOME 或 local.properties 中的 sdk.dir。
2. 在 mall-android 下执行 `.\gradlew.bat :app:assembleDebug`，或直接 Run 到 API 26 以上模拟器。APK 位于 app/build/outputs/apk/debug/app-debug.apk。
3. 默认模拟器通过 10.0.2.2:8080 访问宿主机。真机与电脑连接同一局域网，在 network/ApiConfig.java 换成电脑局域网 IP 后重新构建。明文 HTTP 仅供本地联调。
4. 首屏检查双列商品、价格与销量。停掉服务再重开应用，应显示重试按钮。恢复服务点击重新加载，再切换深色模式检查文字可读性。

## 工程入口

- mall-server/src/main 下包含应用入口、五组实体和仓库、初始化器、统一响应及异常处理、跨域配置、商品控制器与两套数据库配置。src/test 下的 CatalogTest 使用内存库。
- mall-android 下包含 Gradle Wrapper、app 模块、清单、ui、adapter、model、network 和 res 资源。封面暂用系统表情，不同设备显示可能不同。
- docs 下保留原始需求、分日任务和验收计划。课程指导书原件仅保留在本地。
