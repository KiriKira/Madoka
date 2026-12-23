# Android 主机三标签 UI 验证

本报告由通过的 Android 35、7.6 英寸折叠屏 KVM UI smoke artifact 自动生成。截图是 artifact 中原始 PNG 字节的逐字节副本。

## 运行来源

- 仓库：`KiriKira/Madoka`
- 源提交：`860e19542c5a40aa6922d07b717e0c6956ab9bf1`
- GitHub Actions run：[51353929819](https://github.com/KiriKira/Madoka/actions/runs/51353929819)
- artifact ID：`17673467043`
- artifact digest：`sha256:3f1be82b08100f70e4b0fb502709afdf36ae8d6bfd94593f86827952c6f6585a`
- APK：`app-debug.apk`，SHA-256 `161a7dc6066a3b4a74ce3c67b871106589280a85b3ef81eedde783917e75e205`，22667636 字节
- artifact 内未配对 smoke：`pass`（2026-12-23T14:38:10.487974+00:00）
- artifact 内配对 fixture：`pass`（2026-12-23T14:42:11.166682+00:00）
- 报告生成时间：`2026-12-23T14:42:28Z`

## 验证范围

未配对流程覆盖电话记录页、拨号键盘、短信列表、设置与备份入口，以及窗口旋转、折叠、展开和挖孔安全区。配对 fixture 使用离线合成的会话、两张 SIM、三条短信和通话记录；新建短信草稿经历 IME、旋转、折叠和展开。

四张出站准备、通话中、通话键盘和来电截图来自进程内合成 coordinator UI 状态；没有启动 SIP、Telecom、音频或蜂窝通话，未发送或接收短信。配对 fixture 结果要求 `fixture_active_call_ui=pass`。

本报告只验证 Android Emulator 上的界面流程，不代表 Z Fold8 真机、真实 SIM 短信收发、SIP 注册或双向语音已完成设备验收。

## 截图与文件校验

| 页面 | PNG | 尺寸 | 文件 SHA-256 |
|---|---|---:|---|
| 三标签导航 | [`images/host_navigation_initial.png`](images/host_navigation_initial.png) | 1768 × 2208 | `bf0e11f5ea493de36ba6a0f20b286978db553404ef65a343b75e5a1166388e2a` |
| 未配对电话记录页 | [`images/host_call_history.png`](images/host_call_history.png) | 1768 × 2208 | `bc7e7800320a0e14af1b66cf1f573d902dac83ce061f423e56516a3eaef84e4d` |
| 独立拨号键盘 | [`images/host_dialpad.png`](images/host_dialpad.png) | 1768 × 2208 | `aa8701173dd89aac2b63f9b3b76f583a2c356de8ab2b257c032f93cf3dc6d8ca` |
| 短信会话列表 | [`images/host_sms_thread_list.png`](images/host_sms_thread_list.png) | 1768 × 2208 | `09326828ad9b73f5b514d8237ba5c7d990d292865ad836ba824ae22a333bd90f` |
| 设置与配对表单 | [`images/host_settings_tab.png`](images/host_settings_tab.png) | 1768 × 2208 | `a607356e4ccac92d1030c86823c49d5783d965a4b8e5773f5fbf76cbd5b4377b` |
| 设置中的短信备份入口 | [`images/host_settings_backup_entry.png`](images/host_settings_backup_entry.png) | 1768 × 2208 | `e5a5a0c793b5fc252c679f1b3e6ef14cedcbe42f10ce71a56b99598bc1a1583a` |
| 主界面合拢窗口 | [`images/folded_ui.png`](images/folded_ui.png) | 1768 × 2208 | `69c9d70813833bfce1c4ea5decb30c2b25cca60c4b72b6b93f678725fd11b375` |
| 主界面展开窗口 | [`images/unfolded_ui.png`](images/unfolded_ui.png) | 1768 × 2208 | `ba3936a2cd9049700cb4936259c3dedd677cea310dc8559cf035f8c0b6a39a62` |
| 显示挖孔时的主界面 | [`images/hole_cutout_enabled.png`](images/hole_cutout_enabled.png) | 1768 × 2208 | `69c4a66d132431d308f50407654739a6188d4056e3c81e84f9e01703cb2628ff` |
| 滚动后可见的备份入口 | [`images/main-backup-entry-host.png`](images/main-backup-entry-host.png) | 1768 × 2208 | `a053ad697135983cf033ea966d794fdfc9bde88b9addb7f0126a59c219b02f63` |
| 短信备份与归档页面 | [`images/backup-overview.png`](images/backup-overview.png) | 1768 × 2208 | `7abfcbde0ce2b6fc29364337d1c1456c7364a7f33b41edf43dc0a7b042915539` |
| 备份页面横屏 | [`images/backup-rotation-landscape.png`](images/backup-rotation-landscape.png) | 2208 × 1768 | `8e392a41fd212fd47b73948e694d7375fc10f82c3576d5fb8e83ad5cced1144a` |
| 备份页面竖屏 | [`images/backup-rotation-portrait.png`](images/backup-rotation-portrait.png) | 1768 × 2208 | `6b9a14d46364cd5de1a97e6eec1bd6a280ff474800160061734d8eacb23c37b8` |
| 备份页面合拢 | [`images/backup-folded.png`](images/backup-folded.png) | 1768 × 2208 | `1cf75ef5534b2c41de6ef22ba4392a952f4cfe8ad8248145c9ddf6e91b1b18c3` |
| 备份页面展开 | [`images/backup-unfolded.png`](images/backup-unfolded.png) | 1768 × 2208 | `6b9a14d46364cd5de1a97e6eec1bd6a280ff474800160061734d8eacb23c37b8` |
| 挖孔安全区中的备份页面 | [`images/backup-cutout.png`](images/backup-cutout.png) | 1768 × 2208 | `6b9a14d46364cd5de1a97e6eec1bd6a280ff474800160061734d8eacb23c37b8` |
| 合成短信归档导入预览 | [`images/backup-import-preview.png`](images/backup-import-preview.png) | 1768 × 2208 | `bdfad130b5317f2c2635517aa11d901e346700229c315a2209b6ad59cbed1a33` |
| 导入后的归档历史 | [`images/backup-imported-history.png`](images/backup-imported-history.png) | 1768 × 2208 | `014348a5957df4c433862651a04b1b4361f131e2c9680730ee5850cbc63531bc` |
| 配对状态下的三标签 | [`images/paired-fixture/paired_three_tabs.png`](images/paired-fixture/paired_three_tabs.png) | 1768 × 2208 | `d169c8695ac61d8e1de8255defcb3ddc0242f0f012ac180dbc3e13649a5f64ec` |
| 双 SIM 合成通话记录 | [`images/paired-fixture/paired_call_history.png`](images/paired-fixture/paired_call_history.png) | 1768 × 2208 | `d57a1eb585f89e1350eed00492e785a5f331ef9058eeed73e0c4dfc19bb4428c` |
| 从通话记录预填号码的拨号页 | [`images/paired-fixture/paired_dialpad_from_history.png`](images/paired-fixture/paired_dialpad_from_history.png) | 1768 × 2208 | `9f781cce1a3240b7600991be9a3eb3a7851fa1b13e2f1734e17cbd64fac5477f` |
| 配对状态下的独立拨号键盘 | [`images/paired-fixture/paired_dialpad.png`](images/paired-fixture/paired_dialpad.png) | 1768 × 2208 | `9f781cce1a3240b7600991be9a3eb3a7851fa1b13e2f1734e17cbd64fac5477f` |
| 三条合成短信会话 | [`images/paired-fixture/paired_sms_threads.png`](images/paired-fixture/paired_sms_threads.png) | 1768 × 2208 | `e08ee26cb9d0f5325a11bc7b485dc22b3dc0b60a6efc8c3e66c7cd65fb4e994e` |
| 合拢窗口中的短信会话 | [`images/paired-fixture/paired_sms_threads_folded.png`](images/paired-fixture/paired_sms_threads_folded.png) | 1768 × 2208 | `e08ee26cb9d0f5325a11bc7b485dc22b3dc0b60a6efc8c3e66c7cd65fb4e994e` |
| 展开窗口中的短信会话 | [`images/paired-fixture/paired_sms_threads_unfolded.png`](images/paired-fixture/paired_sms_threads_unfolded.png) | 1768 × 2208 | `e08ee26cb9d0f5325a11bc7b485dc22b3dc0b60a6efc8c3e66c7cd65fb4e994e` |
| 既有短信对话与回复框 | [`images/paired-fixture/paired_sms_conversation.png`](images/paired-fixture/paired_sms_conversation.png) | 1768 × 2208 | `3088fa1286e12cb7c5e4b42cb9be7fd1a4013b0daccee4b7be7b9db3835ae1bc` |
| 新短信编辑页 | [`images/paired-fixture/paired_new_message.png`](images/paired-fixture/paired_new_message.png) | 1768 × 2208 | `1a9aafb8e6a6679466acca3664d9027e90c03c43e03884ff57774e1929e5070e` |
| 选择 SIM 2 的新短信页 | [`images/paired-fixture/paired_new_message_sim_b.png`](images/paired-fixture/paired_new_message_sim_b.png) | 1768 × 2208 | `e38f91b3c7e9be8f8059e2b04c8a2da06c02d06561324c97e4aee2880a60ccd7` |
| 横屏且键盘显示时的短信草稿 | [`images/paired-fixture/paired_new_message_landscape.png`](images/paired-fixture/paired_new_message_landscape.png) | 2208 × 1768 | `80f6a44d3db98cd69e189d8e93f6467c0d184834580041314344e3fb9edad75c` |
| 合拢窗口中的短信草稿 | [`images/paired-fixture/paired_new_message_folded.png`](images/paired-fixture/paired_new_message_folded.png) | 1768 × 2208 | `342162d848afef24a7a6b4262d3fb783c77d0323e33f7279c7c02318971d3e85` |
| 展开窗口中的短信草稿 | [`images/paired-fixture/paired_new_message_unfolded.png`](images/paired-fixture/paired_new_message_unfolded.png) | 1768 × 2208 | `d340775894838ee7c7afef0529ff2b65aec4d150eacc60a582bbdce7ebed12d3` |
| 配对状态下的设置 | [`images/paired-fixture/paired_settings.png`](images/paired-fixture/paired_settings.png) | 1768 × 2208 | `d99ff92c4e227b3862f3c174c6f778af3598eac215cf068f0fd424357d75aa92` |
| 配对设置中的短信备份入口 | [`images/paired-fixture/paired_settings_backup.png`](images/paired-fixture/paired_settings_backup.png) | 1768 × 2208 | `743e71dc4a2ee61a59904ae7d039fc2bbac6911bbe3c29132c8e9a60e1a1486b` |
| 合成出站呼叫准备界面 | [`images/paired-fixture/call-synthetic-dialing.png`](images/paired-fixture/call-synthetic-dialing.png) | 1768 × 2208 | `99d32a6fffeed67170d65ea1e4864d14e9e43ae62fa67a481d2817f2d63b2f97` |
| 合成通话中界面 | [`images/paired-fixture/call-synthetic-active.png`](images/paired-fixture/call-synthetic-active.png) | 1768 × 2208 | `acf995f93e9b529222e1f62898227136257518774f5b0c00144fe118e27f1746` |
| 合成通话键盘界面 | [`images/paired-fixture/call-synthetic-keypad.png`](images/paired-fixture/call-synthetic-keypad.png) | 1768 × 2208 | `acf995f93e9b529222e1f62898227136257518774f5b0c00144fe118e27f1746` |
| 合成来电界面 | [`images/paired-fixture/call-synthetic-incoming.png`](images/paired-fixture/call-synthetic-incoming.png) | 1768 × 2208 | `b29e96dcc28c17c18432098a0df4c2389132190e46ba8f7f7f3adeff1a4e6942` |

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
| `results.json` | `3ef0892497c7188f29d1fd67a2fc67d9a7107aa060bd177a81a715595e7c5adf` |
| `screenshot_manifest.json` | `dcc4b3f2c871b1aafffdf2f67988a515f0482f73aa1b429fd06644881b3ca6ec` |
| `paired-fixture/results.json` | `117ffc5fe8411597add020681053e7a4e4d74d641380c7f827dbba1acf36058c` |
| `paired-fixture/fixture_manifest.json` | `11101005c901c5c641fa74075895ff299ca3d3418f221dd11d321dd8153174db` |

初始评审材料保留在 `images-initial/`、`initial-evidence.json`、`initial-ui-results.json` 和 `local-checks.json`；它们与本次通过的 KVM 截图分开保存。机器可读运行信息见 [`verified-run.json`](verified-run.json)。
