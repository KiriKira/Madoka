# Android 主机三标签 UI 验证

本报告由通过的 Android 35、7.6 英寸折叠屏 KVM UI smoke artifact 自动生成。截图是 artifact 中原始 PNG 字节的逐字节副本。

## 运行来源

- 仓库：`KiriKira/Madoka`
- 源提交：`7336a6b091c7fe021db64f95739aa5456933a2b3`
- GitHub Actions run：[51313832202](https://github.com/KiriKira/Madoka/actions/runs/51313832202)
- artifact ID：`17656210402`
- artifact digest：`sha256:806f953245bbbc5827c177b0c3414ab13b8e4aa2201d9292f294a8f6b76448f2`
- APK：`app-debug.apk`，SHA-256 `0dad059cc939c2b98286232e432c899bdc9a3c1b924ddb1fa34863fe2b855238`，22651252 字节
- artifact 内未配对 smoke：`pass`（2026-12-23T11:00:11.882637+00:00）
- artifact 内配对 fixture：`pass`（2026-12-23T11:04:17.522659+00:00）
- 报告生成时间：`2026-12-23T11:04:33Z`

## 验证范围

未配对流程覆盖电话记录页、拨号键盘、短信列表、设置与备份入口，以及窗口旋转、折叠、展开和挖孔安全区。配对 fixture 使用离线合成的会话、两张 SIM、三条短信和通话记录；新建短信草稿经历 IME、旋转、折叠和展开。

四张出站准备、通话中、通话键盘和来电截图来自进程内合成 coordinator UI 状态；没有启动 SIP、Telecom、音频或蜂窝通话，未发送或接收短信。配对 fixture 结果要求 `fixture_active_call_ui=pass`。

本报告只验证 Android Emulator 上的界面流程，不代表 Z Fold8 真机、真实 SIM 短信收发、SIP 注册或双向语音已完成设备验收。

## 截图与文件校验

| 页面 | PNG | 尺寸 | 文件 SHA-256 |
|---|---|---:|---|
| 三标签导航 | [`images/host_navigation_initial.png`](images/host_navigation_initial.png) | 1768 × 2208 | `a92bbe46bd70b09da0a485eb6e53d5047e2de5047b73af479eee14bb08e657b2` |
| 未配对电话记录页 | [`images/host_call_history.png`](images/host_call_history.png) | 1768 × 2208 | `13916051525bf2c7ce8019681e3b10d2bc20d9cf344e1865ca7b55bb24690dbc` |
| 独立拨号键盘 | [`images/host_dialpad.png`](images/host_dialpad.png) | 1768 × 2208 | `d7c129b78656cdf16e3ecc59260a4081e3ff9434c8fc1641ac8114b176ad4cb0` |
| 短信会话列表 | [`images/host_sms_thread_list.png`](images/host_sms_thread_list.png) | 1768 × 2208 | `a091178c6e8b742615f8015de68e5f442c857e2de4e299e4886a797dc87bfd2d` |
| 设置与配对表单 | [`images/host_settings_tab.png`](images/host_settings_tab.png) | 1768 × 2208 | `7e0c4225333baedc1c2274ab523f2e53ee31a3b26ad5f401dfa2895579bbb65f` |
| 设置中的短信备份入口 | [`images/host_settings_backup_entry.png`](images/host_settings_backup_entry.png) | 1768 × 2208 | `867ed8f993400f89770cc86bce083e2176dba32eb7cd31542b35285b865be535` |
| 主界面合拢窗口 | [`images/folded_ui.png`](images/folded_ui.png) | 1768 × 2208 | `0fb1042fa425de692b299447bcbdfdd1028c115145f4da46d00484dc61f5b411` |
| 主界面展开窗口 | [`images/unfolded_ui.png`](images/unfolded_ui.png) | 1768 × 2208 | `0fb1042fa425de692b299447bcbdfdd1028c115145f4da46d00484dc61f5b411` |
| 显示挖孔时的主界面 | [`images/hole_cutout_enabled.png`](images/hole_cutout_enabled.png) | 1768 × 2208 | `f2813dd9d81fffc08468a6698af835ddf206794163a5d30f7dd14a07804611c9` |
| 滚动后可见的备份入口 | [`images/main-backup-entry-host.png`](images/main-backup-entry-host.png) | 1768 × 2208 | `29edf938e76a12c1b9fe6d0fd7866df28fca715edd066451ec345c3a72382f70` |
| 短信备份与归档页面 | [`images/backup-overview.png`](images/backup-overview.png) | 1768 × 2208 | `e9b56712e24082dc6acd1db728614532c13e8e9f8ea57784b867dce0ad2f7a9d` |
| 备份页面横屏 | [`images/backup-rotation-landscape.png`](images/backup-rotation-landscape.png) | 2208 × 1768 | `921879ef9992a10259b2684ce99da701fbd464b53d4a00a02680ffcfbaddab7f` |
| 备份页面竖屏 | [`images/backup-rotation-portrait.png`](images/backup-rotation-portrait.png) | 1768 × 2208 | `f43ec6959f7e4e58b68f4dc41351b4607fc796f6a9f173346acbd636dcde9615` |
| 备份页面合拢 | [`images/backup-folded.png`](images/backup-folded.png) | 1768 × 2208 | `5e2c7c219fbaf7756b36de25f2436911f15ee4f7b5d66d3d3c667b88bcde4a70` |
| 备份页面展开 | [`images/backup-unfolded.png`](images/backup-unfolded.png) | 1768 × 2208 | `f43ec6959f7e4e58b68f4dc41351b4607fc796f6a9f173346acbd636dcde9615` |
| 挖孔安全区中的备份页面 | [`images/backup-cutout.png`](images/backup-cutout.png) | 1768 × 2208 | `f43ec6959f7e4e58b68f4dc41351b4607fc796f6a9f173346acbd636dcde9615` |
| 合成短信归档导入预览 | [`images/backup-import-preview.png`](images/backup-import-preview.png) | 1768 × 2208 | `921d78a18abbdcd340a0004d9e89620ab63a9eca2f0cbefcba8d8a07abe2ed11` |
| 导入后的归档历史 | [`images/backup-imported-history.png`](images/backup-imported-history.png) | 1768 × 2208 | `8c51528346f045f3fbdfbeee5a3007742b2a341ddc8cf020ac4241414979032b` |
| 配对状态下的三标签 | [`images/paired-fixture/paired_three_tabs.png`](images/paired-fixture/paired_three_tabs.png) | 1768 × 2208 | `0c29ead7caa936ecd286c0af524790e3d799d5cb45f7a1e12d1ec75d9428fbd6` |
| 双 SIM 合成通话记录 | [`images/paired-fixture/paired_call_history.png`](images/paired-fixture/paired_call_history.png) | 1768 × 2208 | `9ff78937113b66112fbd5b464196e3f5096914cfbf36de403020998c8c3dc7e1` |
| 从通话记录预填号码的拨号页 | [`images/paired-fixture/paired_dialpad_from_history.png`](images/paired-fixture/paired_dialpad_from_history.png) | 1768 × 2208 | `92b2b566d994c6072a968ab48c39333f651d5ba19fbfcbfd7e5084d7555e96e8` |
| 配对状态下的独立拨号键盘 | [`images/paired-fixture/paired_dialpad.png`](images/paired-fixture/paired_dialpad.png) | 1768 × 2208 | `92b2b566d994c6072a968ab48c39333f651d5ba19fbfcbfd7e5084d7555e96e8` |
| 三条合成短信会话 | [`images/paired-fixture/paired_sms_threads.png`](images/paired-fixture/paired_sms_threads.png) | 1768 × 2208 | `cd641b340929398122ceb4d07972f88cad61a30eb508ccc56218b62977e653ce` |
| 合拢窗口中的短信会话 | [`images/paired-fixture/paired_sms_threads_folded.png`](images/paired-fixture/paired_sms_threads_folded.png) | 1768 × 2208 | `eef5025b47d53118325411146c97b43dce37d0bf4c18781c9ccdfdda870c6571` |
| 展开窗口中的短信会话 | [`images/paired-fixture/paired_sms_threads_unfolded.png`](images/paired-fixture/paired_sms_threads_unfolded.png) | 1768 × 2208 | `eef5025b47d53118325411146c97b43dce37d0bf4c18781c9ccdfdda870c6571` |
| 既有短信对话与回复框 | [`images/paired-fixture/paired_sms_conversation.png`](images/paired-fixture/paired_sms_conversation.png) | 1768 × 2208 | `1588a92a2382f5558bcf2d00d81f604648b4f97638de4a3c75f3911b079eae8d` |
| 新短信编辑页 | [`images/paired-fixture/paired_new_message.png`](images/paired-fixture/paired_new_message.png) | 1768 × 2208 | `7162b7d9c2d3fd4415817bf21dbcb6eeef37828562bf4d62a8656bb3e7035447` |
| 选择 SIM 2 的新短信页 | [`images/paired-fixture/paired_new_message_sim_b.png`](images/paired-fixture/paired_new_message_sim_b.png) | 1768 × 2208 | `2e8eaf240c0a0754cda493fa5a57b4cb06b486129075eb3a962dd51a78f79696` |
| 横屏且键盘显示时的短信草稿 | [`images/paired-fixture/paired_new_message_landscape.png`](images/paired-fixture/paired_new_message_landscape.png) | 2208 × 1768 | `98c91b4146f89b4386533629ebe12ce007fc18b9da9f8636af3e083b10533f9f` |
| 合拢窗口中的短信草稿 | [`images/paired-fixture/paired_new_message_folded.png`](images/paired-fixture/paired_new_message_folded.png) | 1768 × 2208 | `13c14f43bf9b6ee503e44479f3d7e31735f03cbbfd4439f1fca0ea4578746f34` |
| 展开窗口中的短信草稿 | [`images/paired-fixture/paired_new_message_unfolded.png`](images/paired-fixture/paired_new_message_unfolded.png) | 1768 × 2208 | `1dff1be885124ab5d900630d59fbd61995a66dfd51a644ab7d462b484045dd2d` |
| 配对状态下的设置 | [`images/paired-fixture/paired_settings.png`](images/paired-fixture/paired_settings.png) | 1768 × 2208 | `0f0bfb62a4223c1d234746592e668bfd46cdd7c52baafd5b9cb4ec4a8e9a834b` |
| 配对设置中的短信备份入口 | [`images/paired-fixture/paired_settings_backup.png`](images/paired-fixture/paired_settings_backup.png) | 1768 × 2208 | `f99d6e8e72ca43b2f6fc89aa87f71f2419e56755d8d4a8f47da300d24e22516a` |
| 合成出站呼叫准备界面 | [`images/paired-fixture/call-synthetic-dialing.png`](images/paired-fixture/call-synthetic-dialing.png) | 1768 × 2208 | `2634fcd0ce58cf7c43a4b5a659eb205e5d65c953119be8e7a3ea3f4272ac1f8b` |
| 合成通话中界面 | [`images/paired-fixture/call-synthetic-active.png`](images/paired-fixture/call-synthetic-active.png) | 1768 × 2208 | `51a6e841db9b923a9290de8da9cfab45bf863da50137f44cdfecc7a78a89bd55` |
| 合成通话键盘界面 | [`images/paired-fixture/call-synthetic-keypad.png`](images/paired-fixture/call-synthetic-keypad.png) | 1768 × 2208 | `51a6e841db9b923a9290de8da9cfab45bf863da50137f44cdfecc7a78a89bd55` |
| 合成来电界面 | [`images/paired-fixture/call-synthetic-incoming.png`](images/paired-fixture/call-synthetic-incoming.png) | 1768 × 2208 | `73bc669052177de0a97bcdeae5cea95d9d7dcc9d1769c258685a213f8cc9015c` |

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
| `results.json` | `736634f2d6fc4cec8043c21a0981a9edebfa5da64b0d7561f49b2e16218e5f07` |
| `screenshot_manifest.json` | `97054a8bc146b4cf82e5e47d255741e82cd037c9d1e17e4b09bf4e1801f4fcd3` |
| `paired-fixture/results.json` | `ae7b10b6dd48a856691f38fe4924845a4b56e15bc8e7d5a66fd3daa3722e3bbb` |
| `paired-fixture/fixture_manifest.json` | `84bd1a577d852b638c5360a249fdee8e0e2a21e920b702116666e9f547aa1379` |

初始评审材料保留在 `images-initial/`、`initial-evidence.json`、`initial-ui-results.json` 和 `local-checks.json`；它们与本次通过的 KVM 截图分开保存。机器可读运行信息见 [`verified-run.json`](verified-run.json)。
