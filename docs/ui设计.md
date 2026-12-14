你是一名资深移动端 UI/UX 设计师和原生 Android 开发工程师。

请扫描当前 Android 项目的 Activity / Fragment 页面结构、业务流程、XML 布局、资源主题系统（`res/values`、`res/drawable`）及公共自定义组件，对应用进行统一的 UI 设计和视觉优化。

采用现代化、轻量化、专业且具有商业产品质感的设计风格，强调信息层级、操作效率、视觉一致性和自然的交互体验。

一、整体设计风格

使用 Android Material Design 3（Material Components for Android）设计体系。
采用浅灰色页面背景、纯白色卡片、蓝色主操作、橙色重点强调、深色文字的视觉组合。

界面简洁、干净、紧凑，具有适度的呼吸感。
通过背景色差、间距和排版建立视觉层次。
减少装饰性元素，突出真实业务内容。
每个页面拥有明确的视觉中心和主要操作。

二、颜色规范

在 `res/values/colors.xml`（及深色模式 `res/values-night/colors.xml`）中统一定义语义色值，禁止在 XML 或代码中硬编码色值：

品牌主色 #1D6FE9
浅蓝背景 #E8F3FF
强调橙色 #FF6B00
浅橙背景 #FFF0E6
成功绿色 #00B578
错误红色 #EF4444

页面背景 #F3F4F6
卡片背景 #FFFFFF
输入背景 #F7F8FA
分隔线色 #F0F2F5

主要文字 #111111
次要文字 #666666
提示文字 #999999

统一使用语义颜色和主题属性管理不同业务状态。
状态标签采用低饱和度浅色背景搭配同色系文字。

三、排版规范

使用 Android 系统默认中文无衬线字体（`sans-serif` / `sans-serif-medium`），在 `styles.xml` 中通过 `TextAppearance` 统一封装字号、字重与行高：

页面标题 18sp，字重 600
模块标题 16sp，字重 600
卡片标题 15sp，字重 600
正文内容 14 至 15sp，字重 400
辅助说明 12 至 13sp
状态标签 12sp

重要数据（如价格、金额、核心计数）适当放大并加粗，单位与符号弱化。
保持文字左对齐，数值和字段内容合理右对齐。
通过字号、字重、颜色区分信息优先级。

四、布局与卡片

在 `res/values/dimens.xml` 中统一管理间距与圆角变量：

页面左右边距 12 至 16dp。
卡片之间间距 10 至 16dp。
卡片内部边距 16dp。
普通卡片圆角 12 至 14dp。
输入框圆角 8dp。
底部弹窗（`BottomSheetDialog` / `BottomSheetDialogFragment`）顶部圆角 20dp。

普通卡片优先使用 `MaterialCardView`，采用纯色背景，零阴影或极轻阴影（`cardElevation` 为 `0dp` 至 `1dp`、`strokeWidth="0dp"`）。
使用 `0.5dp`（或 `1px`）浅色分隔线区分同组内容。
同类信息集中在一个容器（`ConstraintLayout` / `LinearLayout`）中，减少布局嵌套层级。
避免过度嵌套卡片、厚重边框和大面积渐变。

五、组件设计

采用统一的 Material 线性和圆角矢量图标（`VectorDrawable` XML），统一通过 `tint` 控制着色。
图标与文字间距 8dp。
功能入口使用浅色圆角图标背景搭配彩色图标。

主要按钮使用 `MaterialButton`（蓝色填充、白色文字），高度 46 至 48dp，圆角 8 至 12dp，并清除默认上下额外间距（`insetTop="0dp"`、`insetBottom="0dp"`）。
次要按钮使用浅蓝背景和蓝色文字。
重要创建或核心转化操作（如提交订单、立即购买）可使用橙色强调。

表单采用分组式卡片布局。
左侧展示字段名称，右侧展示填写内容。
可编辑字段带右侧箭头，支持整行点击并配置 `?attr/selectableItemBackground` 水波纹反馈。
复杂选择或填写操作通过 `BottomSheetDialogFragment` 底部弹窗完成。
页面主体展示填写结果和关键信息摘要。

六、导航与交互

顶部导航栏使用 `MaterialToolbar`，采用简洁的左对齐标题，取消厚重阴影（`AppBarLayout` 设置 `elevation="0dp"`）。
底部导航使用 `BottomNavigationView`，采用 24dp 图标和 12sp 文字；通过 `selector` 资源实现选中态蓝色实心图标、未选中态灰色线框图标，弱化或关闭突兀的默认指示器样式。

核心操作栏固定在页面底部，正确适配系统状态栏/导航栏安全区（Edge-to-Edge + `WindowInsetsCompat`）与软键盘弹出区域（`adjustResize` / IME Insets）。

使用自然、克制的 240 至 280ms 过渡动画（页面切换与组件显隐采用轻量淡入与微位移，避免生硬跳变）。
提供明确的点击水波纹反馈（`RippleDrawable`）、加载状态、空状态、失败重试、禁用状态和 Toast / Snackbar 操作成功反馈。

七、设计约束

避免大面积紫蓝渐变。
避免滥用毛玻璃和悬浮卡片。
避免所有组件都使用超大圆角。
避免过多胶囊标签和装饰性图标。
避免无意义的大标题和说明文字。
避免页面存在过多空白。
避免重复展示相同的信息。
避免将移动应用设计成网页式后台管理系统。

八、工程实现

统一基于 `Theme.Material3.DayNight.NoActionBar` 构建应用主题，在 `themes.xml`、`colors.xml`、`dimens.xml`、`styles.xml` 中集中管理设计变量。
抽取可复用的公共组件（自定义 View、`<include>` 公共布局、通用状态视图及 `drawable` 背景选择器）。
支持浅色与深色模式切换（通过 `values` 与 `values-night` 资源目录分离）。
使用 `dp` / `sp` 与 `ConstraintLayout` 适配不同屏幕尺寸及系统字体缩放，避免固定宽高导致文字截断或重叠。
严格保留现有业务逻辑、本地数据库（SQLite / Room）、网络接口、页面跳转及状态管理架构，不破坏原有功能。

根据当前项目实际业务完成页面重构与视觉升级，沿用项目现有的开发语言（Java 或 Kotlin）直接输出可编译运行的原生 Android 代码与资源文件，保证整个应用具有一致的视觉语言和交互体验。