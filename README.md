

# 时迹

<p align="center">
  <img src="https://szx-bucket1.oss-cn-hangzhou.aliyuncs.com/picgo/logo.png" alt="logo" width=120 />
</p>

时间的轨迹，记录每一个节点的财富状态。

最新版本下载地址：[点击下载](https://gitee.com/szxio/bookkeeping-app/releases)

## 简介

**时迹** 是一款轻量级个人资产快照记录工具。不同于传统记账软件逐笔记录收支，它采用「定期快照」的方式——你只需在某个时刻将各个平台的资产总额记录下来，就能在时间线上清晰地看到自己的财富变化轨迹。

## 应用截图

<img src="https://szx-bucket1.oss-cn-hangzhou.aliyuncs.com/picgo/image-20260420174146789.png" alt="image-20260420174146789" width="400"/>

<img src="https://szx-bucket1.oss-cn-hangzhou.aliyuncs.com/picgo/image-20260420174157395.png" alt="image-20260420174157395" width="400" />

<img src="https://szx-bucket1.oss-cn-hangzhou.aliyuncs.com/picgo/image-20260420174219060.png" alt="image-20260420174219060" width="400" />

<img src="https://szx-bucket1.oss-cn-hangzhou.aliyuncs.com/picgo/image-20260420174230118.png" alt="image-20260420174230118" width="400" />

## 核心功能

- **多平台资产汇总**：支持支付宝、微信、招商银行、同花顺、雪球等主流平台，也可自定义添加任意平台。每次快照记录各平台余额，自动计算总资产。
- **智能对比分析**：每条快照与上一次自动对比，显示变动金额和百分比。顶部卡片根据涨跌动态切换渐变底色——红色代表增长，绿色代表减少，一眼掌握趋势。
- **资产对比**：可勾选多条快照，用竖向卡片查看总资产和各平台差额。
- **截图凭证**：支持上传 App 截图作为凭证，永久保存到本地，方便回溯核对。
- **金额识别**：配置百度云 OCR 和阿里云百炼密钥后，可从截图自动读取平台和余额。
- **红果跳过助手**：在安卓端通过无障碍服务，辅助跳过红果免费短剧的开屏和剧中广告。
- **检查更新**：启动时静默检查版本，也可在设置页手动检查。
- **中文大写金额**：自动将总资产转为中文大写形式（如「壹万贰仟叁佰肆拾伍元整」），适合正式场合参考。
- **备注记录**：每次快照可附加备注，记录变动原因（如「年终奖到账」、「基金大跌」）。

## 红果跳过助手

红果跳过助手用于在安卓手机上辅助处理红果免费短剧页面中的广告提示。它只在红果前台、且界面提示明确时工作。

使用方法：

1. 打开底部「工具箱」。
2. 按需打开「开屏跳过」或「剧中广告上滑」。
3. 前往系统无障碍设置，启用「时迹 · 红果跳过助手」。
4. 小米手机可在工具箱中展开「小米手机设置图解」查看步骤。图解默认收起，点击后展开。

说明：

- 开屏跳过：出现可用的「跳过」按钮时点击一次。
- 剧中广告上滑：出现「上滑继续看短剧」提示后上滑一次，需要 Android 7.0 或更高版本。
- 倒计时未结束或提示不明确时，请手动操作。
- 关闭两个开关可暂停操作；如需撤销授权，请在系统设置中关闭无障碍服务。

## 金额识别

金额识别用于在新增快照时，从截图中读取平台和余额。识别时，手机会把截图发给百度 OCR，再把识别出的文字发给阿里云百炼，两项服务可能计费，请先遮挡卡号等敏感信息。

配置方式：

1. 打开底部「设置」。
2. 进入「金额识别设置」。
3. 分别填写百度智能云 API Key、Secret Key，以及阿里云百炼 API Key。
4. 可按需打开「选图后自动识别」和「在本机记住密钥」。

申请地址：

- 百度智能云 OCR：[https://console.bce.baidu.com/ai/#/ai/ocr/overview/index](https://console.bce.baidu.com/ai/#/ai/ocr/overview/index)
- 阿里云百炼：[https://bailian.console.aliyun.com/](https://bailian.console.aliyun.com/)

设置页中对应输入框下方提供「去百度智能云申请」和「去阿里云百炼申请」链接，可直接打开申请页面。

## 资产对比

首页点击「资产对比」后，先进入勾选页，按日期和总资产多选至少 2 条快照，再进入结果页。

结果页使用竖向卡片布局，每张卡片显示日期、总资产和各平台金额，不再左右横滑。第一张卡片作为基准；基准卡会显示相对上一笔快照的变化，后续卡片显示相对基准卡的变化。涨跌只显示箭头和差额金额，不显示百分比。差额为 0 时按普通文本显示。

## 检查更新

应用会读取远程 `version.json`，与本地版本号比较。远程版本更高时，弹出「发现新版本」，确认后打开下载地址。

- 主地址：[https://gitee.com/szxio/bookkeeping-app/raw/master/version.json](https://gitee.com/szxio/bookkeeping-app/raw/master/version.json)
- 备用地址：[https://raw.githubusercontent.com/SongZX0106/jizhangben/master/version.json](https://raw.githubusercontent.com/SongZX0106/jizhangben/master/version.json)
- 启动时静默检查一次，无更新或请求失败时不影响正常启动。
- 设置页底部可查看当前版本，并手动点击「检查更新」。已是最新版本时，会提示「已是最新版本」。

发版时请同步更新仓库根目录 `version.json` 中的 `version`、`changelog` 和 `download_url`，并在 `manifest.json` 中修改版本号后重新打包。

## 设置页

底部「设置」进入菜单式设置页。进入后只显示设置项列表，不直接展示输入框。

当前菜单项：

- **金额识别设置**：显示「已配置」或「未配置」。点击后进入详情页填写 API Key。

版本号和「检查更新」位于设置页底部。

## 技术架构

| 层级       | 技术选型                                                                            |
| ---------- | ----------------------------------------------------------------------------------- |
| 框架       | uni-app（一套代码，多端发布：Android/iOS App、微信/支付宝小程序、H5）               |
| 视图层     | Vue 3 Composition API + `<script setup>`                                            |
| 构建工具   | Vite                                                                                |
| UI 组件    | uni-icons + 自研组件（无第三方 UI 库依赖）                                          |
| 数据存储   | 设备本地 Storage（JSON 序列化），零服务器依赖                                       |
| 图片持久化 | uni.saveFile 将临时路径转为永久存储                                                 |
| 字体       | Playfair Display（标题衬线）+ JetBrains Mono（数值等宽）+ Noto Serif SC（中文衬线） |

## 设计特色

- **杂志级排版**：混合使用衬线体与等宽体，搭配精心调配的暖色系色盘（米白底 `#f5f2ed`、羊皮纸卡片 `#fffdf9`、赭红强调 `#c45d3e`）。
- **时间线叙事**：快照按年份分组，用竖线串联，每张卡片带 Polaroid 风格的微倾截图缩略图。
- **情感化反馈**：顶部 Hero 卡片根据资产涨跌自动渲染不同色调的渐变背景，让数据不只是数字，更有一种情绪上的直观感知。
- **本地优先**：快照和截图默认保存在本机。金额识别和检查更新会按需联网，不登录账号。

## 项目结构

```
app/
├── pages/
│   ├── index/index.vue              # 首页：资产快照总览 + 时间线
│   ├── add/index.vue                # 新增：创建快照记录
│   ├── tools/index.vue              # 工具箱：红果跳过助手
│   ├── settings/index.vue           # 设置：菜单列表 + 版本检查
│   ├── settings/recognition.vue     # 金额识别设置详情
│   ├── compare/select.vue           # 资产对比：勾选快照
│   └── compare/result.vue           # 资产对比：竖向卡片结果
├── utils/
│   ├── update.js                    # 版本检查
│   ├── recognitionSettings.js       # 金额识别配置
│   └── assetCompare.js              # 资产对比计算
├── static/                          # 静态资源（字体、样式）
├── App.vue                          # 根组件
├── main.js                          # 入口文件
├── pages.json                       # 页面路由配置
└── manifest.json                    # 应用配置
```





