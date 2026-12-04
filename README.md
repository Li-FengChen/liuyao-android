# 六爻随身

六爻随身是一款安卓应用，提供摇卦、纳甲排盘、卦例管理和古籍阅读。它可以把排好的卦和对应的古籍资料交给你配置的 AI 服务解读。

[下载 v0.9.9 安卓安装包](https://github.com/Li-FengChen/liuyao-android/releases/download/v0.9.9/liuyao-android-v0.9.9.apk) · [查看发布页](https://github.com/Li-FengChen/liuyao-android/releases/tag/v0.9.9)

## 主要功能

- **起卦和排盘**。摇手机模拟三枚铜钱，也可按键代摇或手动记录六爻。排盘包含本卦、变卦、动爻、世应和起卦历法。
- **卦例管理**。六爻齐全后自动保存，支持备注、隐藏占问、复制卦盘、导出高清 PNG 和回收站。
- **古籍知识库**。内置包括《京氏易传》在内的六爻资料，支持 Markdown 阅读和按文件夹导入。卦象采用可缩放、可查找的 Unicode 卦符。
- **AI 解卦**。软件在后台定位本卦和变卦对应的文献章段，确认后把原文和卦盘交给所选服务。支持自定义提示词、核对返回盘面，并为每条卦例保存最多三份解读。

## 安装与使用

安装包支持 Android 8.0 或更新版本。打开「起卦」，填写占问、选择类别，再点「开始摇卦」。每摇一次停一下，三枚铜钱落下后会记录一爻，从初爻到上爻依次完成。第一次录入时记录北京时间，点时间可补录旧卦。

底部是「起卦」「卦例」「更多」。「更多」中可以进入设置、回收站和知识库。设置按「AI 解卦」「摇卦震动」「排盘与阅读」分组，点具体项目进入编辑页面。在「更多 → 设置」可以开关摇卦震动、设置 200–800 毫秒的持续时长，并在时长或强度页试震。支持调节震幅的手机有轻柔、适中、强烈三档，默认强烈。

第六爻落下时自动保存卦例。点「查看排盘」可查看完整盘面和起卦时间。卦象描述列出本卦、所属卦宫、六爻爻值、动爻、变卦或静卦，以及世应爻位。卦盘与「卦例」页可添加、编辑备注、切换占问原文的显示，或将单条记录移入回收站。眼睛开关按卦例保存，也会用于新导出的图片。

在「更多 → 回收站」可查看到期时间、恢复卦例或永久删除。卦例从移入时起保留七天，到期由系统后台任务清理，打开应用时也会检查到期记录。

在新卦或历史卦例的卦盘上点「导出图片」，即把占问、起卦历法、本卦与变卦、六爻盘面和文字描述保存为宽 1440 像素的无损 PNG。可到手机相册的「六爻随身」相册查看。Android 8 和 9 首次导出时会申请写入相册所需的存储权限。

「复制卦盘」一次复制可见占问、起卦时间、六爻排盘和卦象文字描述。点「展开 AI 解卦」查看已保存的解读或发起新解读，点「收起 AI 解卦」返回精简视图。AI 解读可以整份或逐小节复制。复制内容沿用这条卦例的占问隐藏设置。

「选择占问类型」可按大类浏览，也可输入面试、退款、考研等关键词搜索。也可以选择「其他／自定用神」。

AI 解卦前，应用会在后台按本卦和变卦查找《京氏易传》对应小节、古籍卦例及其他内置或导入的 Markdown 章段。相同章段合并发送，卦例页面省去单独的文献位置列表。

占问者性别可选男、女或不指定。「占男女」是独立题型，古籍取象仅用于传统解读。

「更多 → 设置 → 阅读字体」可切换宋体（衬线）、黑体（无衬线）或文楷。默认是宋体，应用于知识库和解读正文。在笔记右上角点「字体」也能直接切换，并保留当前阅读位置。应用内宋体和文楷分别基于 Noto Serif SC 与 LXGW WenKai Lite，已按常用字符制作子集并随包附开放许可。 [Noto Serif SC](https://github.com/google/fonts/tree/main/ofl/notoserifsc) · [LXGW WenKai Lite](https://github.com/lxgw/LxgwWenKai-Lite)

卦盘的「起卦时间」显示公历日期、时分秒、时区、农历（含闰月）、当前节气、月建交节、四柱、月建日辰、旬空、月破、日冲和日界。动卦并列显示本卦和变卦的六爻，每爻标注纳甲干支与五行、六亲，有旬空、月破或日冲时也会标出。本卦同时显示六神、世应、原始爻值与伏神。回看卦例时按当初保存的起卦时间和日界重建卦盘。

## 导入 Markdown

内置内容包括「六爻古籍AI知识库」的典籍和专题，以及《京氏易传》简体四库本。点进一本书后可逐卷查阅。印刷卦图在正文显示为可选中的 Unicode 卦符和卦名，例如「䷹ 兑为泽」。单爻和三爻教学示例使用对应的爻符和经卦字符。阅读页顶部的「卦象大小」可选小号、中号或大号。跨页或同一卦例分成多块的图会合并呈现，可以点「核对原页」查阅底图。知识库可用卦符或卦名搜索。

《京氏易传》按整本书、八宫和单卦组织，每卦有独立的原文小节。可以在知识库中按卦名或卦符查阅。

在「更多 → 知识库」点「导入 Markdown」，可一次选择多个文件，也可选择整个文件夹。应用读取其中 UTF-8 编码的 `.md` 和 `.markdown` 文件（每个文件最多 1 MiB），并保留所选目录和子目录。已导入的笔记可搜索、阅读，目录内的相对 Markdown 链接也能跳转。

笔记详情和解卦出处按 Markdown 格式显示标题、段落、加粗、列表、引用、表格、代码和任务清单。Obsidian 双链能在库内找到目标时可直接跳转。Markdown 内嵌的图片数据随笔记显示，网络图片可点开链接查看。引用的本地附件显示图片说明。

## 接入 API

在「更多 → 设置 → API 连接」选择厂商，App 会填好兼容 Chat Completions 的服务地址。首次打开默认显示 DeepSeek。填写厂商提供的模型名或模型 ID 并保存，然后到「API 密钥」新增该服务的密钥。使用专属域名、其他地域或兼容网关时，选择「自定义」后填写 HTTPS 基址或完整的 `/chat/completions` 地址。

| 厂商 | 预填地址 | 官方文档 |
| --- | --- | --- |
| DeepSeek | `https://api.deepseek.com/chat/completions` | [DeepSeek](https://api-docs.deepseek.com/zh-cn/api/create-chat-completion/) |
| 阿里云百炼（北京） | `https://dashscope.aliyuncs.com/compatible-mode/v1` | [阿里云](https://help.aliyun.com/zh/model-studio/base-url) |
| 月之暗面 Kimi（中国站） | `https://api.moonshot.cn/v1` | [Moonshot AI](https://github.com/MoonshotAI/kimi-cli/blob/main/docs/en/configuration/config-files.md) |
| 智谱 AI | `https://open.bigmodel.cn/api/paas/v4` | [智谱 AI](https://docs.bigmodel.cn/cn/best-practice/case/ai-search-engine) |
| 火山方舟（北京） | `https://ark.cn-beijing.volces.com/api/v3` | [火山方舟](https://docs.volcengine.com/docs/ark/integrate-third-party-tools?lang=zh) |
| 硅基流动（国内站） | `https://api.siliconflow.cn/v1` | [硅基流动](https://docs.siliconflow.cn/docs/usercases/use-siliconcloud-in-KiloCode) |
| OpenAI | `https://api.openai.com/v1` | [OpenAI](https://developers.openai.com/api/reference/resources/chat/subresources/completions/methods/create) |

填写要新增的 API 密钥并保存时，可以给它取名。每个服务地址可保存多条密钥，新增的一条会被选为该地址使用的密钥。在「管理 API 密钥」点选某一条，即可查看、设为使用或仅删除该条。删除正在使用的密钥后，可在列表选择同一地址的另一条。原版本保存的密钥会以「原有密钥」保留在列表中。

在「更多 → 设置 → AI 解读提示词」可修改内置提示词或恢复默认。默认提示词要求按本次占问取用、引用知识库依据、说明判断成立的条件。每条卦例自动保存通过核盘的解读，最多保留三份。解读以 Markdown 排版显示，包含模型、生成时间及 AI 正文中的文献引用编号。可以逐份删除，腾出位置后再解读。

在卦盘点「开始 AI 解卦」并确认发送后，应用会把本次占问、已填性别、排盘、卦象描述和所有定位到的文献章段原文发给所选服务。厂商返回输入容量超限时，应用会分批发送原文，由模型先提取相关依据，再综合解卦。使用自定义提示词时，固定核盘规则仍然生效。应用会核对返回的盘面标记，并检查正文中可识别的卦名、动爻、爻值及世应。首次核对失败会重试一次，仍未通过时显示错误。支持工具调用的模型可以搜索内置及导入的知识库，或读取选中的章段。服务明确返回不支持工具调用时，应用会使用随盘提供的文献继续解读。密钥用 Android Keystore 加密保存。 [DeepSeek 工具调用文档](https://api-docs.deepseek.com/guides/tool_calls/)

API 请求失败时，提示会显示 HTTP 状态、当前模型名，以及服务商返回的错误码和说明（如果有）。出现 HTTP 400 时，可以用提示中的模型名和厂商控制台上的模型 ID 核对。

## 排盘规则

- 排盘采用北京时间 UTC+8，使用节气交接时刻定月建。支持 1901–2100 年，默认 00:00 换日，可切换到 23:00。节气时刻由 Astronomy Engine 2.1.19 计算，农历月首由 lunar-javascript 1.7.7 生成，两份表随应用离线使用。近节气交接的个案可按历书核对。 [Astronomy Engine](https://github.com/cosinekitty/astronomy) · [lunar-javascript](https://github.com/6tail/lunar-javascript) · [香港天文台公历农历对照表](https://www.hko.gov.hk/en/gts/time/conversion.htm) · [香港天文台 2026 年历书](https://www.hko.gov.hk/en/gts/astron2026/almanac2026_index.htm)
- 按《卜筮正宗·纳甲装卦歌》采用震卦内外纳庚，地支按《增删卜易·浑天甲子章》取内子寅辰、外午申戌。变爻六亲以本卦卦宫为基准。

## 从源码构建

仓库包含 Android Java 源码、界面资源、排盘用的历表和字体、构建脚本及测试。内置知识库的 Markdown、图版和索引另以[构建数据包](https://github.com/Li-FengChen/liuyao-android/releases/download/v0.9.9/liuyao-knowledge-v0.9.9.zip)随 v0.9.9 提供。

在 Windows 安装 PowerShell 7、JDK 17、Android SDK 35 和 Build Tools 35.0.0。克隆仓库，将数据包解压到仓库根目录，确认出现 `build-data` 文件夹。修改下列路径使其指向你的 JDK 和 SDK。

```powershell
./build.ps1 -JavaHome 'C:\Tools\jdk-17' -AndroidJar 'C:\Android\platforms\android-35\android.jar' `
    -BuildTools 'C:\Android\build-tools\35.0.0' `
    -KnowledgeRoot './build-data/六爻古籍AI知识库' `
    -JingBook './build-data/京氏易传/京氏易传（四库全书本）.md'
```

首次构建会从 Maven Central 下载并校验 Markdown 依赖。脚本运行核心测试，并在 `dist/六爻随身-安卓.apk` 生成测试签名 APK。自行构建使用本地签名，升级已安装的版本时需要相同的签名。 [CommonMark Java](https://github.com/commonmark/commonmark-java)
