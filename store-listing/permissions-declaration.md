# Permissions declarations (Play Console → App content → Sensitive app permissions)

Perfsentient uses three permissions that Play treats as sensitive or special. Only the first needs a
declaration form; the other two are special accesses the *user* grants in Android settings.

## 1. `QUERY_ALL_PACKAGES` → Package visibility declaration (required)

**Core purpose to select:** *Device search / security* — an app that audits installed apps for harmful or
misbehaving behaviour (similar to antivirus and device-health apps).

Suggested text for the "Describe your use" field:

> Perfsentient is an on-device phone-health monitor. Its single purpose is to find installed apps that
> misbehave: pop-up and after-call ads, overlay abuse, hidden launcher icons, background data and battery
> hogs, notification spam, risky accessibility or device-admin access, and the signs of phone scams: apps
> installed from a link in a chat, apps named like a bank or a system update, remote-access apps installed
> during a call, and apps that can read one-time codes. To do that it must see the complete list of
> installed apps, including apps without a launcher icon (a hidden icon is itself one of the signals we
> report), and how each one was installed. A narrower `<queries>` list cannot work because the apps we need to inspect are unknown in
> advance. The optional parental mode uses the same audit to warn a parent about installed apps that
> child-safety organisations flag for the child's age (for example random video chat or adult dating apps).
> The list is processed only on the device and is never transmitted: the app has no INTERNET permission.

Notes for the reviewer: the permission is used by `AppInventoryDataSource` in `core:data`. Besides the
package list it reads each app's install source (`getInstallSourceInfo`), granted permission flags, the
enabled notification listeners, the default SMS app and the "install unknown apps" app op, all public APIs
that need no further permission. It also reads each app's signing certificate (`GET_SIGNING_CERTIFICATES`) to
match it on the device against a bundled public list of known stalkerware, and asks Google Play services for
Play Protect's harmful-app verdicts (`SafetyNetClient.listHarmfulApps`). The app name
and package are shown to the user in the report and in the Apps tab. When parental mode is on,
`AppInventoryDataSource.installedAppLabels` looks up only the ~100 package names of the built-in parental
catalogue (`ParentalAppCatalog`) to fill the Parental help tab; nothing about the result leaves the device.

**Video link:** the form asks for a short video of the app being opened and the core feature in use. Upload
[`video/review/review-walkthrough.mp4`](video/review/README.md) to YouTube as *Unlisted* and paste the link.
It is captioned step by step, including how `QUERY_ALL_PACKAGES` is used.

## 2. `PACKAGE_USAGE_STATS` (Usage access) — special access, no form

Granted by the user in **Settings → Apps → Special app access → Usage access**. It powers foreground time,
background activity, launch/close events, App Standby bucket changes, last-used times, per-app network totals
and per-app storage sizes (`StorageStatsManager` needs the same access for other apps). The Settings tab explains this with an
in-app rationale and a deep link to the right system screen before the user grants it. Re-checked on
`ON_RESUME`. Without it the app degrades gracefully (empty data, never crashes).

## 3. Notification access (`NotificationListenerService`) — special access, no form

Granted by the user in **Settings → Notifications → Device & app notifications**. Used **only to count**
notifications per app per day (to detect notification spam). The service never reads, stores or forwards
titles, text or any content. Declare this in the listing description (already done) and in the in-app
rationale.

Perfsentient also reads three device settings for its security check, none of which needs a permission:
`KeyguardManager.isDeviceSecure`, `Build.VERSION.SECURITY_PATCH` and `Settings.Global.ADB_ENABLED`.

## 4. Other permissions

| Permission | Purpose |
|---|---|
| `com.neteinstein.smsredirect.permission.READ_SCAM_SIGNALS` (+ `.test` for the debug build) | Defined by SMS Toolbox (same developer) as `signature|knownSigner`. Lets Perfsentient read the time and kind of scam warnings the user chose to share there. Normal install-time grant; no declaration form. |
| `POST_NOTIFICATIONS` | Show the end-of-day report notification and live security alerts about risky new apps (runtime permission, Android 13+). |
| `READ_LOGS` / `READ_DROPBOX_DATA` (optional, development permissions) | Never requested at runtime and cannot be granted from the phone. Power users can grant it with `adb shell pm grant` to unlock ANR / crash detection; the app only reads the package name and time of `data_app_anr` / `data_app_crash` entries from `DropBoxManager`. Everything else works without it. |
| WorkManager's `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE` (merged from the library) | Re-schedule the 15-minute sampler after a reboot. The app runs **no** long-lived foreground service of its own. |

## Policy checklist

- [ ] Package visibility declaration submitted (section 1), with the review video link.
- [ ] Store listing mentions Usage access and Notification access and why (see `text/*/full_description.txt`).
- [ ] Data safety answers match [`data-safety.md`](data-safety.md).
- [ ] Privacy policy URL set (see [`README.md`](README.md#play-console-fields-not-covered-by-a-file)).
- [ ] Not an "Accessibility API" app: Perfsentient does **not** declare an accessibility service; it only *reports*
      other apps that hold one.
