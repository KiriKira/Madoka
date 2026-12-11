# Android 主机三标签 UI 验证

本报告由通过的 Android 35、7.6 英寸折叠屏 KVM UI smoke artifact 自动生成。截图是 artifact 中原始 PNG 字节的逐字节副本。

## 运行来源

- 仓库：`KiriKira/Madoka`
- 源提交：`f5f7fb252246b1b7effa48bcda9398fd7e229114`
- GitHub Actions run：[48778325775](https://github.com/KiriKira/Madoka/actions/runs/48778325775)
- artifact ID：`16521645870`
- artifact digest：`sha256:d7e1e29a722369cdc7f916f4bdbd7c1d3c26c73cc3aaecf8f9ba9bf3f99b5218`
- APK：`app-debug.apk`，SHA-256 `174ac487dabb504addbe33eecd18bdc0ee352988aa8221cf6414039d4ee2bc05`，22565280 字节
- artifact 内未配对 smoke：`pass`（2026-12-11T12:08:30.111327+00:00）
- artifact 内配对 fixture：`pass`（2026-12-11T12:12:16.219204+00:00）
- 报告生成时间：`2026-12-11T12:12:27Z`

## 验证范围

未配对流程覆盖电话记录页、拨号键盘、短信列表、设置与备份入口，以及窗口旋转、折叠、展开和挖孔安全区。配对 fixture 使用离线合成的会话、两张 SIM、三条短信和通话记录；新建短信草稿经历 IME、旋转、折叠和展开。

四张出站准备、通话中、通话键盘和来电截图来自进程内合成 coordinator UI 状态；没有启动 SIP、Telecom、音频或蜂窝通话，未发送或接收短信。配对 fixture 结果要求 `fixture_active_call_ui=pass`。

本报告只验证 Android Emulator 上的界面流程，不代表 Z Fold8 真机、真实 SIM 短信收发、SIP 注册或双向语音已完成设备验收。

## 截图与文件校验

| 页面 | PNG | 尺寸 | 文件 SHA-256 |
|---|---|---:|---|
| 三标签导航 | [`images/host_navigation_initial.png`](images/host_navigation_initial.png) | 1768 × 2208 | `6ab2dacce3426d391af8774c7c92612e9fd23016a227f3acc7f075f71e6d6d5d` |
| 未配对电话记录页 | [`images/host_call_history.png`](images/host_call_history.png) | 1768 × 2208 | `b8151b36a8b1fadd84e5c0c3e07cc8cb48aa035a075f3bf6734ca559d95615b4` |
| 独立拨号键盘 | [`images/host_dialpad.png`](images/host_dialpad.png) | 1768 × 2208 | `02931cddbec9a9fc601e586e68f752f51303e758004defa2f4ac5744515191e7` |
| 短信会话列表 | [`images/host_sms_thread_list.png`](images/host_sms_thread_list.png) | 1768 × 2208 | `d17577ed14c7df54c46777e0c5c81c0a30a47f4241cd47eb526c6f5a07fa8563` |
| 设置与配对表单 | [`images/host_settings_tab.png`](images/host_settings_tab.png) | 1768 × 2208 | `ec777b2dd8c3b6198bffb1a87cd76c693a18c7c37e4f8efc8e254e3a40d9c4e9` |
| 设置中的短信备份入口 | [`images/host_settings_backup_entry.png`](images/host_settings_backup_entry.png) | 1768 × 2208 | `e20489485694d5b8e7f52d189bacb0f8878670c8483197df0b70b52acf7dd82b` |
| 主界面合拢窗口 | [`images/folded_ui.png`](images/folded_ui.png) | 1768 × 2208 | `df9ecdebdda968efbc94db5834e619effe3744da4d63558bf61e74de0084d7b7` |
| 主界面展开窗口 | [`images/unfolded_ui.png`](images/unfolded_ui.png) | 1768 × 2208 | `3816d5b12e990be5a8fd14f316678fb7969f77868af2adb81e2d2ac937039f19` |
| 显示挖孔时的主界面 | [`images/hole_cutout_enabled.png`](images/hole_cutout_enabled.png) | 1768 × 2208 | `d56c3aeb21159b8b39ea5dd3ef6aa686fa83f0a5cae99b06ece207cfc8140e67` |
| 滚动后可见的备份入口 | [`images/main-backup-entry-host.png`](images/main-backup-entry-host.png) | 1768 × 2208 | `4bb8a97961ce1b6b13f2f18f09ce582f6705afedf792758ff102fb017fd8a483` |
| 短信备份与归档页面 | [`images/backup-overview.png`](images/backup-overview.png) | 1768 × 2208 | `da751484fb38ba0fbfacb912266bf5d0f512a23f5b4b4425de2ab03588c00f2c` |
| 备份页面横屏 | [`images/backup-rotation-landscape.png`](images/backup-rotation-landscape.png) | 2208 × 1768 | `fa4d02894832b9a419d4ecfcd96208c75f201ddff6171e66559e111a3f41fc4c` |
| 备份页面竖屏 | [`images/backup-rotation-portrait.png`](images/backup-rotation-portrait.png) | 1768 × 2208 | `7bc3a33e1f03b8bdbc2cd73a640bc6500c41a09ee943a9b4e855561c218d156a` |
| 备份页面合拢 | [`images/backup-folded.png`](images/backup-folded.png) | 1768 × 2208 | `763ce013898f95b4730108315f61d43fe899a6fbcd9c1c2f2386b3be334a6a24` |
| 备份页面展开 | [`images/backup-unfolded.png`](images/backup-unfolded.png) | 1768 × 2208 | `8625e8f6227b6206c9c68208eca32d3d556a6b713eca5a516df8064dda44e362` |
| 挖孔安全区中的备份页面 | [`images/backup-cutout.png`](images/backup-cutout.png) | 1768 × 2208 | `8625e8f6227b6206c9c68208eca32d3d556a6b713eca5a516df8064dda44e362` |
| 合成短信归档导入预览 | [`images/backup-import-preview.png`](images/backup-import-preview.png) | 1768 × 2208 | `965ee127765b2bb8d2fa308b062a8ff02ade1ebdbf0bca571965b122eec0bedf` |
| 导入后的归档历史 | [`images/backup-imported-history.png`](images/backup-imported-history.png) | 1768 × 2208 | `34bcbd1add5d420290d16e185777cb63a1c9a0d7115a227609b2e9aad98f6b3d` |
| 配对状态下的三标签 | [`images/paired-fixture/paired_three_tabs.png`](images/paired-fixture/paired_three_tabs.png) | 1768 × 2208 | `a991d23ef9c16ee40979e3018f504cdb131228ed7f888d434f0de9fd7d318b22` |
| 双 SIM 合成通话记录 | [`images/paired-fixture/paired_call_history.png`](images/paired-fixture/paired_call_history.png) | 1768 × 2208 | `2451d3c070299dadb004629725829c90354ae3bcdf224055a5cc0d232cbbb846` |
| 从通话记录预填号码的拨号页 | [`images/paired-fixture/paired_dialpad_from_history.png`](images/paired-fixture/paired_dialpad_from_history.png) | 1768 × 2208 | `c24d2671e5f83a75bd16802d474a61380852bd8bee37d675d6191d10f4727ac8` |
| 配对状态下的独立拨号键盘 | [`images/paired-fixture/paired_dialpad.png`](images/paired-fixture/paired_dialpad.png) | 1768 × 2208 | `c24d2671e5f83a75bd16802d474a61380852bd8bee37d675d6191d10f4727ac8` |
| 三条合成短信会话 | [`images/paired-fixture/paired_sms_threads.png`](images/paired-fixture/paired_sms_threads.png) | 1768 × 2208 | `7ecc9e1b99c26843a9c24bf293d567196a99df9b069dcc5408bda646db9d169b` |
| 合拢窗口中的短信会话 | [`images/paired-fixture/paired_sms_threads_folded.png`](images/paired-fixture/paired_sms_threads_folded.png) | 1768 × 2208 | `70885f31b037a92fa8b8c4b33303f7ca9e398d2b5d68e1e52601607b8a049e8e` |
| 展开窗口中的短信会话 | [`images/paired-fixture/paired_sms_threads_unfolded.png`](images/paired-fixture/paired_sms_threads_unfolded.png) | 1768 × 2208 | `bca8f181df279ef63a50b070aef5507e53028b3df71a5209161a7a988b02e315` |
| 既有短信对话与回复框 | [`images/paired-fixture/paired_sms_conversation.png`](images/paired-fixture/paired_sms_conversation.png) | 1768 × 2208 | `079f0839d3007660e95a7d8fe9bc83ea66094f2c747896f1e4961439c5401c16` |
| 新短信编辑页 | [`images/paired-fixture/paired_new_message.png`](images/paired-fixture/paired_new_message.png) | 1768 × 2208 | `79f520c5c42e26d9835791ca279b5fd8a2d96cef382e05b49ccd3e9765a6fbc9` |
| 选择 SIM 2 的新短信页 | [`images/paired-fixture/paired_new_message_sim_b.png`](images/paired-fixture/paired_new_message_sim_b.png) | 1768 × 2208 | `79a559192407352e616b8d69dd01250299d7854702cd62dedaa8007ffcd3360f` |
| 横屏且键盘显示时的短信草稿 | [`images/paired-fixture/paired_new_message_landscape.png`](images/paired-fixture/paired_new_message_landscape.png) | 2208 × 1768 | `c42247fce287db7b0a3eabdb64cf4d4fad18d68bc8327622d9f50114a43d28cd` |
| 合拢窗口中的短信草稿 | [`images/paired-fixture/paired_new_message_folded.png`](images/paired-fixture/paired_new_message_folded.png) | 1768 × 2208 | `11f5e056716226d17d99c8eae768f77ed36a88c00506bcbc7a89e228fb363c17` |
| 展开窗口中的短信草稿 | [`images/paired-fixture/paired_new_message_unfolded.png`](images/paired-fixture/paired_new_message_unfolded.png) | 1768 × 2208 | `3871fee4d86ac9563504620bc4bc33183236c24fa08dec23ec5b6aab2d88d6bf` |
| 配对状态下的设置 | [`images/paired-fixture/paired_settings.png`](images/paired-fixture/paired_settings.png) | 1768 × 2208 | `8530a8688c3c9f927ff23b53f14ed4621d69539cf4ce4e46e8011643a932240e` |
| 配对设置中的短信备份入口 | [`images/paired-fixture/paired_settings_backup.png`](images/paired-fixture/paired_settings_backup.png) | 1768 × 2208 | `805492a99200de6f3a7219dcc8679df1b89362bbcec920343c842cc62f7e40b2` |
| 合成出站呼叫准备界面 | [`images/paired-fixture/call-synthetic-dialing.png`](images/paired-fixture/call-synthetic-dialing.png) | 1768 × 2208 | `7a0af0a56248a987d34dcc490957c97d8b50a5484230d5d0bacf40dbd46d988c` |
| 合成通话中界面 | [`images/paired-fixture/call-synthetic-active.png`](images/paired-fixture/call-synthetic-active.png) | 1768 × 2208 | `6ec4ebba693d70f6ea6f41b2c633042297f100acce5dd99e764bf513f0ba73cc` |
| 合成通话键盘界面 | [`images/paired-fixture/call-synthetic-keypad.png`](images/paired-fixture/call-synthetic-keypad.png) | 1768 × 2208 | `3a47a1b48cb82a72a7b64695dd3cc912ab9d3907f41546872c264c5b650d5e11` |
| 合成来电界面 | [`images/paired-fixture/call-synthetic-incoming.png`](images/paired-fixture/call-synthetic-incoming.png) | 1768 × 2208 | `da34a6650fd01014419cb3d38dd89912d930035fcfc9f28d86a0e65de8f96de0` |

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
| `results.json` | `38e25a5441f141b9c46342a3a6384688d34590ebf988641826cb58056965c953` |
| `screenshot_manifest.json` | `78d5e639ea274ffbb1d9e2998b63a357ebaf1fb33b3f11913cccea8ee6863d0a` |
| `paired-fixture/results.json` | `9860afa2cdc863f686b2b5650809718cd10465c742ad44a3921ad217c16b6183` |
| `paired-fixture/fixture_manifest.json` | `32b16f9fc5cfc1b9cbce2e0c7c8004eaa7f5cbb3853dc532b49bb8ef1c8d999a` |

初始评审材料保留在 `images-initial/`、`initial-evidence.json`、`initial-ui-results.json` 和 `local-checks.json`；它们与本次通过的 KVM 截图分开保存。机器可读运行信息见 [`verified-run.json`](verified-run.json)。
