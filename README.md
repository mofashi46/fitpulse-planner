# FitPulse Planner（Android 版）

FitPulse Planner 是一个本地优先、无需账号、离线可用的健身与身材管理 Android 应用。它以原 React + TypeScript 网页版 FitPulse Planner 为核心，用原生 Kotlin + Jetpack Compose 重写，并补齐了首次引导、饮食、训练、周报、身体数据、资料目标与备份迁移等完整闭环。云端多模态食物识别为可选增强功能：未配置或关闭时，应用仍可完全离线使用。

- 应用包名：`com.fitpulse.planner`
- 版本：`1.4.1`（versionCode `6`）
- 最低系统：Android 8.0（API 26）
- 目标系统：Android 15（API 35）
- 当前版本：v1.4.1 正式版（Release 签名，可直接侧载安装）
- 项目仓库：https://github.com/mofashi46/fitpulse-planner
- 作者邮箱：szykwok@foxmail.com

> **v1.4.1（正式版）**：修复 DeepSeek 云端识别接口配置，旧版误填的 `platform.deepseek.com` 会自动迁移为 `api.deepseek.com` 并保留 API Key；完善云端错误解析，区分余额不足、限流、鉴权失败、接口地址错误与服务商网页拦截页，并对错误信息中的敏感内容脱敏；修复小屏手机上训练页「添加动作」「分化模板」「复制昨日训练」等按钮文字被截断，同时优化饮食页与今日页快捷按钮的换行布局。
>
> **v1.4.0（正式版）**：今日页精简为固定占满屏幕、不需要下滑的布局（删除饮水、体重、今日完成与三大营养素区块），日期条用 `√` 标记当天完成训练；顶栏品牌图标换成角色应用图标并移除「离线版」标记；应用图标改为纯白底色并让面部整体落入安全区；训练动作库扩充到 96 个，删除「训练备忘」；周报删除「最新身体围度」；首次打开显示《使用必读》；「我的 → 关于」新增检查更新（GitHub Release + 系统安装器确认）；新增九套颜色主题与本地图片背景；Release 构建使用正式签名证书。
>
> **v1.3.0**：新增可选云端多模态食物识别（OpenAI 兼容 HTTPS Chat Completions 接口），拍照或相册选图后可自动识别食物并估算份量、热量、蛋白质、碳水与脂肪，保留手动改份量、删除误识别项和补充食物的入口。API Key 由 Android Keystore 加密保存在本机，不写入备份。
>
> **v1.2.0**：动作级组间休息开关、可保存与应用的自定义训练模板、餐食拍照 / 相册记录与本地营养估算、全新应用图标（已裁掉原图左侧签名区域）。
>
> **v1.1.0**：首次引导与空白开始、删除撤销、组间休息后台提醒与系统通知、资料页重构、自动备份与导入预览 / 合并导入、周报目标达成率与体重趋势、食物收藏 / 最近 / 推荐、公斤与斤切换、训练 PR 与上次记录对照等。

## 一、功能清单

### 1. 首次引导
- 3 步引导：基础资料（昵称、性别、年龄、身高、体重与单位、目标体重）→ 日常活动量、阶段目标、饮水目标 → 根据 Mifflin–St Jeor 公式生成每日热量与三大营养素目标预览
- 引导最后可选「从空白开始」或「先看演示数据」，加载演示数据后顶栏会显示「演示」标记
- 旧版本已存在的本机数据会继续被识别为已完成引导，不会被覆盖
- 第一次打开应用（或清空全部数据后）会自动弹出《使用必读》底部面板，点击底部按钮关闭后不再自动弹出，可随时在「我的 → 关于 → 使用必读」再次查看

### 2. 今日
- 顶部日期切换（前一天 / 后一天 / 日历选择 / 回到今天），跨午夜自动刷新
- 日期条展示所选日期前后 3 天，某天只要勾选完成过任意一组训练就显示 `√` 标记；可左右滑动并点选切换
- 「今天也稳稳推进」卡片：昵称问候、阶段目标标签与连续打卡天数
- 当日热量环（每日目标 + 运动消耗口径），右侧为「每日目标 / 已摄入 / 运动消耗 / 今日剩余」四行预算，可一键切换「仅已吃 / 含计划」
- 三个快捷入口：去训练、记饮食、周复盘
- 固定占满屏幕的非滚动布局：按可用高度自适应（紧凑 / 超紧凑两档字号与间距），无需下滑即可看完全部内容；饮水、体重、今日完成、三大营养素区块已按要求移除

### 3. 训练
- 4 套内置训练模板（推日 / 拉日 / 腿日 / 减脂日）
- 96 个内置动作库（胸部 12、背部 13、腿部与臀部 20、肩部 11、手臂 12、核心 13、有氧 15），按肌群筛选、搜索；力量动作按组记录，有氧动作按分钟计时
- 支持自定义动作（名称、肌群、器械、每组消耗）
- 添加 / 删除动作，组数、重量、次数编辑，组完成勾选；删除组或动作后可通过 Snackbar「撤消」
- 每个动作显示「上次记录」（上次训练日期与最高组）与「个人纪录」（估算 1RM、最佳组）；刷新 PR 时给出提示
- 每个动作可单独开启或关闭组间休息，并可调整休息秒数（10–600 秒）；关闭后该动作勾选完成任意一组时不会自动开始休息计时
- 开启休息后，完成该动作的任意一组会自动启动休息计时器；关闭后只记录训练组数，不启动计时。底部计时条支持暂停 / 继续、延长 30 秒、关闭
- 休息计时器持久化：切换页面或重新打开应用后可恢复；到点通过 AlarmManager + 通知 + 震动提醒（锁屏可见）
- 自定义训练模板：先在训练页编辑好本次训练，再选择「保存当前训练为自定义模板」；支持重复应用、删除前确认与管理
- 「完成训练」按钮：记录完成时间，并汇总用时、完成组数、训练容量与估算消耗
- 复制昨日训练（覆盖前二次确认）
- 训练容量与消耗统计，容量按公斤 / 斤显示

### 4. 饮食
- 四餐分区：早餐 / 午餐 / 晚餐 / 加餐，支持整餐勾选已吃
- 56 个内置食物库，按分类筛选、搜索，支持「推荐 / 收藏 / 最近 / 全部」四种视图
- 约 29 种常见食物提供常用份量快捷选项（个、颗、碗、杯、份等），点选自动换算克数
- 支持自定义食物（名称、分类、每 100g 四项宏量）
- 克数输入与实时宏量预览，支持修改份量、删除条目；删除后可通过 Snackbar「撤消」
- 拍照记餐 / 相册选图：通过系统相机或系统照片选择器选择照片，在底部面板预览后填写餐次与「已吃 / 计划」状态
- 云端自动识别（可选）：在「我的 → 云端识别」配置 OpenAI 兼容的多模态接口、模型名、API Key，确认隐私授权并启用后，选图会自动压缩并上传识别；返回食物名称、估算份量、整份热量与蛋白质 / 碳水 / 脂肪，并换算为每 100g 数值
- 识别结果自动加入本餐清单，每项标注「AI 估算」和「识别依据」；可修改克数、删除误识别项，也可继续搜索食物库手动补充，实时估算本餐合计与供能占比
- 识别失败、未配置或关闭云端识别时，退回手动选择食物与份量；拍照记录流程不依赖网络也能完成
- 照片压缩后保存在应用私有目录；餐次条目显示缩略图，点击可查看大图，保存失败或取消时会清理临时缓存
- 云端识别仅估算可见食物；烹调油、酱料、勾芡、汤底与烹饪方式可能造成误差，界面会提示核对份量并按需单独补记油和酱料
- 复制昨日饮食（覆盖前二次确认）
- 每日热量与三大营养素自动汇总

### 5. 周报
- 目标达成率卡片：热量、蛋白、饮水、训练频率四项达标率与文字结论，并展示已记录日均摄入
- 周环比：日均热量、训练天数、体重较上周变化
- 近 7 天：训练天数、总训练量、日均热量、日均蛋白
- 体重与目标进度：7 / 30 / 90 天折线图（实际体重、7 日均线、目标线）、区间变化、每周变化、目标进度与预计到达周数
- 肌群训练分布：按肌群统计已完成组与训练容量（按公斤 / 斤显示）
- 每日摄入热量柱状图（含目标线、超标高亮）与每日训练量柱状图
- 逐日明细与快捷跳转；全部训练容量与体重变化均按用户单位显示

### 6. 我的 / 资料
- 分组展示：个人资料、目标、自定义宏量、云端识别、自动备份与文件迁移、主题、清空与演示、关于
- 昵称、性别、年龄、身高、当前体重、目标体重、体重单位（公斤 / 斤）
- 活动水平（5 档）、阶段目标（减脂 / 维持 / 增肌）、饮水目标
- 自动目标：Mifflin-St Jeor 计算 BMR、TDEE，推荐热量与宏量
- 手动自定义热量 / 蛋白 / 碳水 / 脂肪目标
- 输入合法性校验与实时预览；有未保存修改时显示「未保存」，提供「恢复已保存值」与「保存修改」
- 主题与背景：九套颜色主题（默认青绿 / 薄荷绿 / 晴空蓝 / 靛蓝 / 丁香紫 / 樱花粉 / 经典红 / 暖阳橙 / 酷炫黑）与跟随系统 / 浅色 / 深色三种外观模式；支持从相册选择本地图片作为背景（自动叠加可读性遮罩），可随时更换或移除
- 云端识别配置：填写 HTTPS 接口地址、支持图片输入的模型名与 API Key；API Key 密码隐藏且不回显，保存后只显示“已加密保存”，留空表示保留原 Key
- 隐私授权与启用开关：必须确认照片上传、第三方服务与可能费用提示后才能启用；可随时关闭识别或清除已保存的 API Key
- JSON 备份导出 / 导入：导入前展示摘要（记录天数、日期范围、自定义动作 / 食物数量等），可选择「合并导入」或「覆盖导入」
- 自动备份：每次修改前保留上一状态，可一键「恢复上一次自动备份」
- 「清空全部数据并重新引导」与「加载演示数据」，高风险操作均二次确认
- 关于 FitPulse：版本号、隐私说明、网络与费用、项目地址（GitHub）、作者邮箱、备份提醒、免责声明
- 使用必读：可随时在「我的 → 关于 → 使用必读」重新打开首次打开时的说明
- 检查更新：从 GitHub Release 检查新版本，支持下载安装包并调起系统安装器（详见下文「检查更新」）

### 7. 云端多模态食物识别（v1.3.0，v1.4.1 修复）
- 适配 OpenAI 兼容的 `POST /v1/chat/completions` 多模态接口，请求包含 `model`、`messages`、`image_url` data URL 与低温度参数，不绑定单一服务商
- 「我的 → 云端识别」支持填写根地址、`/v1` 地址或完整 `/chat/completions` 地址，保存时自动补全
- DeepSeek 应填写 `https://api.deepseek.com`；旧版误填的 `platform.deepseek.com` 网页平台地址会在读取配置时自动迁移为 API 地址，并保留已加密的 API Key
- 模型需同时支持图片输入与 JSON 输出；DeepSeek 视觉识别可使用 `deepseek-flash`
- 仅允许 HTTPS；拒绝明文 HTTP、URL 内账号信息、查询参数 / 片段、路径穿越、控制字符与非法主机端口；请求禁止重定向，响应体上限 2 MB
- 选择照片后同一 URI 只自动触发一次识别；可手动点击「识别这张照片」重试，重复选图会取消旧任务，避免结果串到新照片
- 解析模型返回的字符串或分段文本，兼容 Markdown 代码块、前后说明文字与字符串内花括号；最多接收 15 项食物，并对名称、克数、热量与宏量做范围清洗
- 每个 AI 食物显示估算依据与「AI 估算」标签；记录成功后进入自定义食物库供后续复用，按名称去重且不覆盖用户已有自定义食物
- 提供未配置、识别中、成功、失败四类状态；会解析 OpenAI 兼容错误响应并区分余额不足、限流、鉴权失败、接口地址错误、服务商网页拦截页等情况，错误详情中的令牌与密钥会自动脱敏，不记录或展示 API Key

### 8. 主题与背景（v1.4.0）
- 九套颜色主题：默认青绿、薄荷绿、晴空蓝、靛蓝、丁香紫、樱花粉、经典红、暖阳橙、酷炫黑；每套都分别校准了浅色与深色两套色板（主色、容器色、表面色、文字与次级文字色），切换后卡片与文字的对比度保持可读
- 外观模式：跟随系统 / 浅色 / 深色，与颜色主题相互独立，可自由组合
- 入口：顶栏右上角的调色板按钮（任一标签页可用），或「我的 → 主题与背景 → 选择主题与背景」
- 主题与背景面板：顶部选择外观模式；中部以 3 列卡片展示九套调色板（色点 + 名称 + 选中态）；底部为「自定义背景图片」区
- 自定义背景：从系统照片选择器选择图片，压缩到最长边 1600px 后保存到应用私有目录（≤ 5 MB），全屏裁剪铺满，并自动叠加 72% 的白色（浅色模式）或黑色（深色模式）可读性遮罩；启用背景后顶栏、底部导航与卡片自动改用半透明容器
- 支持「更换图片」「移除背景」；背景图片只保存在本机，不写入备份、不上传
- 「清空全部数据」会一并移除背景图片，并把主题恢复为 默认青绿 + 跟随系统

### 9. 首次使用必读（v1.4.0）
- 第一次打开应用（或清空全部数据后）会在根级自动弹出《使用必读》底部面板；点击底部按钮关闭后不再自动弹出（记录在 DataStore 的 `user_guide_seen`）
- 顶部显示应用图标与「FitPulse v1.4.1 · 先了解数据、云端识别与备份」
- 可随时通过「我的 → 关于 → 使用必读」再次打开

### 10. 检查更新（v1.4.0）
- 位置：「我的 → 关于 → 检查更新」，从 `AppInfo.kt` 配置的 GitHub 仓库读取 `releases/latest`
- 仓库信息集中在 `AppInfo.kt`：`GITHUB_OWNER = "mofashi46"`、`GITHUB_REPO = "fitpulse-planner"`、`AUTHOR_EMAIL = "szykwok@foxmail.com"`，对应 https://github.com/mofashi46/fitpulse-planner ；若仓库信息留空或仍是占位值，点击检查更新会提示未配置更新地址
- 版本比较：取最新 Release 的 `tag_name`（去掉 `v` 前缀、忽略 `-` / `+` 后缀）与当前 `VERSION_NAME` 逐段比较
- 有新版本时显示版本号、Release 名称、更新说明（`body`）、安装包大小，以及「下载并安装」「查看 Release 页面」入口
- 下载：只接受 `https://` 的 `.apk` 资产；显示 0–100% 进度；单包上限 150 MB；下载到 `cacheDir/updates/fitpulse-update.apk`
- 安装：通过 FileProvider 以 `application/vnd.android.package-archive` 调起系统安装器；若尚未授予「安装未知应用」权限，会先跳转系统授权页，回到应用后显示「继续安装」按钮
- 系统限制：Android 不允许应用静默覆盖安装，最终必须由用户在系统安装器中确认；应用不会自行重启或自动点击安装
- 错误处理：404（还没有发布 Release）、403 / 429（请求过于频繁）、网络失败、解析失败等都会转为中文提示；失败时如 Release 页面地址有效，提供「查看 Release 页面」兜底

## 二、技术与架构

- 语言：Kotlin 2.0.21
- UI：Jetpack Compose + Material 3（BOM 2024.12.01）
- 存储：DataStore Preferences（JSON 序列化）+ kotlinx.serialization 1.7.3；休息计时器快照与云端识别配置使用 SharedPreferences
- 架构：单 Activity + ViewModel + StateFlow + Repository，本地优先、离线可用
- 构建：AGP 8.7.3 / Gradle 8.9（已包含 Gradle Wrapper）/ JVM 17 及以上
- 网络：声明 `INTERNET` 权限，但仅当用户完成云端识别配置、确认隐私授权并启用后，才会向用户填写的 OpenAI 兼容 HTTPS 接口发起请求；未开启时应用不联网
- 密钥安全：API Key 使用 Android Keystore 的 `AES/GCM/NoPadding` 加密后保存在独立 SharedPreferences；不进入 DataStore、JSON 备份或界面回显；清除 Key / 清空全部数据会删除密文与 Keystore 密钥
- 后台提醒：`AlarmManager`（`setAndAllowWhileIdle`）+ `BroadcastReceiver` + 通知渠道 + 震动
- 主题与背景：九套调色板（浅色 / 深色各一套 ColorScheme）与外观模式持久化在 DataStore；背景图片保存为 `filesDir/theme_background.jpg`，由 `CompositionLocal`（`LocalHasCustomBackground`）通知顶栏、底部导航与卡片切换半透明容器
- 检查更新：GitHub Releases API（`releases/latest`）→ 版本号比较 → 内置 HTTPS 下载器（进度回调、150 MB 上限）→ FileProvider + 系统安装器；下载文件放在 `cacheDir/updates/`

```
app/src/main/java/com/fitpulse/planner/
├── MainActivity.kt              # 单 Activity 入口，跨午夜日期刷新
├── AppInfo.kt                   # 版本号、GitHub 仓库与作者邮箱、Release 地址
├── model/Models.kt              # 数据模型与中文标签（含 ThemeMode / ThemePalette）
├── domain/FitnessMath.kt        # BMR/TDEE、宏量、训练汇总、周报目标、体重趋势、PR 与日期工具
├── data/
│   ├── Library.kt               # 内置动作（96 种）、食物（56 种）、模板（4 套）
│   ├── BackupCodec.kt           # 备份编解码、摘要预览、合并、版本与范围校验
│   ├── MealPhotoStore.kt        # 餐食照片临时文件、FileProvider、EXIF 摆正、压缩与本地读写
│   ├── CloudFoodProtocol.kt     # 云端接口 URL 校验与 DeepSeek 地址迁移、请求构造、响应与错误解析、脱敏与清洗
│   ├── CloudFoodConfigStore.kt  # 云端配置持久化、Keystore AES-GCM 加解密、隐私授权状态
│   ├── CloudFoodRecognizer.kt   # HTTPS 调用、超时 / 大小限制、鉴权与中文错误映射
│   ├── ThemeBackgroundStore.kt  # 主题背景图片压缩保存与移除（应用私有目录）
│   ├── UpdateChecker.kt         # GitHub Release 解析、版本比较、APK 资产选择与检查
│   ├── UpdateDownloader.kt      # 更新 APK 下载、安装权限检查、FileProvider 调起系统安装器
│   └── AppRepository.kt         # DataStore 持久化、初始化与自动备份
├── rest/RestTimer.kt            # 休息计时持久化、AlarmManager 调度、通知与震动
├── ui/
│   ├── FitPulseApp.kt           # 顶栏（品牌图标）+ 5 个底部标签 + Snackbar 撤销 + 休息计时条 + 使用必读 / 主题面板
│   ├── FitPulseViewModel.kt     # 业务状态、自动识别任务、主题 / 背景、检查更新与安装状态
│   ├── components/              # 通用组件、日期导航、品牌图标 BrandIcon、主题面板 ThemePickerSheet、使用必读 UseGuideSheet
│   ├── screens/                 # 首次引导 / 今日 / 训练 / 饮食 / 周报 / 我的（含检查更新）/ 云端识别配置
│   └── theme/Theme.kt           # 九套调色板（浅色 / 深色）、字体与形状、自定义背景与遮罩
└── res/                         # 图标（角色照片自适应图标）、通知渠道、主题与字符串
```

## 三、构建方式

环境要求：JDK 17 及以上（本工程用 JDK 21 验证）、Android SDK Platform 35 与 Build-Tools 35.0.0。工程已包含 Gradle Wrapper（Gradle 8.9），克隆/解压后无需另装 Gradle。

```powershell
# 1) 指定 Android SDK 位置（二选一）
#    a. 用 Android Studio 打开本目录，自动生成 local.properties
#    b. 手动新建 local.properties 并写入 sdk.dir=<你的 Android SDK 路径>

# 2) 运行单元测试与 Lint
.\gradlew.bat testDebugUnitTest lintDebug

# 3) 构建 Debug APK
.\gradlew.bat assembleDebug

# 4) 构建正式版 Release APK（需要本机签名配置，见下）
.\gradlew.bat assembleRelease
```

产物路径：Debug 为 `app/build/outputs/apk/debug/app-debug.apk`，正式版为 `app/build/outputs/apk/release/app-release.apk`。

说明：

- 仓库内不包含 `local.properties`（与 `.gradle/`、`.kotlin/`、`build/`、`.idea/` 一同被 `.gitignore` 忽略），需要在本机按上面方式生成。
- 仓库内不包含签名密钥与密码：`keystore.properties`、`*.jks`、`*.keystore` 都被 `.gitignore` 忽略。
- 若在本机直接联网构建，Wrapper 会自动下载 Gradle 8.9 分发包；若本机已有 Gradle 8.9 与完整依赖缓存，可加 `--offline` 离线构建。

### 正式版签名

Release 构建从工程根目录的 `keystore.properties` 读取签名信息（该文件只保存在本机，不会提交到 GitHub）：

```properties
storeFile=/absolute/path/fitpulse-release.jks
storePassword=******
keyAlias=fitpulse
keyPassword=******
```

- 存在 `keystore.properties` 时，`assembleRelease` 自动使用 `signingConfigs.release` 签名并产出 `app-release.apk`。
- 没有该文件时，`assembleRelease` 仍可执行，但只会产出未签名 APK（`app-release-unsigned.apk`），不能直接安装。
- 生成新密钥库可用：`keytool -genkeypair -v -keystore fitpulse-release.jks -storetype PKCS12 -alias fitpulse -keyalg RSA -keysize 2048 -validity 10950`。
- 后续版本必须使用同一个密钥库签名，否则已安装用户无法覆盖升级。

## 四、验证结果（v1.4.1 正式版实际执行）

| 项目 | 结果 |
| --- | --- |
| `testDebugUnitTest` | BUILD SUCCESSFUL，**101 个测试全部通过**（FitnessMathTest 29 + BackupCodecTest 12 + BackupCodecV120Test 6 + CloudFoodProtocolTest 33 + LibraryTest 8 + UpdateCheckerTest 10 + MealPhotoStoreTest 3），0 failure / 0 error / 0 skipped |
| `lintDebug` | BUILD SUCCESSFUL，**0 error、4 warning**（2 项为云端配置保存 / 清除时有意使用同步 `commit()` 的 `ApplySharedPref` 提示；1 项为 API 26–27 兼容分支的系统 `ExifInterface` 提示；1 项为 `UpdateDownloader` 中 `SDK_INT >= O` 的 `ObsoleteSdkInt` 冗余判断提示） |
| `assembleRelease` | BUILD SUCCESSFUL，Release 签名与 `app-release.apk` 打包通过 |
| APK 签名校验（apksigner） | `Verifies`，APK Signature Scheme v2 通过；签名证书 `CN=mofashi46, OU=FitPulse, O=FitPulse, L=Hefei, ST=Anhui, C=CN`，证书 SHA-256 `F779303374B255E0C5E47F24C5DDB099707798E5631CDA933B5F2888EF54DEE2` |
| 包信息（aapt2 badging） | `com.fitpulse.planner`，versionCode `6`，versionName `1.4.1`，minSdk 26，targetSdk 35 |
| 权限检查 | `INTERNET`、`POST_NOTIFICATIONS`、`VIBRATE`、`REQUEST_INSTALL_PACKAGES` 与系统自动生成的 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`；**没有** `CAMERA` 权限，未开启明文流量 |
| 产物大小 | 12,113,717 字节（约 11.55 MiB） |
| APK SHA-256 | `F8FC08E1214B3ED75C83210D532F2A616B54BF4F308DB1577983EBFF3B3EDE6C` |


## 五、数据存储与隐私

- 训练、饮食与身体数据保存在本机 `DataStore Preferences` 中（单条 JSON）；不建账号、不做埋点。未配置或关闭云端识别时，应用所有功能均可离线使用且不会发起网络请求。
- 餐食照片压缩后保存在应用私有目录 `filesDir/meal_photos`，拍照临时文件放在 `cacheDir/meal_capture`，并在取消、保存成功或保存失败后清理。
- 云端识别为显式选择开启的功能：用户须填写接口与模型、输入 API Key、打开「隐私授权」和「启用云端识别」并保存。启用后，只有用户在饮食页拍照或选择相册图片时，本次照片才会被压缩为 JPEG 并通过 HTTPS 上传到用户填写的接口；照片不会发送到其他服务器，本地原流程不受影响。
- 云端调用可能产生第三方服务费用，具体价格、数据留存与合规条款以用户选择的服务商为准；面向公众发布时建议自建后端中转，不要把服务商密钥长期内置在客户端。
- API Key 使用 Android Keystore `AES/GCM/NoPadding` 加密后存入独立 SharedPreferences，不写入 DataStore、JSON 备份、日志或错误提示；输入框采用密码隐藏，保存后不回显，留空保存表示保留现有 Key。
- `android:allowBackup="false"`（不参与系统云备份）。`AndroidManifest.xml` 声明 `INTERNET`（云端识别与检查更新使用）、`POST_NOTIFICATIONS`（Android 13+ 组间休息提醒）、`VIBRATE`（到点震动）与 `REQUEST_INSTALL_PACKAGES`（仅用于安装从 GitHub Release 下载的更新 APK）；没有 `CAMERA` 或存储权限。拍照通过系统相机 Activity 与 `FileProvider` 完成，相册与主题背景图片通过系统照片选择器 / 文件选择器完成。
- 卸载应用、清除应用数据或使用「清空全部数据」都会删除本机记录、照片、云端识别配置与加密密钥，请先通过「我的 → 导出备份」保存文件。
- 主题背景图片保存在应用私有目录 `filesDir/theme_background.jpg`（压缩后 ≤ 5 MB），不写入备份、不上传；「移除背景」或「清空全部数据」时会删除该文件。
- 检查更新只在用户点击「检查更新」后访问 `AppInfo.kt` 中配置的 GitHub 仓库接口（`https://api.github.com/repos/<owner>/<repo>/releases/latest`）；下载的安装包放在应用缓存目录 `cacheDir/updates/`，安装必须由用户在系统安装器中确认。使用必读的已读标记（`user_guide_seen`）、主题与外观模式同样只保存在本机 DataStore。
- 导出 / 导入通过系统文件选择器（SAF）完成，无需存储权限；JSON 备份只保存照片文件名，不包含图片本体，也不包含云端接口 / 模型 / API Key 配置。跨设备恢复备份时照片可能缺失。

## 六、备份格式

导出的 JSON 是带信封的格式，便于后续演进与安全校验：

```json
{
  "format": "fitpulse-android-backup",
  "version": 1,
  "exportedAt": "2026-12-17T08:00:00Z",
  "data": {
    "schemaVersion": 1,
    "profile": { "...": "..." },
    "days": { "2026-12-17": { "...": "..." } },
    "customExercises": [],
    "customFoods": []
  }
}
```

导入时的校验规则（`BackupCodec.decode`）：

- 文件长度上限 5,000,000 字符；超出直接拒绝。
- `format` 必须为 `fitpulse-android-backup`，`version` 目前仅支持 `1`。
- 对超出合理范围或非有限值的字段做钳制（例如年龄 10–100、身高 100–250cm、体重 20–400kg、每日饮水 0–20000ml、宏量目标上限等），名称去除首尾空白并按长度截断。
- 日期键必须是合法 ISO 日期（`yyyy-MM-dd`）且与条目内 `date` 字段一致，否则丢弃该条记录。
- 旧版备份缺少围度、体脂、休息秒数、计数快照、份量选项、收藏 / 最近、动作级休息开关、自定义训练模板、照片字段等新字段时，会以默认值兼容加载。
- 自定义训练模板会做数量上限、字段范围、去重与空动作过滤；餐食照片文件名仅接受安全文件名，非法路径会被清空，对应估算标记同步清除。
- 导入前可先看到摘要，并选择「合并导入」（当前日期优先，补齐缺失日期与自定义项）或「覆盖导入」。

**已知限制**：本格式与网页旧版的「裸 JSON」状态不兼容，尚未实现网页旧备份迁移；如需要，可在后续版本中增加旧格式识别与字段映射。

## 七、参考与许可

- 产品功能与算法来源于本项目原有的 FitPulse Planner 网页版（React + TypeScript + Vite）。
- 设计与同类产品思路参考了若干开源 Android 健身项目，但**未复制任何第三方源码**，当前代码均为原创实现。
- 本项目尚未添加开源许可证；如需允许他人复用代码，请先补充 `LICENSE` 文件。
