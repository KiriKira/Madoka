# 第一批修复记录（2026-12-11）

基线 `807ae67`（plan/core-telecom-migration）。[修复计划](core-telecom-fix-plan.md)第一批的三项 P1 在该基线和之后的远程分支上都还没有改动，本次实现。请 GPT 审阅，重点见文末“请审阅的问题”。

## 总览

| 问题 | 影响的构建 | 修改 | 新测试 |
| --- | --- | --- | --- |
| 初始化回放旧的媒体许可 | 所有构建，包括默认 legacy 和 release（默认后端已有保持） | `MediaIntent`（新）、`CloseableSlot.tryInstall`、`RtcAudioSession` | `rtcmedia` `MediaIntentTest`（4 项） |
| 系统静音观察失效后仍可能发送音频 | 仅 `-PcoreTelecom=true` | `CoreTelecomAdapter`、`TelecomDisconnect.kt` 中的 `observePlatform`、`CallRuntime.onTelecomMuteLost` | `CoreTelecomMuteLossTest`（7 项） |
| 断开超时仍调用完成回调 | 仅 `-PcoreTelecom=true`；API 34+ 上实际可能出现（旧路径的 disconnect 同步且总返回成功） | `TelecomDisconnect.kt` 中的 `disconnectThenRelease`、`CoreTelecomAdapter.disconnect` | `TelecomDisconnectTest` 新增 4 项 |

## 1. 初始化回放旧的媒体许可

原代码在信令线程上先 `peerSlot.install(native)`，再 `native.mute(desiredMute); native.enableAudio(desiredAudio)`。peer 发布后、回放前，`enableAudio(false)`（保持）或 `mute(true)` 可以在其他线程上读到新 peer 并直接应用；信令线程随后用自己读到的旧值覆盖它。结果是保持中的通话继续发送，或已静音的麦克风被重新打开。

修改：

- 新增 `MediaIntent`，持有最新的发送和静音意图。一把锁同时覆盖两件事：setter 记录并应用意图；发布 peer 并回放最新意图。
- `CloseableSlot` 新增 `tryInstall`：被拒绝的资源不在锁内关闭，由调用方在释放自己的锁之后关闭。`install` 的行为不变。
- native peer 的构造和关闭仍在锁外，与 `CloseableSlot` 原有约束一致。
- 初始意图仍是不发送、不静音，与原来一致。

测试：用屏障让回放停在中途。断言保持或静音线程处于 BLOCKED 状态，放行后最终值是新值。另测关闭后的 slot 会拒绝并关闭 peer，并且不再触碰它。变异检查：去掉 `enableAudio` 的锁后，`holdRacingTheInstallReplayIsNeverOverwritten` 失败。

`main` 上同样存在这个竞态（`RtcAudioSession.kt` 第 119–120 行和第 262–263 行），本次没有改 `main`。

## 2. 系统静音观察失效

`CallControlScope` 的 `isMuted` 是一次性的 channel flow，不能重新订阅。上一轮我把观察失败改成只提示，结果静音流断开后，系统静音（耳机按键、车机、系统界面）再也到不了这通电话，而且无声无息。

修改：

- `observePlatform` 统一运行三个观察者。失败，或者在通话未关闭时 flow 自行结束，都算作“丢失”。只有所属作用域被取消才不算丢失；flow 内部抛出的 `CancellationException` 也算丢失。
- 端点列表和当前端点：只在异常时提示“系统音频状态暂时无法更新。”。正常结束不提示，与原来一致。
- 静音流：丢失后标记 `muteLost`，再调用 `CallRuntime.onTelecomMuteLost`。
  - 通话已 ACTIVE：立即通过现有静音路径静音（协调器和引擎），并提示“系统静音已无法同步，已为你静音；需要说话请在 Madoka 中取消静音。”
  - 尚未 ACTIVE：保留标记，在 `activate`（业务 ACTIVE 时 `setActive` 的入口）中补做。只执行一次。

与修复计划的差异（有意为之）：

- 计划要求“等待期间用户取消静音也不能重新送音”，并在“重新获得可信的系统静音状态后”才撤掉。但 1.0.1 的 flow 无法重订阅，本次会话里不会再得到可信状态，所以按计划执行等于本通话剩余时间强制静音，用户只能挂断。
- 我要防的是“系统静音没有生效”，不是“用户主动说话”。提示可见时，用户在 Madoka 里明确取消静音，是用户的决定，因此允许。
- 因为允许用户取消，没有在音频许可里新增独立条件，复用了现有静音路径，改动更小。

## 3. 断开结果未知时提前释放

原 `disconnect()` 在 `finally` 里总是调用 `complete()`。在 HostCallService 中，这会停止前台服务、取消通知，并在 `finishCall` 中 `stopSelf`。如果平台断开被拒绝或超时，系统通话可能仍然存在，却没有可见的所有者。

修改：

- `disconnectThenRelease`：
  - 平台确认断开时立即返回，行为与原来相同。
  - 拒绝、超时或注册失败时，记录日志，并等待 `addCall` 真正返回（`session.closed`），上限 30 秒。超过上限仍然释放，记录日志，返回 false。
  - 调用方自身被取消时照常抛出，不当作失败。
- 同一通话的重复挂断原本就会等待 `session.closed`，现在同样有 30 秒上限，避免永远不释放。
- 媒体关闭不等这个回调：`finishCall` 先在协调器中结束通话，再按原有路径处理引擎；`onDestroy` 独立关闭引擎。延后的只有通知、通话前台服务和 `stopSelf`。

测试：平台确认断开时立即释放；两次断开都被拒绝时，等到 `closed` 才释放；`closed` 一直不来时由上限释放；`disconnect` 一直不返回时，内部 4.5 秒超时后仍不释放，直到 `closed`。

与修复计划的差异：

- 没有在超时后继续重试断开，也没有持久化“未确认”状态或额外的清理入口。
- 30 秒上限后释放前台服务，是在“系统通话可能残留”和“前台服务和通知永远不走”之间的取舍。
- 设备上用 dumpsys 确认无残留，仍属 P2 设备证据，本次未做。

## 请审阅的问题

1. 静音流丢失后允许用户在 Madoka 中取消静音，是否接受？如果坚持强制静音，需要给出不能重订阅时的退出方式。
2. 30 秒释放上限是否合适？是否需要在上限后再发一次 `disconnect`？
3. `observePlatform` 把 flow 内部的 `CancellationException` 也算作丢失，是否会在正常挂断时误报？目前依赖 `session.closing` 和 ACTIVE 判断过滤。平台侧发起的结束会先走 `onDisconnect` → `hangup`，协调器同步进入 DISCONNECTING。
4. `MediaIntent` 在锁内调用 `NativePeer.mute` / `enableAudio`，二者各自同步在 NativePeer 的锁上。是否存在 NativePeer 持锁回调到会话 setter 的路径？我没有找到。

## 验证结果

本地环境：JDK 21，SDK 35。两个后端顺序运行，不并发。

| 检查 | 命令 | 结果 |
| --- | --- | --- |
| 默认后端 | `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :rtcmedia:testDebugUnitTest` | 通过；app 310 项单测，0 失败 |
| Core-Telecom 后端 | `./gradlew :app:testDebugUnitTest :app:lintDebug -PcoreTelecom=true` | 通过；app 310 项单测，0 失败 |
| rtcmedia | `MediaIntentTest`、`CloseableSlotTest` | 4 + 4 项通过 |
| 变异检查 | 去掉 `MediaIntent.enableAudio` 的锁 | `MediaIntentTest` 失败，符合预期；已还原 |

CI 结果见推送后该提交的 Android 工作流。本次没有做模拟器或真机通话验证，P2 设备证据仍为空。
