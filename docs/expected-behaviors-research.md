# Expected behaviours: research behind the "Suggested to ignore" list

Some well-known apps need access that Perfsentient flags on any other app: an SMS app reads your texts, a watch app reads
your notifications and runs all night. Perfsentient still reports them (a package name can be copied by a fake app) but
suggests ignoring just those behaviours, with a reminder to check it is the real app.

- Code: [`ExpectedBehaviorCatalog`](../core/domain/src/main/kotlin/org/neteinstein/perfsentient/core/domain/expected/ExpectedBehaviorCatalog.kt).
- Research date: December 2026. Every package name was checked against the listing linked below (Google Play, F-Droid) or, for
  apps not in a store, the project's own page.

## Safety rules

- Only behaviours listed for the app's role are suggested. Installing from outside a store, impersonation, scam-link installs,
  remote access, device admin and "can install apps" are never suggested for any role (a unit test checks this).
- An app with an *impersonation* or *scam-link install* finding gets no suggestion at all: it may be a fake using the real
  package name.
- Nothing is ignored automatically. The user taps "Ignore" per behaviour, or "Ignore suggested" in the Apps tab.

## SMS apps (`SMS_APP`)

An SMS app must read and receive texts (`READ_SMS`/`RECEIVE_SMS`) to work: that is the "Can read your codes" finding. It also receives messages around the clock, so battery exemptions and service restarts are normal. Android documents the SMS role in [RoleManager](https://developer.android.com/reference/android/app/role/RoleManager#ROLE_SMS).

| App | Package | Source |
|---|---|---|
| SMS Toolbox | `com.neteinstein.smsredirect` | [Project page](https://github.com/neteinstein/SMS-Redirect/releases/latest) |
| Google Messages | `com.google.android.apps.messaging` | [Play listing](https://play.google.com/store/apps/details?id=com.google.android.apps.messaging) |
| AOSP / Xiaomi Messaging | `com.android.mms` | [Project page](https://android.googlesource.com/platform/packages/apps/Mms/) |
| Textra SMS | `com.textra` | [Play listing](https://play.google.com/store/apps/details?id=com.textra) |
| Fossify Messages | `org.fossify.messages` | [Play listing](https://play.google.com/store/apps/details?id=org.fossify.messages) |
| QUIK / QKSMS | `com.moez.QKSMS` | [Play listing](https://play.google.com/store/apps/details?id=com.moez.QKSMS) |
| Simple SMS Messenger | `com.simplemobiletools.smsmessenger` | [Play listing](https://play.google.com/store/apps/details?id=com.simplemobiletools.smsmessenger) |
| SMS Organizer | `com.microsoft.android.smsorganizer` | [Play listing](https://play.google.com/store/apps/details?id=com.microsoft.android.smsorganizer) |

## Watch and fitness companions (`WATCH_COMPANION`)

Companion apps mirror phone notifications to the watch, which needs notification access ([NotificationListenerService](https://developer.android.com/reference/android/service/notification/NotificationListenerService)), and sync all day and night over Bluetooth through a foreground service ([companion device manager](https://developer.android.com/develop/connectivity/bluetooth/companion-device-pairing)).

| App | Package | Source |
|---|---|---|
| Wear OS by Google | `com.google.android.wearable.app` | [Play listing](https://play.google.com/store/apps/details?id=com.google.android.wearable.app) |
| Google Pixel Watch | `com.google.android.apps.wear.companion` | [Play listing](https://play.google.com/store/apps/details?id=com.google.android.apps.wear.companion) |
| Galaxy Wearable | `com.samsung.android.app.watchmanager` | [Play listing](https://play.google.com/store/apps/details?id=com.samsung.android.app.watchmanager) |
| Garmin Connect | `com.garmin.android.apps.connectmobile` | [Play listing](https://play.google.com/store/apps/details?id=com.garmin.android.apps.connectmobile) |
| Fitbit | `com.fitbit.FitbitMobile` | [Play listing](https://play.google.com/store/apps/details?id=com.fitbit.FitbitMobile) |
| Zepp (Amazfit) | `com.huami.watch.hmwatchmanager` | [Play listing](https://play.google.com/store/apps/details?id=com.huami.watch.hmwatchmanager) |
| Mi Fitness | `com.xiaomi.wearable` | [Play listing](https://play.google.com/store/apps/details?id=com.xiaomi.wearable) |
| Withings | `com.withings.wiscale2` | [Play listing](https://play.google.com/store/apps/details?id=com.withings.wiscale2) |
| Polar Flow | `fi.polar.polarflow` | [Play listing](https://play.google.com/store/apps/details?id=fi.polar.polarflow) |

## Phone-to-computer links (`PHONE_LINK`)

These apps show phone notifications and texts on a computer, so they read notifications and keep a background connection.

| App | Package | Source |
|---|---|---|
| Link to Windows | `com.microsoft.appmanager` | [Play listing](https://play.google.com/store/apps/details?id=com.microsoft.appmanager) |
| KDE Connect | `org.kde.kdeconnect_tp` | [Play listing](https://play.google.com/store/apps/details?id=org.kde.kdeconnect_tp) |
| Pushbullet | `com.pushbullet.android` | [Play listing](https://play.google.com/store/apps/details?id=com.pushbullet.android) |

## Password managers (`PASSWORD_MANAGER`)

Password managers fill logins in other apps. Where an app does not support Android Autofill, they use an accessibility service and draw an overlay over the login form ([Autofill framework](https://developer.android.com/identity/autofill)).

| App | Package | Source |
|---|---|---|
| Bitwarden | `com.x8bit.bitwarden` | [Play listing](https://play.google.com/store/apps/details?id=com.x8bit.bitwarden) |
| 1Password | `com.onepassword.android` | [Play listing](https://play.google.com/store/apps/details?id=com.onepassword.android) |
| LastPass | `com.lastpass.lpandroid` | [Play listing](https://play.google.com/store/apps/details?id=com.lastpass.lpandroid) |
| Proton Pass | `proton.android.pass` | [Play listing](https://play.google.com/store/apps/details?id=proton.android.pass) |
| Dashlane | `com.dashlane` | [Play listing](https://play.google.com/store/apps/details?id=com.dashlane) |
| KeePassDX | `com.kunzisoft.keepass.free` | [Play listing](https://play.google.com/store/apps/details?id=com.kunzisoft.keepass.free) |
| KeePassDX (libre) | `com.kunzisoft.keepass.libre` | [F-Droid](https://f-droid.org/packages/com.kunzisoft.keepass.libre/) |
| Keepass2Android | `keepass2android.keepass2android` | [Play listing](https://play.google.com/store/apps/details?id=keepass2android.keepass2android) |

## Automation apps (`AUTOMATION`)

Automation apps react to notifications, screen content and time of day, so they use accessibility, notification access, overlays and a persistent background service by design.

| App | Package | Source |
|---|---|---|
| Tasker | `net.dinglisch.android.taskerm` | [Play listing](https://play.google.com/store/apps/details?id=net.dinglisch.android.taskerm) |
| MacroDroid | `com.arlosoft.macrodroid` | [Play listing](https://play.google.com/store/apps/details?id=com.arlosoft.macrodroid) |
| Automate | `com.llamalab.automate` | [Play listing](https://play.google.com/store/apps/details?id=com.llamalab.automate) |
