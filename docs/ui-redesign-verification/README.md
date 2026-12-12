# Android 主机三标签 UI 验证

本报告由通过的 Android 35、7.6 英寸折叠屏 KVM UI smoke artifact 自动生成。截图是 artifact 中原始 PNG 字节的逐字节副本。

## 运行来源

- 仓库：`KiriKira/Madoka`
- 源提交：`22824e705967f68e6eece1e7263ffdd548c9e334`
- GitHub Actions run：[48938721787](https://github.com/KiriKira/Madoka/actions/runs/48938721787)
- artifact ID：`16601688218`
- artifact digest：`sha256:050848fba61c6bd9bf888b5e412b51693699951ef39f9ec76f4006d8ab98dec1`
- APK：`app-debug.apk`，SHA-256 `03e414afabff371396fed6977accd923e8e093f25f064bffc38284ba4c8041b8`，22581664 字节
- artifact 内未配对 smoke：`pass`（2026-12-12T06:03:16.064780+00:00）
- artifact 内配对 fixture：`pass`（2026-12-12T06:07:09.549211+00:00）
- 报告生成时间：`2026-12-12T06:07:28Z`

## 验证范围

未配对流程覆盖电话记录页、拨号键盘、短信列表、设置与备份入口，以及窗口旋转、折叠、展开和挖孔安全区。配对 fixture 使用离线合成的会话、两张 SIM、三条短信和通话记录；新建短信草稿经历 IME、旋转、折叠和展开。

四张出站准备、通话中、通话键盘和来电截图来自进程内合成 coordinator UI 状态；没有启动 SIP、Telecom、音频或蜂窝通话，未发送或接收短信。配对 fixture 结果要求 `fixture_active_call_ui=pass`。

本报告只验证 Android Emulator 上的界面流程，不代表 Z Fold8 真机、真实 SIM 短信收发、SIP 注册或双向语音已完成设备验收。

## 截图与文件校验

| 页面 | PNG | 尺寸 | 文件 SHA-256 |
|---|---|---:|---|
| 三标签导航 | [`images/host_navigation_initial.png`](images/host_navigation_initial.png) | 1768 × 2208 | `f431b6a872e1758ed3f2f9e8a72516d553793c677f29660c7378ed7576d764b0` |
| 未配对电话记录页 | [`images/host_call_history.png`](images/host_call_history.png) | 1768 × 2208 | `3edd68e7c01fcb4f73799c2995a453c5829105c901aeba501838eeaa99c8a049` |
| 独立拨号键盘 | [`images/host_dialpad.png`](images/host_dialpad.png) | 1768 × 2208 | `2430d6f277a7fd31681d13fba85fa462256adcd03c8d2f6abff41fbecb910feb` |
| 短信会话列表 | [`images/host_sms_thread_list.png`](images/host_sms_thread_list.png) | 1768 × 2208 | `150c48b55bb73b6f65bc34faf18ad6ff9ff517d81511969bb2fec981c09a940f` |
| 设置与配对表单 | [`images/host_settings_tab.png`](images/host_settings_tab.png) | 1768 × 2208 | `d7e63a1e3af2335b3cfe7f7654f935ecb54369b1d536b5624f63a9e393fb6076` |
| 设置中的短信备份入口 | [`images/host_settings_backup_entry.png`](images/host_settings_backup_entry.png) | 1768 × 2208 | `07add5bf211d87102e62d338bde18339ee3f0db722c250f5ff8ed71369c6ef09` |
| 主界面合拢窗口 | [`images/folded_ui.png`](images/folded_ui.png) | 1768 × 2208 | `00ef8570ac4163748b34de14184771ca73672ed1e5ae5114e7d23872bf75108d` |
| 主界面展开窗口 | [`images/unfolded_ui.png`](images/unfolded_ui.png) | 1768 × 2208 | `1f4864de8c494328ecb721e31d86e1ae6ef13099bd72426313a377f501ef2b98` |
| 显示挖孔时的主界面 | [`images/hole_cutout_enabled.png`](images/hole_cutout_enabled.png) | 1768 × 2208 | `21eed239df08f9277d94908582bba3f9a8d21dfff4b442a41bb280a8eff582b3` |
| 滚动后可见的备份入口 | [`images/main-backup-entry-host.png`](images/main-backup-entry-host.png) | 1768 × 2208 | `1242176765dc61918599a26de9a24633873cb1165e726044a61747ae22c396f5` |
| 短信备份与归档页面 | [`images/backup-overview.png`](images/backup-overview.png) | 1768 × 2208 | `179c8b8e9109f1062217d58e651f923fdac2d44f5bd06174499c8338d3a4320f` |
| 备份页面横屏 | [`images/backup-rotation-landscape.png`](images/backup-rotation-landscape.png) | 2208 × 1768 | `cd0613033a6b55c08488ca8669d6a01b9b523c94518f77acd6c0e714cc89a037` |
| 备份页面竖屏 | [`images/backup-rotation-portrait.png`](images/backup-rotation-portrait.png) | 1768 × 2208 | `44b3e07652c2d0b2b87f53c9eae44c7583ee4f55522c0fdd631e531e7eb4bfd1` |
| 备份页面合拢 | [`images/backup-folded.png`](images/backup-folded.png) | 1768 × 2208 | `345463ea4d17df4a9aa586a9556530d1a4eb2bcae2467671b4457e8abfac2117` |
| 备份页面展开 | [`images/backup-unfolded.png`](images/backup-unfolded.png) | 1768 × 2208 | `44b3e07652c2d0b2b87f53c9eae44c7583ee4f55522c0fdd631e531e7eb4bfd1` |
| 挖孔安全区中的备份页面 | [`images/backup-cutout.png`](images/backup-cutout.png) | 1768 × 2208 | `44b3e07652c2d0b2b87f53c9eae44c7583ee4f55522c0fdd631e531e7eb4bfd1` |
| 合成短信归档导入预览 | [`images/backup-import-preview.png`](images/backup-import-preview.png) | 1768 × 2208 | `37b6150a9d02eac1c3b1f72489635589aa32c289bb3d494e9aa79af3255f5665` |
| 导入后的归档历史 | [`images/backup-imported-history.png`](images/backup-imported-history.png) | 1768 × 2208 | `bf9271d0d3fd344a5fd9bd138145696e62c168208ebca96817f2f8f6f078c15e` |
| 配对状态下的三标签 | [`images/paired-fixture/paired_three_tabs.png`](images/paired-fixture/paired_three_tabs.png) | 1768 × 2208 | `fdfd6bb6ea18c798fe37b391d7f6296906779cd6e54a8f41b6204d6950b4e2e9` |
| 双 SIM 合成通话记录 | [`images/paired-fixture/paired_call_history.png`](images/paired-fixture/paired_call_history.png) | 1768 × 2208 | `01d36615b2bbda2d57f4e74202390090cef713a0a8cd83455c45eab684ceff62` |
| 从通话记录预填号码的拨号页 | [`images/paired-fixture/paired_dialpad_from_history.png`](images/paired-fixture/paired_dialpad_from_history.png) | 1768 × 2208 | `fff08faa1d2636df4233c3ab68b94e53c1d5fc390a833a9396d12c7afa9130cf` |
| 配对状态下的独立拨号键盘 | [`images/paired-fixture/paired_dialpad.png`](images/paired-fixture/paired_dialpad.png) | 1768 × 2208 | `fff08faa1d2636df4233c3ab68b94e53c1d5fc390a833a9396d12c7afa9130cf` |
| 三条合成短信会话 | [`images/paired-fixture/paired_sms_threads.png`](images/paired-fixture/paired_sms_threads.png) | 1768 × 2208 | `bb4a2559f6a38b6a04e83e7d63efe6e1dc8af09a6ef7ea7b87c9a6a3ae6c3e0c` |
| 合拢窗口中的短信会话 | [`images/paired-fixture/paired_sms_threads_folded.png`](images/paired-fixture/paired_sms_threads_folded.png) | 1768 × 2208 | `0bea586f5fd367a075880cdccffa522d496a79f06637af414f8608f7e0f57406` |
| 展开窗口中的短信会话 | [`images/paired-fixture/paired_sms_threads_unfolded.png`](images/paired-fixture/paired_sms_threads_unfolded.png) | 1768 × 2208 | `bb4a2559f6a38b6a04e83e7d63efe6e1dc8af09a6ef7ea7b87c9a6a3ae6c3e0c` |
| 既有短信对话与回复框 | [`images/paired-fixture/paired_sms_conversation.png`](images/paired-fixture/paired_sms_conversation.png) | 1768 × 2208 | `f0dc21fbc99e9ee27fcba005d6f4b7ee67e7e627268f79095ebd65fa7049a6f9` |
| 新短信编辑页 | [`images/paired-fixture/paired_new_message.png`](images/paired-fixture/paired_new_message.png) | 1768 × 2208 | `e17a06486eb592ff8253f0dbe7e10b4eb920426c3493fddbd26839f4f1e96280` |
| 选择 SIM 2 的新短信页 | [`images/paired-fixture/paired_new_message_sim_b.png`](images/paired-fixture/paired_new_message_sim_b.png) | 1768 × 2208 | `21582b8f981367c90f9feb9d18b148662df2d6f539dad83cef7c41cc86ff7105` |
| 横屏且键盘显示时的短信草稿 | [`images/paired-fixture/paired_new_message_landscape.png`](images/paired-fixture/paired_new_message_landscape.png) | 2208 × 1768 | `a97fce55ff59d053d301996f64f09b0b70d027711d0d61d37864ec3e9d1c611f` |
| 合拢窗口中的短信草稿 | [`images/paired-fixture/paired_new_message_folded.png`](images/paired-fixture/paired_new_message_folded.png) | 1768 × 2208 | `e0b51bb81cf4da3b0dcdce1865cd079c2af8cb53ecaaaa74ed84e72cafd8b37f` |
| 展开窗口中的短信草稿 | [`images/paired-fixture/paired_new_message_unfolded.png`](images/paired-fixture/paired_new_message_unfolded.png) | 1768 × 2208 | `a31c0f98d74b9e21bcf22f0c7efd66fe8ba5655726826b4b3dd592e0afc75167` |
| 配对状态下的设置 | [`images/paired-fixture/paired_settings.png`](images/paired-fixture/paired_settings.png) | 1768 × 2208 | `ac6f73b67b1798885adf83b9d09b52366f2a71e6e073abee3e35d89799f3d259` |
| 配对设置中的短信备份入口 | [`images/paired-fixture/paired_settings_backup.png`](images/paired-fixture/paired_settings_backup.png) | 1768 × 2208 | `0278cd5d73d3a59d083a4b55bed683a721aa6d1e8da008c4359afb9b34c44918` |
| 合成出站呼叫准备界面 | [`images/paired-fixture/call-synthetic-dialing.png`](images/paired-fixture/call-synthetic-dialing.png) | 1768 × 2208 | `55831b5dd5524220e97d597f28d689a92e32ee38645fc4b518936eb8dd4b9f30` |
| 合成通话中界面 | [`images/paired-fixture/call-synthetic-active.png`](images/paired-fixture/call-synthetic-active.png) | 1768 × 2208 | `5556aa57159b408ee178285fd79f915c1c58a4d32ce19cd57150a191f3df099f` |
| 合成通话键盘界面 | [`images/paired-fixture/call-synthetic-keypad.png`](images/paired-fixture/call-synthetic-keypad.png) | 1768 × 2208 | `2b31fa0ab381a09426006fa6d605cba7efaad323ea904813d80bcc0a50a6ca71` |
| 合成来电界面 | [`images/paired-fixture/call-synthetic-incoming.png`](images/paired-fixture/call-synthetic-incoming.png) | 1768 × 2208 | `a896091f08cab43c0fa1ba0807642714db5cb7da8b1221b019c558d0805249e3` |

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
| `results.json` | `477ef7e5d1b621b1c4220ebba6b356ecbd4b370a21568ba2d7b0c5a5dc89e7be` |
| `screenshot_manifest.json` | `5bafedb595c45c3b326c30ee24600b91bbdc80c4bff9ed29be9bf4fa9d0b9f81` |
| `paired-fixture/results.json` | `cb19feb45f26a3109e5bf7e1031ab998c7cfa4a62edeafe81f4401b4860655f8` |
| `paired-fixture/fixture_manifest.json` | `56a009007b3f747f6613f1adc78e94a4e71182d5f2f8ed507158a34ffeaf5c87` |

初始评审材料保留在 `images-initial/`、`initial-evidence.json`、`initial-ui-results.json` 和 `local-checks.json`；它们与本次通过的 KVM 截图分开保存。机器可读运行信息见 [`verified-run.json`](verified-run.json)。
