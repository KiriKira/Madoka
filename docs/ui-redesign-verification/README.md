# Android 主机三标签 UI 验证

本报告由通过的 Android 35、7.6 英寸折叠屏 KVM UI smoke artifact 自动生成。截图是 artifact 中原始 PNG 字节的逐字节副本。

## 运行来源

- 仓库：`KiriKira/Madoka`
- 源提交：`d786676603d4476c3a32f596bae4f14f6d9c8e13`
- GitHub Actions run：[48940708874](https://github.com/KiriKira/Madoka/actions/runs/48940708874)
- artifact ID：`16603260782`
- artifact digest：`sha256:c694f2b0210ea93a3e8458f5a9558897bcdb7bb46a39395946e692ad812c2248`
- APK：`app-debug.apk`，SHA-256 `577f3ad82fc712e73a9ac400325a8dcd6262ac9e87b1ff34a64cc7ef14e40200`，22581664 字节
- artifact 内未配对 smoke：`pass`（2026-12-12T06:25:55.039533+00:00）
- artifact 内配对 fixture：`pass`（2026-12-12T06:29:56.267436+00:00）
- 报告生成时间：`2026-12-12T06:30:15Z`

## 验证范围

未配对流程覆盖电话记录页、拨号键盘、短信列表、设置与备份入口，以及窗口旋转、折叠、展开和挖孔安全区。配对 fixture 使用离线合成的会话、两张 SIM、三条短信和通话记录；新建短信草稿经历 IME、旋转、折叠和展开。

四张出站准备、通话中、通话键盘和来电截图来自进程内合成 coordinator UI 状态；没有启动 SIP、Telecom、音频或蜂窝通话，未发送或接收短信。配对 fixture 结果要求 `fixture_active_call_ui=pass`。

本报告只验证 Android Emulator 上的界面流程，不代表 Z Fold8 真机、真实 SIM 短信收发、SIP 注册或双向语音已完成设备验收。

## 截图与文件校验

| 页面 | PNG | 尺寸 | 文件 SHA-256 |
|---|---|---:|---|
| 三标签导航 | [`images/host_navigation_initial.png`](images/host_navigation_initial.png) | 1768 × 2208 | `38d1755f2ee6a77f714fa1f2c1ae4376e06f729bb58c2548711970d1c1750cfa` |
| 未配对电话记录页 | [`images/host_call_history.png`](images/host_call_history.png) | 1768 × 2208 | `a76458c4354820d681f7288b6142c1d55ef3e83e8c921912ce2184bb893cc18b` |
| 独立拨号键盘 | [`images/host_dialpad.png`](images/host_dialpad.png) | 1768 × 2208 | `273af1a21db38f7f11bf38740fde0ecf60008db21a202c651693643530910b83` |
| 短信会话列表 | [`images/host_sms_thread_list.png`](images/host_sms_thread_list.png) | 1768 × 2208 | `5b62464a5539984f4a7ac0d248cde2ed771643b0b3aa2c9c561e14ea7e310080` |
| 设置与配对表单 | [`images/host_settings_tab.png`](images/host_settings_tab.png) | 1768 × 2208 | `7bd6d7fe5f0b5c5860a15f6be3128e608f09a381247e3c77844f6827fdd3d276` |
| 设置中的短信备份入口 | [`images/host_settings_backup_entry.png`](images/host_settings_backup_entry.png) | 1768 × 2208 | `bbeb284fef5402c88db198388e586faf2abb98dbcf6fe0dfa64e7eac87070ff4` |
| 主界面合拢窗口 | [`images/folded_ui.png`](images/folded_ui.png) | 1768 × 2208 | `55e8e2f06bdd6376e8b6a36c540bbe036c04ea4e01dd1ab118c87ac869a351d0` |
| 主界面展开窗口 | [`images/unfolded_ui.png`](images/unfolded_ui.png) | 1768 × 2208 | `d763a9d37554dfa0bcc67ed29f25cb2c413a67de8f6b5ccb4eb2ffc079f975c6` |
| 显示挖孔时的主界面 | [`images/hole_cutout_enabled.png`](images/hole_cutout_enabled.png) | 1768 × 2208 | `d989bbfbec63f9316260c858b0a4fe680cd3a4d91945972933a850012d622ddc` |
| 滚动后可见的备份入口 | [`images/main-backup-entry-host.png`](images/main-backup-entry-host.png) | 1768 × 2208 | `50c38d27e2526362ceead98626bbb19dc56759fcfdff94a20af63422bdad53d6` |
| 短信备份与归档页面 | [`images/backup-overview.png`](images/backup-overview.png) | 1768 × 2208 | `8e5ba144187cc923f5f8a31345f09d4de11698d68c309243887db8a7eb17866e` |
| 备份页面横屏 | [`images/backup-rotation-landscape.png`](images/backup-rotation-landscape.png) | 2208 × 1768 | `c99312420c85d67b672242eadb86dade61abd2041e8a5cca92cb42add59dfb6e` |
| 备份页面竖屏 | [`images/backup-rotation-portrait.png`](images/backup-rotation-portrait.png) | 1768 × 2208 | `8b03f11f19a1693dc0012f0c1854b05b93c4937fe4485151a8afcef69df779b8` |
| 备份页面合拢 | [`images/backup-folded.png`](images/backup-folded.png) | 1768 × 2208 | `a516a68cd760861d06227293220b71ea9c828b132ef8dac84c2d806e5bc51af9` |
| 备份页面展开 | [`images/backup-unfolded.png`](images/backup-unfolded.png) | 1768 × 2208 | `8b03f11f19a1693dc0012f0c1854b05b93c4937fe4485151a8afcef69df779b8` |
| 挖孔安全区中的备份页面 | [`images/backup-cutout.png`](images/backup-cutout.png) | 1768 × 2208 | `8b03f11f19a1693dc0012f0c1854b05b93c4937fe4485151a8afcef69df779b8` |
| 合成短信归档导入预览 | [`images/backup-import-preview.png`](images/backup-import-preview.png) | 1768 × 2208 | `3f5727da813b376be6468c41e94ded1dcbde431c56b6b16859eecf4695d96879` |
| 导入后的归档历史 | [`images/backup-imported-history.png`](images/backup-imported-history.png) | 1768 × 2208 | `ab9855af906f1cc32ad084d13cddc4a1dd61b5070e82f4523b8c942e91297786` |
| 配对状态下的三标签 | [`images/paired-fixture/paired_three_tabs.png`](images/paired-fixture/paired_three_tabs.png) | 1768 × 2208 | `db55e21a183a6a2dd9ae24d8fbd68769f9ff58b7f0402d1813e1ab1a2faa9c06` |
| 双 SIM 合成通话记录 | [`images/paired-fixture/paired_call_history.png`](images/paired-fixture/paired_call_history.png) | 1768 × 2208 | `780115c7c1fbd0f91a76ce20d9d4e43d0f2988d9e76cfbbd41b8b5a7b81145d2` |
| 从通话记录预填号码的拨号页 | [`images/paired-fixture/paired_dialpad_from_history.png`](images/paired-fixture/paired_dialpad_from_history.png) | 1768 × 2208 | `5aa93f80429d000a66e90eac4dcd14b291b831afe6a7f085dee5301482d87806` |
| 配对状态下的独立拨号键盘 | [`images/paired-fixture/paired_dialpad.png`](images/paired-fixture/paired_dialpad.png) | 1768 × 2208 | `5aa93f80429d000a66e90eac4dcd14b291b831afe6a7f085dee5301482d87806` |
| 三条合成短信会话 | [`images/paired-fixture/paired_sms_threads.png`](images/paired-fixture/paired_sms_threads.png) | 1768 × 2208 | `b420e30506936a74669f84729188fe8a9a49809cd22816cd90a7d8453d7e6d0d` |
| 合拢窗口中的短信会话 | [`images/paired-fixture/paired_sms_threads_folded.png`](images/paired-fixture/paired_sms_threads_folded.png) | 1768 × 2208 | `fd7378cd1d82dd1497aa5b5518c41607e059e9d699d7915665a613c517f21867` |
| 展开窗口中的短信会话 | [`images/paired-fixture/paired_sms_threads_unfolded.png`](images/paired-fixture/paired_sms_threads_unfolded.png) | 1768 × 2208 | `af533736bbf546bfdbd3eeb061a3f494eec6f8c281a53a77fde8f02e05968bfc` |
| 既有短信对话与回复框 | [`images/paired-fixture/paired_sms_conversation.png`](images/paired-fixture/paired_sms_conversation.png) | 1768 × 2208 | `eea0d5226c239349df4930d72805e2954de2e5780ba3bcdeb528612c89caa0cc` |
| 新短信编辑页 | [`images/paired-fixture/paired_new_message.png`](images/paired-fixture/paired_new_message.png) | 1768 × 2208 | `561d2b66accff0a95935a1973883cc36fd2fff0b08fa02db834e5bd4f3155141` |
| 选择 SIM 2 的新短信页 | [`images/paired-fixture/paired_new_message_sim_b.png`](images/paired-fixture/paired_new_message_sim_b.png) | 1768 × 2208 | `d12abcd55b377ef5272c1f53ff31df0fb89f6c0ee76a3e9bb934f8aaf3a353f7` |
| 横屏且键盘显示时的短信草稿 | [`images/paired-fixture/paired_new_message_landscape.png`](images/paired-fixture/paired_new_message_landscape.png) | 2208 × 1768 | `c8275b9c7ec7b7f6153672f27be87ec2e31074118e6e3d8a539e20da747aba1a` |
| 合拢窗口中的短信草稿 | [`images/paired-fixture/paired_new_message_folded.png`](images/paired-fixture/paired_new_message_folded.png) | 1768 × 2208 | `acd470b6a2bdc408f9db7c2573ea3bdf209b42ebf72fc052aa3dbee3ec3995e1` |
| 展开窗口中的短信草稿 | [`images/paired-fixture/paired_new_message_unfolded.png`](images/paired-fixture/paired_new_message_unfolded.png) | 1768 × 2208 | `7862e57242a38337c8e1549b3478db312c355d16524f6b4eec6a5e8f47a5b87f` |
| 配对状态下的设置 | [`images/paired-fixture/paired_settings.png`](images/paired-fixture/paired_settings.png) | 1768 × 2208 | `0a85c725906887abe8afc1a47876c9b4615acf1a28951ba3dfabcfd16038a259` |
| 配对设置中的短信备份入口 | [`images/paired-fixture/paired_settings_backup.png`](images/paired-fixture/paired_settings_backup.png) | 1768 × 2208 | `177fdff058a66365fcc21f67c671a257c1224da005bc290b8a87cd1ef6a59c81` |
| 合成出站呼叫准备界面 | [`images/paired-fixture/call-synthetic-dialing.png`](images/paired-fixture/call-synthetic-dialing.png) | 1768 × 2208 | `9aca6984dc30a8e4bd1baffdce080f57fdd8bb23b582c501883c64bcd01610d5` |
| 合成通话中界面 | [`images/paired-fixture/call-synthetic-active.png`](images/paired-fixture/call-synthetic-active.png) | 1768 × 2208 | `45cc13f8f4cc5d8bc894786b426cefcda4f54605f41e996f1debf75b284ebdea` |
| 合成通话键盘界面 | [`images/paired-fixture/call-synthetic-keypad.png`](images/paired-fixture/call-synthetic-keypad.png) | 1768 × 2208 | `b9af919a589f059861790d8feead39c70bfc2bd9e5837ad0288c59bf2fde971c` |
| 合成来电界面 | [`images/paired-fixture/call-synthetic-incoming.png`](images/paired-fixture/call-synthetic-incoming.png) | 1768 × 2208 | `6387c16f66f6394827973c03a90a4b3e82aa78ba2228fafaa767d0128396a184` |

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
| `results.json` | `f20622eabeaf0164256d709c8bd8f39e441d55d923024c9fa66cfd0d531b5289` |
| `screenshot_manifest.json` | `8c3a50ada9831b64f6e27cbf1714c5324b91ed3b0da0414cbd52fff3f974a5c8` |
| `paired-fixture/results.json` | `914aae4e7a4c9ab68a330c95623c875ba3dbf5a4d0c4e170b86a09be93371671` |
| `paired-fixture/fixture_manifest.json` | `d7d79711e2a2f07cd012d199463894bc78604832c933419b7530a68120a6f374` |

初始评审材料保留在 `images-initial/`、`initial-evidence.json`、`initial-ui-results.json` 和 `local-checks.json`；它们与本次通过的 KVM 截图分开保存。机器可读运行信息见 [`verified-run.json`](verified-run.json)。
