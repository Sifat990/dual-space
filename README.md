# Dual Space — Multiple Accounts (Open Source)
True app cloning for rooted Android (KernelSU/Magisk) using Android secondary user:
`pm create-user DualSpace` → `cmd package install-existing --user <id> <pkg>` → `am start --user <id>`.
Each clone has separate account/data. Main user data is never touched. Delete asks confirmation and only uninstalls for the clone user.
Non-root: launcher shortcuts + work-profile provisioning intent (limited by Android).
Build: `./build.sh` (manual aapt2/javac/d8 pipeline, minSdk 24, target 34). MIT License.

## v1.1 fresh-account fix
Clone creation now: `pm create-user` → `am start-user -w <id>` (wait until RUNNING) →
`cmd package install-existing --user <id> <pkg>` (verified via `pm list packages --user`) →
`pm enable --user <id>` → `pm clear --user <id> <pkg>` before first launch →
`am start --user <id> -a MAIN -c LAUNCHER -n <pkg>/<activity>`.
Guards refuse any operation on user 0 / missing clone user, so the main (old) account
can never open by fallback. Each clone also has a **Clear data** button
(`am force-stop --user` + `pm clear --user`, clone user only).

## v1.2 premium UI + per-clone MAC (FREE now)
Premium dark UI, FREE badge, paid-mode structure toggle (gating OFF — everything
unlocked until Sifat enables paid). Each clone gets a unique locally-administered
MAC stored per clone, editable/randomizable, applied on clone launch via root:
`ip link set wlan0 down; ip link set wlan0 address <MAC>; ip link set wlan0 up`
(verified from `/sys/class/net/wlan0/address`; original MAC saved + Restore button).
Honest Android limits: one wlan0 only, so the last launched clone's MAC is the
active one (no simultaneous per-app MACs); Wi-Fi reconnects briefly; some
drivers / Android MAC randomization may override the set address.
MAC apply is kernel-level via root `ip link set dev wlan0 down/address/up`,
verified with `ip link show dev wlan0` (link/ether). Optional
"Restore original MAC when clone closed" (default ON) restores the saved
original MAC when returning to Dual Space after a clone launch.
Driver may reject the address — the app reports the verified result honestly.
Per-clone Android ID: unique 16-hex ID stored per clone, editable/randomizable,
applied on clone creation and every open via
`settings put --user <id> secure android_id <id>` (verified with `settings get`).
Main profile Android ID is never touched.
Per-clone storage choice: Internal vs SD card. Volumes detected via root
`sm list-volumes all` + `df`; move via `pm move-package <pkg> <volumeUuid>`
(verified with `pm path --user`). Honest limits: only adoptable (private:) SD
accepts apps — portable (public:) SD and many ROMs block the move, and the app
reports the ROM result; package code location is shared across users while
clone data remains separate per user. Global install-location is NOT changed
(it would affect the main profile).

## v1.6
- Clone launch fix: switches clone user to foreground (`am switch-user`) before starting activity — background-user activities are invisible. Dual Space installs itself into clone user for switching back. Foreground verified via dumpsys.
- Kernel MAC robust sequence: randomization settings off → `svc wifi disable` → `ip link set dev <iface> down/address/up` → verify → `svc wifi enable` → re-verify; fallbacks: quick re-apply, `ifconfig hw ether`, address-only/sysfs, alternative wl* interfaces. Interface auto-detected.
- Diagnostic Log button: every launch/MAC command + output logged in-app.

## v1.7
- No work-profile UI. Each clone gets a pinned home-screen shortcut (app icon + clone-number badge, e.g. "WhatsApp Clone 1") that opens the clone directly.
- My Clones is a launcher-style icon grid: tap to open, long-press for MAC / Android ID / Storage / Clear / Delete / Add to home screen.
- Honest limit: a true in-process VirtualApp-style engine is a multi-month native project and breaks on many modern apps; this build uses Android secondary users (root) behind shortcuts, so opening a clone briefly switches the system user. It feels like a separate app on the home screen, but is not a virtualized container.

## v1.8
- Clone opens FIRST immediately: switch-user + start before any MAC work (old order blocked ~20s on svc wifi disable/enable, clone looked like it never opened).
- Background root MAC watcher (`/data/local/tmp/ds_mac_watcher.sh`, log `/data/local/tmp/ds_mac.log`): diagnostic log proved kernel MAC applies pre-enable (verify=true) but framework overwrites with randomized MAC on Wi-Fi enable. Watcher disables randomization settings (+ tries `cmd wifi set-mac-randomization`), polls wlan0 every 2s, re-applies target MAC via `ip link set down/address/up` whenever it changes, stops after 30s stable or 15 reapplies. Restore-original stops watcher first.

## v2.0
Multiple Accounts style UI: blue header, white clone grid tiles, + Add tile opening alphabetical app list with + buttons, Adding progress dialog, long-press menu (Home Screen / Location Edit / Edit name / Delete / One Key Repair + MAC/Android ID/Clear/Secret Zone), Secret Zone tile (PIN, hidden clones), Get VIP tile (free now), notification hint banner. Root engine, per-clone MAC watcher, Android ID, storage choice and in-app updater kept.
