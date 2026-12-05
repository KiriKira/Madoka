# Android 主机三标签 UI 验证

本报告由通过的 Android 35、7.6 英寸折叠屏 KVM UI smoke artifact 自动生成。截图是 artifact 中原始 PNG 字节的逐字节副本。

## 运行来源

- 仓库：`KiriKira/Madoka`
- 源提交：`655b7d30edb39007c6924fbf687cf8ae2f1d680d`
- GitHub Actions run：[47540847595](https://github.com/KiriKira/Madoka/actions/runs/47540847595)
- artifact ID：`15941866442`
- artifact digest：`sha256:c8a484b0b3ffd3b36e048066baad1cc54b0458f8937bce2e79dbb35625cb9f3c`
- APK：`app-debug.apk`，SHA-256 `7c1bf8063ef5f6fd5356dea85dbd219f46d14b25d6d9ebb81dbb99db53c03315`，22565280 字节
- artifact 内未配对 smoke：`pass`（2026-12-05T16:22:56.133046+00:00）
- artifact 内配对 fixture：`pass`（2026-12-05T16:26:53.359804+00:00）
- 报告生成时间：`2026-12-05T16:27:05Z`

## 验证范围

未配对流程覆盖电话记录页、拨号键盘、短信列表、设置与备份入口，以及窗口旋转、折叠、展开和挖孔安全区。配对 fixture 使用离线合成的会话、两张 SIM、三条短信和通话记录；新建短信草稿经历 IME、旋转、折叠和展开。

四张出站准备、通话中、通话键盘和来电截图来自进程内合成 coordinator UI 状态；没有启动 SIP、Telecom、音频或蜂窝通话，未发送或接收短信。配对 fixture 结果要求 `fixture_active_call_ui=pass`。

本报告只验证 Android Emulator 上的界面流程，不代表 Z Fold8 真机、真实 SIM 短信收发、SIP 注册或双向语音已完成设备验收。

## 截图与文件校验

| 页面 | PNG | 尺寸 | 文件 SHA-256 |
|---|---|---:|---|
| 三标签导航 | [`images/host_navigation_initial.png`](images/host_navigation_initial.png) | 1768 × 2208 | `7a27149952d2a4a0f5e671949251f9feb06973d9eb7b20c2ce3434580e2f7159` |
| 未配对电话记录页 | [`images/host_call_history.png`](images/host_call_history.png) | 1768 × 2208 | `46b2e61ec30a8a77000f4addd8f4faceb8dd51748737fd5d3e001c35e8df5268` |
| 独立拨号键盘 | [`images/host_dialpad.png`](images/host_dialpad.png) | 1768 × 2208 | `afdbddc12a1cfb658e1bb57311af0c62bc8c00e98f4897b6d77e454635c0d841` |
| 短信会话列表 | [`images/host_sms_thread_list.png`](images/host_sms_thread_list.png) | 1768 × 2208 | `84db4587a05962a44da60afc02c6b2d60c0cf6a5907b620ec1bfdb2d2898cbe1` |
| 设置与配对表单 | [`images/host_settings_tab.png`](images/host_settings_tab.png) | 1768 × 2208 | `f6771c548eca078f0a51cac83b19b3f541c26ebf5d866000a7391b72f0038424` |
| 设置中的短信备份入口 | [`images/host_settings_backup_entry.png`](images/host_settings_backup_entry.png) | 1768 × 2208 | `bae696929c4d7dc42e59eb5ca97510c328e74aa10f4bdc352b9531ebdc03828c` |
| 主界面合拢窗口 | [`images/folded_ui.png`](images/folded_ui.png) | 1768 × 2208 | `942b448f5c3050931fe470eeabf36a6bd13ec5c01f92359c19b5ce88ab6d0ae4` |
| 主界面展开窗口 | [`images/unfolded_ui.png`](images/unfolded_ui.png) | 1768 × 2208 | `35c1643b1cabaae5b0d7635addf06c072c44f5e7f98a86e845840ce92a5e11e7` |
| 显示挖孔时的主界面 | [`images/hole_cutout_enabled.png`](images/hole_cutout_enabled.png) | 1768 × 2208 | `b29feb92ad0c62e22f44db913cc5f5db7a81ccc5795e3f3bdaae30a044f7b011` |
| 滚动后可见的备份入口 | [`images/main-backup-entry-host.png`](images/main-backup-entry-host.png) | 1768 × 2208 | `55fe101a070dff3ce893723f6cdddef074e4f5207def8abf92557870ada02938` |
| 短信备份与归档页面 | [`images/backup-overview.png`](images/backup-overview.png) | 1768 × 2208 | `d554c63cbbc72c06d48a3a2ec196aefa94a04b349ce25468274e88fafe9b81ca` |
| 备份页面横屏 | [`images/backup-rotation-landscape.png`](images/backup-rotation-landscape.png) | 2208 × 1768 | `b4aba825f47ad7c182c7d68cd6a8d08a47ca505dd56230cd6d28a9fbbfad5409` |
| 备份页面竖屏 | [`images/backup-rotation-portrait.png`](images/backup-rotation-portrait.png) | 1768 × 2208 | `a26e022e60122e5572c433d5b475d00a81883e3bf82d81843f4d4659bd47ec31` |
| 备份页面合拢 | [`images/backup-folded.png`](images/backup-folded.png) | 1768 × 2208 | `e27d3f478a619510f1923fc005c27725f602997f29a62ce011cb57cca68e6d27` |
| 备份页面展开 | [`images/backup-unfolded.png`](images/backup-unfolded.png) | 1768 × 2208 | `a26e022e60122e5572c433d5b475d00a81883e3bf82d81843f4d4659bd47ec31` |
| 挖孔安全区中的备份页面 | [`images/backup-cutout.png`](images/backup-cutout.png) | 1768 × 2208 | `a26e022e60122e5572c433d5b475d00a81883e3bf82d81843f4d4659bd47ec31` |
| 合成短信归档导入预览 | [`images/backup-import-preview.png`](images/backup-import-preview.png) | 1768 × 2208 | `ac1993926293c9465ef616b15f27abe2b839e79da617f9b8ac9b31e577ca94af` |
| 导入后的归档历史 | [`images/backup-imported-history.png`](images/backup-imported-history.png) | 1768 × 2208 | `7cd86ec9f36b40ab0b7bf3ce095841043e0e74845e72e53081de640f9ed9c891` |
| 配对状态下的三标签 | [`images/paired-fixture/paired_three_tabs.png`](images/paired-fixture/paired_three_tabs.png) | 1768 × 2208 | `de8c2e0b39441fb72942e10f0e4b8edf67081ab2faecd345a8f9a170298ae3e4` |
| 双 SIM 合成通话记录 | [`images/paired-fixture/paired_call_history.png`](images/paired-fixture/paired_call_history.png) | 1768 × 2208 | `3ab99eecd8ab57ac1308b8f15e2f02557329539c0de4fafdc750a3cf8ed95c76` |
| 从通话记录预填号码的拨号页 | [`images/paired-fixture/paired_dialpad_from_history.png`](images/paired-fixture/paired_dialpad_from_history.png) | 1768 × 2208 | `ea3fab9316acf4402f8f52471c2de9ac80e674cbd63f7ea7ec2714aa018d7e7d` |
| 配对状态下的独立拨号键盘 | [`images/paired-fixture/paired_dialpad.png`](images/paired-fixture/paired_dialpad.png) | 1768 × 2208 | `ea3fab9316acf4402f8f52471c2de9ac80e674cbd63f7ea7ec2714aa018d7e7d` |
| 三条合成短信会话 | [`images/paired-fixture/paired_sms_threads.png`](images/paired-fixture/paired_sms_threads.png) | 1768 × 2208 | `3c76504a58260b24c9cee198db445dbc4bb7913dca8ce14396896c68284989e1` |
| 合拢窗口中的短信会话 | [`images/paired-fixture/paired_sms_threads_folded.png`](images/paired-fixture/paired_sms_threads_folded.png) | 1768 × 2208 | `e4b5e2ed8740d3718602600c509f6a4426635fc6cb0fe13ddb0d7d154eabb818` |
| 展开窗口中的短信会话 | [`images/paired-fixture/paired_sms_threads_unfolded.png`](images/paired-fixture/paired_sms_threads_unfolded.png) | 1768 × 2208 | `8fd567957a7869f2f98c13c2159b76bc15adcae85d52a959d7516e80c7ccc027` |
| 既有短信对话与回复框 | [`images/paired-fixture/paired_sms_conversation.png`](images/paired-fixture/paired_sms_conversation.png) | 1768 × 2208 | `4430c6674819c29fefe15e754cd21cd6f746df716891712a7a56549b130cb1d7` |
| 新短信编辑页 | [`images/paired-fixture/paired_new_message.png`](images/paired-fixture/paired_new_message.png) | 1768 × 2208 | `5166d588d60c1c6521ab8a2bcfe13de9a67c17bd96763f7404f830e86c28b32b` |
| 选择 SIM 2 的新短信页 | [`images/paired-fixture/paired_new_message_sim_b.png`](images/paired-fixture/paired_new_message_sim_b.png) | 1768 × 2208 | `9c0b22c1931f57ed734bf37f44528e205587619eac04d5bde66e0a0ee32f39d4` |
| 横屏且键盘显示时的短信草稿 | [`images/paired-fixture/paired_new_message_landscape.png`](images/paired-fixture/paired_new_message_landscape.png) | 2208 × 1768 | `1062358b852a6c94eb05bb9f814c224ca590230a25fff5363d633c77e1883193` |
| 合拢窗口中的短信草稿 | [`images/paired-fixture/paired_new_message_folded.png`](images/paired-fixture/paired_new_message_folded.png) | 1768 × 2208 | `5716273c0b142fc938f2c01f386eef50b1911d86e7fc6f1268f713dacdcdcd58` |
| 展开窗口中的短信草稿 | [`images/paired-fixture/paired_new_message_unfolded.png`](images/paired-fixture/paired_new_message_unfolded.png) | 1768 × 2208 | `c76598c998fa2ad2764ee102126133f510713d45f1419ca47fde321583266910` |
| 配对状态下的设置 | [`images/paired-fixture/paired_settings.png`](images/paired-fixture/paired_settings.png) | 1768 × 2208 | `ac333c441d2391e97e89966cfbe4ca3945a29b2b8b672fa3839601b5726eafad` |
| 配对设置中的短信备份入口 | [`images/paired-fixture/paired_settings_backup.png`](images/paired-fixture/paired_settings_backup.png) | 1768 × 2208 | `8e6027330fddaa8cfdaf0f85d6050c16eb73bf72d990731f84500943f8246e13` |
| 合成出站呼叫准备界面 | [`images/paired-fixture/call-synthetic-dialing.png`](images/paired-fixture/call-synthetic-dialing.png) | 1768 × 2208 | `ea1d69dfc0ed7410edc941ea1eb8e9eca9f4ee4dc787c88841280dcb0d99e582` |
| 合成通话中界面 | [`images/paired-fixture/call-synthetic-active.png`](images/paired-fixture/call-synthetic-active.png) | 1768 × 2208 | `12c03e74d17e58c5858124e21eba3b0205bfd73d821cc85382159e75948b18b0` |
| 合成通话键盘界面 | [`images/paired-fixture/call-synthetic-keypad.png`](images/paired-fixture/call-synthetic-keypad.png) | 1768 × 2208 | `86589e73d2a7fa064eff05e8623edb7f2c31c0e4af437363bcaec1a94f07eceb` |
| 合成来电界面 | [`images/paired-fixture/call-synthetic-incoming.png`](images/paired-fixture/call-synthetic-incoming.png) | 1768 × 2208 | `b6adac42cdc8dea73b097cd075a2b2529c52a19b902edc6ebe0ea1a709c5ef62` |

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
| `results.json` | `0c0d3c6736e95d0a4f903c07a05717ec626a3f37f457f7642768cf38a2443fea` |
| `screenshot_manifest.json` | `4c32877549180b9c0e734754ca942be7aaeb2e61ee766d0e228183e68596bc13` |
| `paired-fixture/results.json` | `fefc9d3492286c9d41af340468016020274f325045510f076f3fd74d75f47bbb` |
| `paired-fixture/fixture_manifest.json` | `55b3690ea5de19be4f5c4c341db682e60a03b96461ba79702934c6b2ddba0480` |

初始评审材料保留在 `images-initial/`、`initial-evidence.json`、`initial-ui-results.json` 和 `local-checks.json`；它们与本次通过的 KVM 截图分开保存。机器可读运行信息见 [`verified-run.json`](verified-run.json)。
