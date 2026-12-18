# Dual Space — Multiple Accounts (Open Source)
True app cloning for rooted Android (KernelSU/Magisk) using Android secondary user:
`pm create-user DualSpace` → `cmd package install-existing --user <id> <pkg>` → `am start --user <id>`.
Each clone has separate account/data. Main user data is never touched. Delete asks confirmation and only uninstalls for the clone user.
Non-root: launcher shortcuts + work-profile provisioning intent (limited by Android).
Build: `./build.sh` (manual aapt2/javac/d8 pipeline, minSdk 24, target 34). MIT License.
