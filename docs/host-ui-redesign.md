# Host UI navigation and smoke evidence

The host app has three primary destinations: **电话**, **短信**, and **设置**. On a folded phone, dialing, SMS conversations and settings pages open as separate pages; on an unfolded one they stand beside their list. System bars, the display cutout, the keyboard, and the hinge are accounted for during resize and rotation.

## Window sizes

The layout follows the window, never the phone model. It is decided once per activity (`WindowRoom`), because Android recreates the activity when the phone folds, rotates or is resized.

| Room | Window | Layout |
|---|---|---|
| Compact | under 600 dp wide: a phone, a foldable's cover screen | One page, bottom bar, the dial pad docked under the contacts. On a short cover screen its keys shrink so that people stay in sight above it. |
| Medium | from 600 dp wide: an unfolded screen held upright, a cover screen on its side | One page, bottom bar, and a **floating dial pad**. In a low window the page makes room beside the pad, so it never covers the search. |
| Expanded | from 720 dp wide and 560 dp high: an unfolded screen | Navigation rail, list and detail side by side. On the phone tab the calls, the contacts and the dial pad are on one screen. |

The floating dial pad (`FloatingPadLayer`) is 284 dp wide, for one thumb. Drag its handle to put it at either edge and any height, or throw it to the other side; a tap on the handle or on the arrows does the same. The down arrow folds it into a round button. Side, height and folded state are remembered (`DialPadPlacement`), and the call screen puts its buttons on the same side. Pages scroll clear of the pad.

The two panes meet at the hinge, or in the middle when no hinge is reported, and keep 8 dp away from it while the screen is bent. With the phone standing half folded on a table, the pad and the call buttons go to the flat half.

Folding keeps the place: a number or a search typed beside the call list is on the dial pad after folding, and back again; an open conversation or settings page stays open, and each page returns to where it was being read.

## Visual style

The screens follow the Google Phone and Google Messages apps (Material 3 Expressive, dynamic color on Android 12+):

- Phone, the dial pad and Messages open with a search pill that takes any text from the system keyboard. People are found by characters, full or partial pinyin, initials, number, and by the dial-pad keys that spell them (973 finds 张三丰); the old-phone status sits below it as a tonal card.
- Lists are stacks of rounded tiles: large corners at the ends of a group, small corners and 2 dp gaps between items. Call history is grouped into 今天 / 昨天 / 更早, with a direction arrow (incoming, outgoing, missed in red), SIM and time; the trailing phone button redials on the same SIM when calling is ready, otherwise it opens the dial pad.
- People get a colored circle with the first letter of the contact name, or a person icon for bare numbers.
- The dial pad shows a large centered number above pill-shaped tonal keys, SIM chips, a green call button and a backspace in the "#" column (long-press clears).
- Conversations use chat bubbles (incoming left in a neutral tone, sent right in the primary color) with day separators, and a composer row of SIM button, pill text box and round send button.
- Settings opens with the old phone's state and one tile per page (服务器与节点, 已配对设备, 接收与省电, 通知与权限, 诊断), each with a one-line summary, followed by the backup entries.
- The in-call screen has a large avatar, the call time, round 静音 / 键盘 / 听筒 toggles, a red hang-up pill, and round 拒接 / 接听 buttons for incoming calls.
- From 600 dp on, and on a phone held sideways, the call buttons are one card. On an unfolded phone it lies where the dial pad was, level with the caller. Its keys are always open, so there is no 键盘 toggle, and 挂断 sits between 静音 and 听筒, in the same place from dialing to the end of the call. Until the other side answers the keys wait, dimmed. The SIM and the route (直连, or the relays) are small tags under the call time. Half folded, neither the caller nor the card crosses the hinge.
- An incoming call lights the screen. Android opens the call screen itself through the notification's full-screen intent; if the phone is still dark a second later (the 全屏来电 permission is off, or the phone maker withholds it), Madoka turns the screen on, so the call waits on the lock screen with 接听 / 拒接. The screen stays lit until the ringing ends. Under Do Not Disturb only Android decides.
- When a call is over, whoever hung up, the result stays for 1.2 s, longer (up to 6 s) when there is a reason to read, and Madoka then goes to the background. 关闭 does it at once. A failed call stays on the screen until it is closed. A call nobody took leaves a silent 未接来电 notification, unless another phone answered or declined it.

## Movement

`Motion` holds the few animations: pages slide in the direction one goes (deeper or back) and fade between tabs, the dial pad springs to its resting place, keys give under the finger, a new message rises into the conversation, controls that appear during a call rise into place, and a soft beat behind the picture means a phone is ringing. The keyboard moves the page along with it. Nothing moves when animations are turned off in the system settings.

Switching tabs does no work that can be done before or after the tap. The lists of the phone and messages tabs, and the contacts beside the calls on an unfolded phone, stay in the window while another tab shows (`PanePage.stays`), so a tab comes back as it was left. `RowList` keeps the view of every row that did not change; a list opened for the first time shows a screenful and gets the rest a few rows a frame. The conversations are read again only after a message changed (`ClientDatabase.messagesRevision`), on a background thread ahead of the tap. The search bar does not move between tabs; the list under it fades in within 160 ms. Call history shows 100 calls at a time, like the conversations.

A sync or a call update changes a page in place. The field being typed in, the reading position and the button under the finger are never replaced.

Buttons that became icons keep their former label as the accessibility description (返回, 发送, 挂断, 接听, 拒接, 键盘), so the smoke anchors still find them by text.

## Screen map

| Screen | Main content | Smoke anchors |
|---|---|---|
| Remote gateway status (top of Phone and Messages; full card in Settings) | Old-phone online/offline with last-seen time, battery and charging, voice readiness, and per-SIM signal bars, network type, roaming and confirmation problems. Tapping the compact strip opens Settings. A heartbeat older than 120 s is shown as offline and hides stale signal. | `gateway_status_card` |
| Phone | Call-history rows; selecting one opens the dial pad with its number filled. The dial-pad floating button opens an empty dial pad. | `main_bottom_navigation`, `tab_phone`, `call_history_search`, `call_history_list`, `call_history_item`, `dialer_open` |
| Dial pad | Contact search, destination, contact candidates, SIM selector, 3×4 keypad, outbound button, and the reason calling is unavailable (not paired, server calling not configured, old phone offline, SIM awaiting confirmation, SIM revision changing) | `dialer_search`, `dialer_destination`, `dialer_contact_list`, `dialer_sim_selector`, `dialer_keypad`, `keypad_1` … `keypad_hash`, `dialer_call_button`, `dialer_readiness` |
| Messages | SMS threads, latest message, and a SIM badge on each thread | `tab_messages`, `sms_thread_list`, `sms_thread_item`, `sms_thread_sim_badge`, `sms_compose_fab` |
| Conversation/editor | Existing conversation shows the recipient in a read-only heading with reply fields; a new message adds a recipient input. SIM is selected here. | `sms_thread_header`, `sms_conversation_list`, new-message `sms_recipient`, `sms_thread_sim_selector`, `sms_body`, `sms_thread_send` |
| Settings | Pairing form (unpaired) or the old phone's state, the settings pages, and the backup entries | `tab_settings`, `pairing_server`, `pairing_code`, `pairing_device_name`, `settings_section_server`, `settings_section_devices`, `settings_section_reception`, `settings_section_permissions`, `settings_section_diagnostics`, `sms_backup_archive_entry` |
| Settings pages | Server, nodes and relay; paired devices; background reception and power; notification, battery and contacts permissions; test call, standby statistics and run log | `settings_node_list`, `settings_device_list`, `settings_incoming_calls`, `settings_background_sync`, `settings_notifications`, `settings_battery`, `settings_contacts`, `settings_run_log` |
| Unfolded screen | The rail in place of the bottom bar, and the second pane | `main_navigation_rail`, `detail_content_scroll`, `detail_placeholder`, `dialer_panel`, `dialer_grip`, `dialer_switch_side`, `dialer_collapse` |

The phone can search the device's contacts for names and numbers. Without Android Contacts permission, the dial pad still accepts direct number entry and displays the permission explanation. The smoke leaves Contacts permission denied and does not read the emulator address book.

After pairing, background SMS synchronization starts automatically; there is no sync or history-backfill switch. Server pairing, device management and **短信备份与归档** are in Settings. Sending a message or placing a call still requires a deliberate user action.

## Automated screenshot route

The `Android KVM UI smoke` workflow builds the debug APK and runs the host smoke on an API 35, 7.6-inch foldable emulator. Pushes that touch the app, fixture, smoke scripts, or workflow start the workflow; `workflow_dispatch` can run it on demand. The fastest supported screenshot route is to push the finished branch, wait for the workflow, and inspect the `gsm2sip-host-android-ui-smoke` artifact.

The workflow attempts both stages and fails if any stage fails. Evidence upload runs even on failure. The stages are:

1. `scripts/android-ui-smoke.py --scenario host` for first-run prompts, the three tabs, phone/dial-pad navigation, Settings, synthetic pairing form entry, rotation, fold/unfold, cutout, and the shared SMS backup/archive UI.
2. `scripts/run-paired-ui-fixture.sh` for offline paired-state screenshots using local synthetic session, device, call-history, SIM, and SMS cache records.

The runners emit `summary.md`, JSON manifests, and original PNG/XML captures. The Markdown summaries embed the main screen images; the full artifacts retain all generated screenshots and diagnostics. No PDF is generated. The screenshot report should be updated from a completed run of this workflow; screenshots from the older dashboard UI are not evidence of the three-tab layout.

The paired fixture enables airplane mode and disables Wi-Fi and mobile data before seeding its synthetic paired session. The app may start its automatic remote-messaging foreground service while paired, but it has no working network and the session points only at `ui-smoke.invalid`; cleanup stops app services, removes the synthetic session and database, restores radio settings, and uninstalls the fixture APK. The fixture seeds three local SMS threads across SIM 1 and SIM 2. Call-screen captures seed only an in-process `CallSessionCoordinator` render state for outgoing setup, active controls, keypad, and incoming ringing. All four call-screen captures and their expected UI labels are required for the fixture to pass; a missing state or PNG fails the check. The keypad screenshot only opens the on-screen keypad; no DTMF is entered. These captures do not start call control, Telecom, audio, or carrier calling. No SMS is sent or received, and the incoming UI is not answered.

## Screenshot stages to review

Review the output Markdown and PNGs for these views:

- Phone tab with synthetic SIM 1 and SIM 2 call-history rows; selecting a row should fill the separate dial pad without starting a call.
- Dial pad with all twelve keys and the contact-permission explanation; direct keypad entry remains visible after history navigation.
- Messages tab with three synthetic threads and SIM 1/SIM 2 badges; an existing thread opens a reply editor, while **写短信** opens a new-message editor with its own SIM picker.
- New-message draft retaining the synthetic recipient and body across IME display, orientation change, fold, and unfold.
- Settings paired-device state and the existing backup/archive entry.
- Synthetic call-screen views for outgoing setup, active controls, keypad, and incoming ringing. These are layout captures only; no real call is created.

The app's shared SMS backup smoke also checks format warnings, password entry, rotation/fold/cutout layout, import preview, confirmation, imported history, and duplicate-import behavior using synthetic archive data.

Successful main runs save original key PNGs, source/APK/artifact hashes and a Chinese Markdown gallery to [the UI verification report](ui-redesign-verification/README.md). Publication requires all UI checks to pass and the tested app and harness to still match main. The initial partial run remains documented separately.

## Status feedback

Outcomes such as "queued", "result unknown, safe to retry", "server unreachable, showing cache" and "SIM mapping changed" are shown once as a Snackbar above the bottom navigation. Each distinct message is announced once; the offline message clears after the next successful sync.
