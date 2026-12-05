# Android 主机三标签 UI 验证

本报告由通过的 Android 35、7.6 英寸折叠屏 KVM UI smoke artifact 自动生成。截图是 artifact 中原始 PNG 字节的逐字节副本。

## 运行来源

- 仓库：`KiriKira/Madoka`
- 源提交：`b316bb729ff486d670d176e9a9becdbad33a77df`
- GitHub Actions run：[47503922154](https://github.com/KiriKira/Madoka/actions/runs/47503922154)
- artifact ID：`15926800113`
- artifact digest：`sha256:f0e5664e1333a651612e52ef9409480542588b5224140545e8bd3edbdba6e005`
- APK：`app-debug.apk`，SHA-256 `d4635c119b325022457346783f2343d0f0adf71afbaa7f8201ac7369567516bf`，22532512 字节
- artifact 内未配对 smoke：`pass`（2026-12-05T09:32:16.393106+00:00）
- artifact 内配对 fixture：`pass`（2026-12-05T09:36:13.786005+00:00）
- 报告生成时间：`2026-12-05T09:36:32Z`

## 验证范围

未配对流程覆盖电话记录页、拨号键盘、短信列表、设置与备份入口，以及窗口旋转、折叠、展开和挖孔安全区。配对 fixture 使用离线合成的会话、两张 SIM、三条短信和通话记录；新建短信草稿经历 IME、旋转、折叠和展开。

四张出站准备、通话中、通话键盘和来电截图来自进程内合成 coordinator UI 状态；没有启动 SIP、Telecom、音频或蜂窝通话，未发送或接收短信。配对 fixture 结果要求 `fixture_active_call_ui=pass`。

本报告只验证 Android Emulator 上的界面流程，不代表 Z Fold8 真机、真实 SIM 短信收发、SIP 注册或双向语音已完成设备验收。

## 截图与文件校验

| 页面 | PNG | 尺寸 | 文件 SHA-256 |
|---|---|---:|---|
| 三标签导航 | [`images/host_navigation_initial.png`](images/host_navigation_initial.png) | 1768 × 2208 | `e29b3200fd1966a33ed2c10cdae272b0cec92f2a94d4f9937f2e8be6e9b9e266` |
| 未配对电话记录页 | [`images/host_call_history.png`](images/host_call_history.png) | 1768 × 2208 | `6128b7fabc2c5ebd6a2f753181f08b5c10cb00ef73b167e0024894186132bc6d` |
| 独立拨号键盘 | [`images/host_dialpad.png`](images/host_dialpad.png) | 1768 × 2208 | `628af77cc02c22de727b4c2680a38a542ef8906b3d876639a1610df6b1efac6a` |
| 短信会话列表 | [`images/host_sms_thread_list.png`](images/host_sms_thread_list.png) | 1768 × 2208 | `0c40ac9d5222c74f634f4861a4f6e8829734f71e95edde1eff6552a3583c58d3` |
| 设置与配对表单 | [`images/host_settings_tab.png`](images/host_settings_tab.png) | 1768 × 2208 | `86e1be6d7869c2e47a8c84de72b08f907951e9c6fa72029ebd10874da16f0ce2` |
| 设置中的短信备份入口 | [`images/host_settings_backup_entry.png`](images/host_settings_backup_entry.png) | 1768 × 2208 | `a5e0cd8ed58154e2226306b66954020a6270268a6b367bdd0bb29548075e2717` |
| 主界面合拢窗口 | [`images/folded_ui.png`](images/folded_ui.png) | 1768 × 2208 | `74688201d0e470018a0bc62c6515434cd82ee399d2090b0fccdb40185f7a9047` |
| 主界面展开窗口 | [`images/unfolded_ui.png`](images/unfolded_ui.png) | 1768 × 2208 | `42a5f3b02054eda2ac9a3bbf8d6d4ff04c0473e76d8fe7fd29df8ca0b7088759` |
| 显示挖孔时的主界面 | [`images/hole_cutout_enabled.png`](images/hole_cutout_enabled.png) | 1768 × 2208 | `041b44b7d53a1d2b216aab944df7b16d02a2c7edfc8993a6f04079f75774fb44` |
| 滚动后可见的备份入口 | [`images/main-backup-entry-host.png`](images/main-backup-entry-host.png) | 1768 × 2208 | `8c43ad1e0138c725bb730a1026d04100629fabdb7f862588b95b35de25036830` |
| 短信备份与归档页面 | [`images/backup-overview.png`](images/backup-overview.png) | 1768 × 2208 | `b0bcacdaa3716dcfd975b6935483f65a80739c698c84c1cdf8666ef1c2d9595f` |
| 备份页面横屏 | [`images/backup-rotation-landscape.png`](images/backup-rotation-landscape.png) | 2208 × 1768 | `e41a80e0c0bb21bfec3310456570088365b773f724660097a64927515a6cd895` |
| 备份页面竖屏 | [`images/backup-rotation-portrait.png`](images/backup-rotation-portrait.png) | 1768 × 2208 | `c6778788010d0fcdf1e1934affe9517fcec73a84970bc4940bbee29d81fdd46e` |
| 备份页面合拢 | [`images/backup-folded.png`](images/backup-folded.png) | 1768 × 2208 | `7dfc58cd0e1111e2cefee29e72274c6178bd7db63b99d73eed3cdcb8411fd644` |
| 备份页面展开 | [`images/backup-unfolded.png`](images/backup-unfolded.png) | 1768 × 2208 | `c6778788010d0fcdf1e1934affe9517fcec73a84970bc4940bbee29d81fdd46e` |
| 挖孔安全区中的备份页面 | [`images/backup-cutout.png`](images/backup-cutout.png) | 1768 × 2208 | `c6778788010d0fcdf1e1934affe9517fcec73a84970bc4940bbee29d81fdd46e` |
| 合成短信归档导入预览 | [`images/backup-import-preview.png`](images/backup-import-preview.png) | 1768 × 2208 | `a7075cf909aab990b2e03f9c6ee4681ae15de7951a42487466410fecae33a08f` |
| 导入后的归档历史 | [`images/backup-imported-history.png`](images/backup-imported-history.png) | 1768 × 2208 | `723392c2af29454ef7e3ed81fd5f972ffd268c6a3fe5b6c4c4cad4573b10c354` |
| 配对状态下的三标签 | [`images/paired-fixture/paired_three_tabs.png`](images/paired-fixture/paired_three_tabs.png) | 1768 × 2208 | `93086ce08fdac7926ac49cc58267aa5e99efea5932dfe0ab4026184a468e519d` |
| 双 SIM 合成通话记录 | [`images/paired-fixture/paired_call_history.png`](images/paired-fixture/paired_call_history.png) | 1768 × 2208 | `f69247e01e0956f8e5661e59f17b6deb29fe16af5b33af093dc963fa29d791e0` |
| 从通话记录预填号码的拨号页 | [`images/paired-fixture/paired_dialpad_from_history.png`](images/paired-fixture/paired_dialpad_from_history.png) | 1768 × 2208 | `b8aca2596fd0a97b90a253294f9fec9cf36f028dc55bdca4192c15387b5a52d0` |
| 配对状态下的独立拨号键盘 | [`images/paired-fixture/paired_dialpad.png`](images/paired-fixture/paired_dialpad.png) | 1768 × 2208 | `b8aca2596fd0a97b90a253294f9fec9cf36f028dc55bdca4192c15387b5a52d0` |
| 三条合成短信会话 | [`images/paired-fixture/paired_sms_threads.png`](images/paired-fixture/paired_sms_threads.png) | 1768 × 2208 | `3690a0388942efa5b80f49fb7b6d6fbbb1ac65eac14a54b7549380cd1a7a918c` |
| 合拢窗口中的短信会话 | [`images/paired-fixture/paired_sms_threads_folded.png`](images/paired-fixture/paired_sms_threads_folded.png) | 1768 × 2208 | `70bfc1993ab195904281b46beebeb9380404f50afed657cc4d85f8a4e19b184c` |
| 展开窗口中的短信会话 | [`images/paired-fixture/paired_sms_threads_unfolded.png`](images/paired-fixture/paired_sms_threads_unfolded.png) | 1768 × 2208 | `3690a0388942efa5b80f49fb7b6d6fbbb1ac65eac14a54b7549380cd1a7a918c` |
| 既有短信对话与回复框 | [`images/paired-fixture/paired_sms_conversation.png`](images/paired-fixture/paired_sms_conversation.png) | 1768 × 2208 | `7d7c8e57925c5d7c834a33b999176a7d92284396b45729cb95927de379b7f586` |
| 新短信编辑页 | [`images/paired-fixture/paired_new_message.png`](images/paired-fixture/paired_new_message.png) | 1768 × 2208 | `f36196595bb79b2d5a693a5f854e8be312c8878691cf696101ac94328fdbf447` |
| 选择 SIM 2 的新短信页 | [`images/paired-fixture/paired_new_message_sim_b.png`](images/paired-fixture/paired_new_message_sim_b.png) | 1768 × 2208 | `0d6f922aa1b057f4bc273e6ab49ccd5644a7f96f47f73b127b48083f83e0b516` |
| 横屏且键盘显示时的短信草稿 | [`images/paired-fixture/paired_new_message_landscape.png`](images/paired-fixture/paired_new_message_landscape.png) | 2208 × 1768 | `5b020c39844f2d6af5aa79048a0e5352a83edcec3e355577d740d4136228449e` |
| 合拢窗口中的短信草稿 | [`images/paired-fixture/paired_new_message_folded.png`](images/paired-fixture/paired_new_message_folded.png) | 1768 × 2208 | `a13dac45eccdb9a0ac469d4fd7c4c79e569615d8cae6370a077fdf163dd97c2b` |
| 展开窗口中的短信草稿 | [`images/paired-fixture/paired_new_message_unfolded.png`](images/paired-fixture/paired_new_message_unfolded.png) | 1768 × 2208 | `bc86c1d7da35d42ca6eba9756af6c553f42e913d605bda20f5c5aea83311a1ce` |
| 配对状态下的设置 | [`images/paired-fixture/paired_settings.png`](images/paired-fixture/paired_settings.png) | 1768 × 2208 | `c319976190c207608e3433db31803c86f73227e207c2e203bc09a577dfe481f1` |
| 配对设置中的短信备份入口 | [`images/paired-fixture/paired_settings_backup.png`](images/paired-fixture/paired_settings_backup.png) | 1768 × 2208 | `784c8c0a9fe46ca99c8a9fcd8634548c48d6f6df58f78fe82188512daf59f0e5` |
| 合成出站呼叫准备界面 | [`images/paired-fixture/call-synthetic-dialing.png`](images/paired-fixture/call-synthetic-dialing.png) | 1768 × 2208 | `4e4fbacd00b5c5e2eb131f628670b41a58faf48595e003336394d1429a08e7e0` |
| 合成通话中界面 | [`images/paired-fixture/call-synthetic-active.png`](images/paired-fixture/call-synthetic-active.png) | 1768 × 2208 | `d4243527fb89fab75fabfaef2236459d758c4c0fab178f9226680c376168327b` |
| 合成通话键盘界面 | [`images/paired-fixture/call-synthetic-keypad.png`](images/paired-fixture/call-synthetic-keypad.png) | 1768 × 2208 | `d4b0e01176ebb716cae0d0b601f19f2de41cd7413196f33b4432a0e6d5d10372` |
| 合成来电界面 | [`images/paired-fixture/call-synthetic-incoming.png`](images/paired-fixture/call-synthetic-incoming.png) | 1768 × 2208 | `e262898378be530959efa12e25d61e2c73668a5255d7c6fbc232f0c73281e990` |

## 截图

### 未配对界面

#### 三标签导航

![三标签导航](images/host_navigation_initial.png)

### 电话与拨号

#### 未配对电话记录页

![未配对电话记录页](images/host_call_history.png)

#### 独立拨号键盘

![独立拨号键盘](images/host_dialpad.png)

### 短信

#### 短信会话列表

![短信会话列表](images/host_sms_thread_list.png)

### 设置

#### 设置与配对表单

![设置与配对表单](images/host_settings_tab.png)

#### 设置中的短信备份入口

![设置中的短信备份入口](images/host_settings_backup_entry.png)

### 窗口适配

#### 主界面合拢窗口

![主界面合拢窗口](images/folded_ui.png)

#### 主界面展开窗口

![主界面展开窗口](images/unfolded_ui.png)

#### 显示挖孔时的主界面

![显示挖孔时的主界面](images/hole_cutout_enabled.png)

### 短信备份

#### 滚动后可见的备份入口

![滚动后可见的备份入口](images/main-backup-entry-host.png)

#### 短信备份与归档页面

![短信备份与归档页面](images/backup-overview.png)

#### 备份页面横屏

![备份页面横屏](images/backup-rotation-landscape.png)

#### 备份页面竖屏

![备份页面竖屏](images/backup-rotation-portrait.png)

#### 备份页面合拢

![备份页面合拢](images/backup-folded.png)

#### 备份页面展开

![备份页面展开](images/backup-unfolded.png)

#### 挖孔安全区中的备份页面

![挖孔安全区中的备份页面](images/backup-cutout.png)

#### 合成短信归档导入预览

![合成短信归档导入预览](images/backup-import-preview.png)

#### 导入后的归档历史

![导入后的归档历史](images/backup-imported-history.png)

### 配对数据界面

#### 配对状态下的三标签

![配对状态下的三标签](images/paired-fixture/paired_three_tabs.png)

#### 双 SIM 合成通话记录

![双 SIM 合成通话记录](images/paired-fixture/paired_call_history.png)

#### 从通话记录预填号码的拨号页

![从通话记录预填号码的拨号页](images/paired-fixture/paired_dialpad_from_history.png)

#### 配对状态下的独立拨号键盘

![配对状态下的独立拨号键盘](images/paired-fixture/paired_dialpad.png)

#### 三条合成短信会话

![三条合成短信会话](images/paired-fixture/paired_sms_threads.png)

#### 合拢窗口中的短信会话

![合拢窗口中的短信会话](images/paired-fixture/paired_sms_threads_folded.png)

#### 展开窗口中的短信会话

![展开窗口中的短信会话](images/paired-fixture/paired_sms_threads_unfolded.png)

#### 既有短信对话与回复框

![既有短信对话与回复框](images/paired-fixture/paired_sms_conversation.png)

#### 新短信编辑页

![新短信编辑页](images/paired-fixture/paired_new_message.png)

#### 选择 SIM 2 的新短信页

![选择 SIM 2 的新短信页](images/paired-fixture/paired_new_message_sim_b.png)

#### 横屏且键盘显示时的短信草稿

![横屏且键盘显示时的短信草稿](images/paired-fixture/paired_new_message_landscape.png)

#### 合拢窗口中的短信草稿

![合拢窗口中的短信草稿](images/paired-fixture/paired_new_message_folded.png)

#### 展开窗口中的短信草稿

![展开窗口中的短信草稿](images/paired-fixture/paired_new_message_unfolded.png)

#### 配对状态下的设置

![配对状态下的设置](images/paired-fixture/paired_settings.png)

#### 配对设置中的短信备份入口

![配对设置中的短信备份入口](images/paired-fixture/paired_settings_backup.png)

### 合成通话界面

#### 合成出站呼叫准备界面

![合成出站呼叫准备界面](images/paired-fixture/call-synthetic-dialing.png)

#### 合成通话中界面

![合成通话中界面](images/paired-fixture/call-synthetic-active.png)

#### 合成通话键盘界面

![合成通话键盘界面](images/paired-fixture/call-synthetic-keypad.png)

#### 合成来电界面

![合成来电界面](images/paired-fixture/call-synthetic-incoming.png)

## 结果文件校验

| artifact 文件 | SHA-256 |
|---|---|
| `results.json` | `4ca37f4eb93615fea6db164fbf7dc3fba050f718184fecf472124e27cf19ffdd` |
| `screenshot_manifest.json` | `fdcbab4cb90c5630246ab94753b74c947c34961701491f3d3faec01c918578be` |
| `paired-fixture/results.json` | `1d9e3459ec4907717327cff9a5f2f045fea9effae47222a52e8d534dbfecd28b` |
| `paired-fixture/fixture_manifest.json` | `6824f71ca1bf0391a607fada938245cab731184ca7aa8df5278dbd623e2b87fa` |

初始评审材料保留在 `images-initial/`、`initial-evidence.json`、`initial-ui-results.json` 和 `local-checks.json`；它们与本次通过的 KVM 截图分开保存。机器可读运行信息见 [`verified-run.json`](verified-run.json)。
