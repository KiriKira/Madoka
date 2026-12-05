# Android 主机三标签 UI 验证

本报告由通过的 Android 35、7.6 英寸折叠屏 KVM UI smoke artifact 自动生成。截图是 artifact 中原始 PNG 字节的逐字节副本。

## 运行来源

- 仓库：`KiriKira/Madoka`
- 源提交：`21843cc491aec9fe949164a0e8ba27f848e6491d`
- GitHub Actions run：[47518592935](https://github.com/KiriKira/Madoka/actions/runs/47518592935)
- artifact ID：`15932547424`
- artifact digest：`sha256:3e2b6cd839a612bea8aa2577c8f16e8cade97f6061ecd3f131bac964e58165fa`
- APK：`app-debug.apk`，SHA-256 `047f1bdecf5980ada1cdf15c3521b3fe432f0b3be5d289d3e7914de977fbf745`，22548896 字节
- artifact 内未配对 smoke：`pass`（2026-12-05T12:23:14.350217+00:00）
- artifact 内配对 fixture：`pass`（2026-12-05T12:27:02.664493+00:00）
- 报告生成时间：`2026-12-05T12:27:21Z`

## 验证范围

未配对流程覆盖电话记录页、拨号键盘、短信列表、设置与备份入口，以及窗口旋转、折叠、展开和挖孔安全区。配对 fixture 使用离线合成的会话、两张 SIM、三条短信和通话记录；新建短信草稿经历 IME、旋转、折叠和展开。

四张出站准备、通话中、通话键盘和来电截图来自进程内合成 coordinator UI 状态；没有启动 SIP、Telecom、音频或蜂窝通话，未发送或接收短信。配对 fixture 结果要求 `fixture_active_call_ui=pass`。

本报告只验证 Android Emulator 上的界面流程，不代表 Z Fold8 真机、真实 SIM 短信收发、SIP 注册或双向语音已完成设备验收。

## 截图与文件校验

| 页面 | PNG | 尺寸 | 文件 SHA-256 |
|---|---|---:|---|
| 三标签导航 | [`images/host_navigation_initial.png`](images/host_navigation_initial.png) | 1768 × 2208 | `8798479d51fbbba6ced8659ba4c45f27350340c11ef3956e7c3bba4f3bdff46e` |
| 未配对电话记录页 | [`images/host_call_history.png`](images/host_call_history.png) | 1768 × 2208 | `b90d4f3887cf7d2d31cece3ea2ecbd6e1296d890dd1c97604cc1a590628086b1` |
| 独立拨号键盘 | [`images/host_dialpad.png`](images/host_dialpad.png) | 1768 × 2208 | `b41c6232ffa8af2959c1240da997d67c8d1cfb94980f9a4c5f1b4d7efde6b12d` |
| 短信会话列表 | [`images/host_sms_thread_list.png`](images/host_sms_thread_list.png) | 1768 × 2208 | `73df21b80c08bfa07017aac041fea62d0ed9d016541027ba25b77f0a3046e1fb` |
| 设置与配对表单 | [`images/host_settings_tab.png`](images/host_settings_tab.png) | 1768 × 2208 | `cef78b3343baea0bf3a9210c1b52b3d3e7f40ffcdce3c00ee7493404708fbb53` |
| 设置中的短信备份入口 | [`images/host_settings_backup_entry.png`](images/host_settings_backup_entry.png) | 1768 × 2208 | `40f3252576d5158fd59820f61588eb6b3514c846e4346c7798bfc59cca05ff4a` |
| 主界面合拢窗口 | [`images/folded_ui.png`](images/folded_ui.png) | 1768 × 2208 | `3e911e59b4be1e68ed28e9dd0c8546ecda589d772dc078cc313610ca1515ec45` |
| 主界面展开窗口 | [`images/unfolded_ui.png`](images/unfolded_ui.png) | 1768 × 2208 | `d3cfc8dedc0b94984f32ccd293900d8bae10521ac7f2b5d8927310882de34895` |
| 显示挖孔时的主界面 | [`images/hole_cutout_enabled.png`](images/hole_cutout_enabled.png) | 1768 × 2208 | `e9e41f3a23aff8f5627b69b1d96b27bcc0056bbf29aca49671f14d89dfcfe772` |
| 滚动后可见的备份入口 | [`images/main-backup-entry-host.png`](images/main-backup-entry-host.png) | 1768 × 2208 | `1e1b2fbc1cfd339dd4978f3ac409caf051758f41d28178bf963dcd8e0d70ab51` |
| 短信备份与归档页面 | [`images/backup-overview.png`](images/backup-overview.png) | 1768 × 2208 | `d7a8e09a5dc6b200c74563cff131f55920ec859d93847bb1da8d4c828f89764a` |
| 备份页面横屏 | [`images/backup-rotation-landscape.png`](images/backup-rotation-landscape.png) | 2208 × 1768 | `9855afc6c36e93cc705231743084f605065ed0aefbe7371008cf4eca564620fa` |
| 备份页面竖屏 | [`images/backup-rotation-portrait.png`](images/backup-rotation-portrait.png) | 1768 × 2208 | `1415dd97d377f8e779421a1f1aa54727d6ea29b3f43f5583c4aecdfa0cb1d3c7` |
| 备份页面合拢 | [`images/backup-folded.png`](images/backup-folded.png) | 1768 × 2208 | `e8161adc2212cbb9c39ee560217d28f7d1046c1af7e042181d4cd69d8a0f9b73` |
| 备份页面展开 | [`images/backup-unfolded.png`](images/backup-unfolded.png) | 1768 × 2208 | `1415dd97d377f8e779421a1f1aa54727d6ea29b3f43f5583c4aecdfa0cb1d3c7` |
| 挖孔安全区中的备份页面 | [`images/backup-cutout.png`](images/backup-cutout.png) | 1768 × 2208 | `1415dd97d377f8e779421a1f1aa54727d6ea29b3f43f5583c4aecdfa0cb1d3c7` |
| 合成短信归档导入预览 | [`images/backup-import-preview.png`](images/backup-import-preview.png) | 1768 × 2208 | `2791f375f224cbbdf8c845ce54ba6e7f1c6e38b8cb528119f3fa11cce098f468` |
| 导入后的归档历史 | [`images/backup-imported-history.png`](images/backup-imported-history.png) | 1768 × 2208 | `8c6c22c4134c1ba6d1ad52603538670d4b03ec4a87e2a43ff88a9e5f71f3e7b5` |
| 配对状态下的三标签 | [`images/paired-fixture/paired_three_tabs.png`](images/paired-fixture/paired_three_tabs.png) | 1768 × 2208 | `afc086c6098cf0b3a753f374ec8fd2ba617cf2a3111225e589133745d2e04954` |
| 双 SIM 合成通话记录 | [`images/paired-fixture/paired_call_history.png`](images/paired-fixture/paired_call_history.png) | 1768 × 2208 | `fa8b4b122146da936ec5ea5cd9962e7cc429e549b99f2ae5f3f6c5200c202eee` |
| 从通话记录预填号码的拨号页 | [`images/paired-fixture/paired_dialpad_from_history.png`](images/paired-fixture/paired_dialpad_from_history.png) | 1768 × 2208 | `7e60d5552c156252a54c902a4758ef0a3a3e7eb42ab61cc75a56dd1bec8bcd74` |
| 配对状态下的独立拨号键盘 | [`images/paired-fixture/paired_dialpad.png`](images/paired-fixture/paired_dialpad.png) | 1768 × 2208 | `7e60d5552c156252a54c902a4758ef0a3a3e7eb42ab61cc75a56dd1bec8bcd74` |
| 三条合成短信会话 | [`images/paired-fixture/paired_sms_threads.png`](images/paired-fixture/paired_sms_threads.png) | 1768 × 2208 | `2e19ebddc0d6ef29d62d98999e12c5802d05393b3a631ab4d321b17534980ddc` |
| 合拢窗口中的短信会话 | [`images/paired-fixture/paired_sms_threads_folded.png`](images/paired-fixture/paired_sms_threads_folded.png) | 1768 × 2208 | `3b8e6bd5a000782fa41f046f64b4f90eec63890e08b5d75fb826b96a85b2828a` |
| 展开窗口中的短信会话 | [`images/paired-fixture/paired_sms_threads_unfolded.png`](images/paired-fixture/paired_sms_threads_unfolded.png) | 1768 × 2208 | `2e19ebddc0d6ef29d62d98999e12c5802d05393b3a631ab4d321b17534980ddc` |
| 既有短信对话与回复框 | [`images/paired-fixture/paired_sms_conversation.png`](images/paired-fixture/paired_sms_conversation.png) | 1768 × 2208 | `580d5c5d478ade4bacae9379b5088fd2cef3ab526ee4f48e13739f0cb6b4c83f` |
| 新短信编辑页 | [`images/paired-fixture/paired_new_message.png`](images/paired-fixture/paired_new_message.png) | 1768 × 2208 | `c6cee6f05debfa3b15bd78a16b83e84113c576468e0b108c6729c753816e4983` |
| 选择 SIM 2 的新短信页 | [`images/paired-fixture/paired_new_message_sim_b.png`](images/paired-fixture/paired_new_message_sim_b.png) | 1768 × 2208 | `937d92b38de76d588d47fa8270ef91e8882399b6c5dbf390113c869ed76de4e7` |
| 横屏且键盘显示时的短信草稿 | [`images/paired-fixture/paired_new_message_landscape.png`](images/paired-fixture/paired_new_message_landscape.png) | 2208 × 1768 | `c55030a987cbabaeec5c62c406dc06c4007fe4b6e8e26d11d27d0d7b6c19b412` |
| 合拢窗口中的短信草稿 | [`images/paired-fixture/paired_new_message_folded.png`](images/paired-fixture/paired_new_message_folded.png) | 1768 × 2208 | `b7c45e3719bf7981f7bdf3774f51f47bc2caaf5047a241d2c0e1354c473d5013` |
| 展开窗口中的短信草稿 | [`images/paired-fixture/paired_new_message_unfolded.png`](images/paired-fixture/paired_new_message_unfolded.png) | 1768 × 2208 | `97fe40bca763defc640a1cfe65c6d7ef32c6e76f56593dae1304ece6dc9dd2bf` |
| 配对状态下的设置 | [`images/paired-fixture/paired_settings.png`](images/paired-fixture/paired_settings.png) | 1768 × 2208 | `b9c7cc0c33b48a1466f7215ca7c31bf5126014221b6bbc90f4ee8f3e6496a812` |
| 配对设置中的短信备份入口 | [`images/paired-fixture/paired_settings_backup.png`](images/paired-fixture/paired_settings_backup.png) | 1768 × 2208 | `111706663f8a7f192d6c113ef41539366d7bdd6f8af1781075e396cc2f0a9fca` |
| 合成出站呼叫准备界面 | [`images/paired-fixture/call-synthetic-dialing.png`](images/paired-fixture/call-synthetic-dialing.png) | 1768 × 2208 | `78efd3437bb58fb15d1bf9f88ccd278d4723f5f83b0b5ed69bab9d8e267890b4` |
| 合成通话中界面 | [`images/paired-fixture/call-synthetic-active.png`](images/paired-fixture/call-synthetic-active.png) | 1768 × 2208 | `b674d5fa9b354725113e29ee9113522beff3c20ca1488588fcf5845d3303d464` |
| 合成通话键盘界面 | [`images/paired-fixture/call-synthetic-keypad.png`](images/paired-fixture/call-synthetic-keypad.png) | 1768 × 2208 | `9687813cfc8de3f5d0813c205b15b3aad2da97f9dd92936ec9d79e4607488968` |
| 合成来电界面 | [`images/paired-fixture/call-synthetic-incoming.png`](images/paired-fixture/call-synthetic-incoming.png) | 1768 × 2208 | `0baefe9a33cd7b51ba1d795a5ec03644c56b4806c86555948decb9b57e3da451` |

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
| `results.json` | `f8218313e35baf9dc1a36d52e21d4b14048938f544fa018ca289be4d31d8d94e` |
| `screenshot_manifest.json` | `1806104abe28175ded24b39dfaf634da7a0b416163411e2c6b5a805036f63e5b` |
| `paired-fixture/results.json` | `c27f2f74f3ee5e683b87ee6231b05609bd402a5a1d2bb53c454741e2b67dcfc6` |
| `paired-fixture/fixture_manifest.json` | `06ed6591119b784074c1ff1384a02daa9ba39fc6d6a3b5cc12f398416a2105ff` |

初始评审材料保留在 `images-initial/`、`initial-evidence.json`、`initial-ui-results.json` 和 `local-checks.json`；它们与本次通过的 KVM 截图分开保存。机器可读运行信息见 [`verified-run.json`](verified-run.json)。
