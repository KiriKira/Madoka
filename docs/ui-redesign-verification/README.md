# Android 主机三标签 UI 验证

本报告由通过的 Android 35、7.6 英寸折叠屏 KVM UI smoke artifact 自动生成。截图是 artifact 中原始 PNG 字节的逐字节副本。

## 运行来源

- 仓库：`KiriKira/Madoka`
- 源提交：`cc07553e9248a73bbc89286a5d1e6e374c9c7288`
- GitHub Actions run：[51300675693](https://github.com/KiriKira/Madoka/actions/runs/51300675693)
- artifact ID：`17650995313`
- artifact digest：`sha256:00fc3ccde28f972f273ce3e99500e6919d2ec6ca5e3605a48ecf0b7df7b03f54`
- APK：`app-debug.apk`，SHA-256 `4dc4302edbcb69fc2be42b48e7fd463de0a833ae763ab375843b781618fd65aa`，22651252 字节
- artifact 内未配对 smoke：`pass`（2026-12-23T09:51:06.777857+00:00）
- artifact 内配对 fixture：`pass`（2026-12-23T09:55:03.723092+00:00）
- 报告生成时间：`2026-12-23T09:55:22Z`

## 验证范围

未配对流程覆盖电话记录页、拨号键盘、短信列表、设置与备份入口，以及窗口旋转、折叠、展开和挖孔安全区。配对 fixture 使用离线合成的会话、两张 SIM、三条短信和通话记录；新建短信草稿经历 IME、旋转、折叠和展开。

四张出站准备、通话中、通话键盘和来电截图来自进程内合成 coordinator UI 状态；没有启动 SIP、Telecom、音频或蜂窝通话，未发送或接收短信。配对 fixture 结果要求 `fixture_active_call_ui=pass`。

本报告只验证 Android Emulator 上的界面流程，不代表 Z Fold8 真机、真实 SIM 短信收发、SIP 注册或双向语音已完成设备验收。

## 截图与文件校验

| 页面 | PNG | 尺寸 | 文件 SHA-256 |
|---|---|---:|---|
| 三标签导航 | [`images/host_navigation_initial.png`](images/host_navigation_initial.png) | 1768 × 2208 | `fc3e790fe0bbc1a1dfc8a4ad0818f9c79d0c89020b27a81ea1633fefb0532586` |
| 未配对电话记录页 | [`images/host_call_history.png`](images/host_call_history.png) | 1768 × 2208 | `80d6ff53519b5039335d8d8809edf6a3a43237a6d69dbc3ba399aa772dcecf95` |
| 独立拨号键盘 | [`images/host_dialpad.png`](images/host_dialpad.png) | 1768 × 2208 | `cd608594db338674490297bc8fd11a991497ef99659795176b803aaa3b715820` |
| 短信会话列表 | [`images/host_sms_thread_list.png`](images/host_sms_thread_list.png) | 1768 × 2208 | `4408f94ab5253c456adc1cac74afad2321c8eefea7ea75c8d8238f0d9831b3c4` |
| 设置与配对表单 | [`images/host_settings_tab.png`](images/host_settings_tab.png) | 1768 × 2208 | `8fb3747ee8e32c66ff2e3099223a0abb74fa8fc087a76ed000eea9adb6e624cb` |
| 设置中的短信备份入口 | [`images/host_settings_backup_entry.png`](images/host_settings_backup_entry.png) | 1768 × 2208 | `6d23a6b3b11702e08419b42ee7b85aa54fe73bf88e9d1f73fba65ec5aac5da30` |
| 主界面合拢窗口 | [`images/folded_ui.png`](images/folded_ui.png) | 1768 × 2208 | `42145a61020c8008c8842fccb9d059bc443ed1943e125ad8d1ebaa222536b664` |
| 主界面展开窗口 | [`images/unfolded_ui.png`](images/unfolded_ui.png) | 1768 × 2208 | `52f4c95cb7dafb4f5528b1e59134c396fb62977be6020bb9287ae80510fdb72f` |
| 显示挖孔时的主界面 | [`images/hole_cutout_enabled.png`](images/hole_cutout_enabled.png) | 1768 × 2208 | `9f42d8d80116a5325b66dff3237b63adf6196f679481b50d99dff737893770c3` |
| 滚动后可见的备份入口 | [`images/main-backup-entry-host.png`](images/main-backup-entry-host.png) | 1768 × 2208 | `d0180726e568a1db72a851b08cf87249da0aaac1d682faf2a7c35f3f2921e837` |
| 短信备份与归档页面 | [`images/backup-overview.png`](images/backup-overview.png) | 1768 × 2208 | `1993bd7f3a14db6136a5ccf7c91c6a8f94f1390507b97cb236416670fbb70111` |
| 备份页面横屏 | [`images/backup-rotation-landscape.png`](images/backup-rotation-landscape.png) | 2208 × 1768 | `274a4e1904a996562ff59932df4b21632d66726df461168411716520e03f14e9` |
| 备份页面竖屏 | [`images/backup-rotation-portrait.png`](images/backup-rotation-portrait.png) | 1768 × 2208 | `65011306c04edf89751d3d0a345aaf02ba7e85a7790422b437f7e7db4807f0d8` |
| 备份页面合拢 | [`images/backup-folded.png`](images/backup-folded.png) | 1768 × 2208 | `6130e8a53fc64fe7f7ad7a21c981869972db40ade41950ef4d50f243ff5d8048` |
| 备份页面展开 | [`images/backup-unfolded.png`](images/backup-unfolded.png) | 1768 × 2208 | `65011306c04edf89751d3d0a345aaf02ba7e85a7790422b437f7e7db4807f0d8` |
| 挖孔安全区中的备份页面 | [`images/backup-cutout.png`](images/backup-cutout.png) | 1768 × 2208 | `65011306c04edf89751d3d0a345aaf02ba7e85a7790422b437f7e7db4807f0d8` |
| 合成短信归档导入预览 | [`images/backup-import-preview.png`](images/backup-import-preview.png) | 1768 × 2208 | `c897fffdbd45b3216c2d0a42a7413aa65bcd96800f7e276e335a6225e23a3a9f` |
| 导入后的归档历史 | [`images/backup-imported-history.png`](images/backup-imported-history.png) | 1768 × 2208 | `8d05fd63c5d0928ee43382ba2877b8fe09490c9a0ef6955087ce0b9d1854e691` |
| 配对状态下的三标签 | [`images/paired-fixture/paired_three_tabs.png`](images/paired-fixture/paired_three_tabs.png) | 1768 × 2208 | `c4d0c2bb649788c6aa0f4fd177227d33c72dcb813170074512964d3a6d72ee05` |
| 双 SIM 合成通话记录 | [`images/paired-fixture/paired_call_history.png`](images/paired-fixture/paired_call_history.png) | 1768 × 2208 | `1b635aaf3c92cfb3d77cea57a790c2468945c4b5ad6b65ed8ddb08bc1fd3d7f5` |
| 从通话记录预填号码的拨号页 | [`images/paired-fixture/paired_dialpad_from_history.png`](images/paired-fixture/paired_dialpad_from_history.png) | 1768 × 2208 | `9d3ffeb5bb34c5062b0d6aa5f00bcd5eb37bbb9afc405c21097855ae9dc8fd8e` |
| 配对状态下的独立拨号键盘 | [`images/paired-fixture/paired_dialpad.png`](images/paired-fixture/paired_dialpad.png) | 1768 × 2208 | `9d3ffeb5bb34c5062b0d6aa5f00bcd5eb37bbb9afc405c21097855ae9dc8fd8e` |
| 三条合成短信会话 | [`images/paired-fixture/paired_sms_threads.png`](images/paired-fixture/paired_sms_threads.png) | 1768 × 2208 | `c00c26b3a1cf60b33b51026cda7f8b61b0061f610dadcaa7a058029f280c2b63` |
| 合拢窗口中的短信会话 | [`images/paired-fixture/paired_sms_threads_folded.png`](images/paired-fixture/paired_sms_threads_folded.png) | 1768 × 2208 | `43975c1943839f9e287b1d257548d9ed4d81883e0f4ceb835ecdffe09118bdae` |
| 展开窗口中的短信会话 | [`images/paired-fixture/paired_sms_threads_unfolded.png`](images/paired-fixture/paired_sms_threads_unfolded.png) | 1768 × 2208 | `43975c1943839f9e287b1d257548d9ed4d81883e0f4ceb835ecdffe09118bdae` |
| 既有短信对话与回复框 | [`images/paired-fixture/paired_sms_conversation.png`](images/paired-fixture/paired_sms_conversation.png) | 1768 × 2208 | `b4121f88b62c5388ddbd088632c6a38352ae3a7b87aa70f139864ddbeb8c54a1` |
| 新短信编辑页 | [`images/paired-fixture/paired_new_message.png`](images/paired-fixture/paired_new_message.png) | 1768 × 2208 | `a3d6c2f6bf7396f7932ef27c812a9724b7e5b39f713216514e8a398d9ece8af1` |
| 选择 SIM 2 的新短信页 | [`images/paired-fixture/paired_new_message_sim_b.png`](images/paired-fixture/paired_new_message_sim_b.png) | 1768 × 2208 | `9c1b6d308e10324dffd27e93836e60657068b6b8efd32dd696ee54bed659cc56` |
| 横屏且键盘显示时的短信草稿 | [`images/paired-fixture/paired_new_message_landscape.png`](images/paired-fixture/paired_new_message_landscape.png) | 2208 × 1768 | `fa6d3e7e42d7e1e16500e97b5bc8888cc74ecf47e087fe1705b525255b036802` |
| 合拢窗口中的短信草稿 | [`images/paired-fixture/paired_new_message_folded.png`](images/paired-fixture/paired_new_message_folded.png) | 1768 × 2208 | `144f667ca0b8688fd8552701e344a29a974c56612a64e41bc7a0d0fd133ba89f` |
| 展开窗口中的短信草稿 | [`images/paired-fixture/paired_new_message_unfolded.png`](images/paired-fixture/paired_new_message_unfolded.png) | 1768 × 2208 | `144f667ca0b8688fd8552701e344a29a974c56612a64e41bc7a0d0fd133ba89f` |
| 配对状态下的设置 | [`images/paired-fixture/paired_settings.png`](images/paired-fixture/paired_settings.png) | 1768 × 2208 | `db3f95271b6b01f179edd01d3795d7f914c6acb81d72603dd30c713cd41c953e` |
| 配对设置中的短信备份入口 | [`images/paired-fixture/paired_settings_backup.png`](images/paired-fixture/paired_settings_backup.png) | 1768 × 2208 | `f96a376d54797800dc9a3b89f053576c7ecdf4624e038ea098e591f022ccd2fe` |
| 合成出站呼叫准备界面 | [`images/paired-fixture/call-synthetic-dialing.png`](images/paired-fixture/call-synthetic-dialing.png) | 1768 × 2208 | `73a71f0610c4f8e58fc6e6ac30f2b052e60e356d826b270da70c20419f7b7a13` |
| 合成通话中界面 | [`images/paired-fixture/call-synthetic-active.png`](images/paired-fixture/call-synthetic-active.png) | 1768 × 2208 | `04d95f6a14110a72325d2a086b451afd1f318e83944c20d687ad544035be3d24` |
| 合成通话键盘界面 | [`images/paired-fixture/call-synthetic-keypad.png`](images/paired-fixture/call-synthetic-keypad.png) | 1768 × 2208 | `04d95f6a14110a72325d2a086b451afd1f318e83944c20d687ad544035be3d24` |
| 合成来电界面 | [`images/paired-fixture/call-synthetic-incoming.png`](images/paired-fixture/call-synthetic-incoming.png) | 1768 × 2208 | `ce0cf0f9ce0b9373ac239960be8b4ef4f097fe7d74be4053f6f7cfdf01808b41` |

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
| `results.json` | `90d349e0c08fbf5fd7f32728a90e8a1aaad766db24ee662974b8febf3a4d2140` |
| `screenshot_manifest.json` | `3068479da02899c7d8f5de4256215090b87f763f6804552adc6bad892c1e2146` |
| `paired-fixture/results.json` | `6af1c815fc29b86fb749af8a3b6fd8589600529c761464977b2255e6465f95c6` |
| `paired-fixture/fixture_manifest.json` | `a8eefe5ac487bad8d91ee273c16a1861be5fe1d203a88f4b24cbb9772c0a3e3b` |

初始评审材料保留在 `images-initial/`、`initial-evidence.json`、`initial-ui-results.json` 和 `local-checks.json`；它们与本次通过的 KVM 截图分开保存。机器可读运行信息见 [`verified-run.json`](verified-run.json)。
