# Privacy

Last updated 31 December 2026.

Medicine keeps your medicines and the log of what was taken on the phone, and has no way to
reach the network.

That is the whole policy. The rest of this page is the evidence for it, because a privacy
policy that cannot be checked is just a promise.

## Permissions

`app/src/main/AndroidManifest.xml` declares these, and no others:

- `SCHEDULE_EXACT_ALARM` — so a reminder rings at the minute it is due, not some minutes
  after.
- `RECEIVE_BOOT_COMPLETED` — an alarm does not survive a restart; this is how the next one is
  set again.
- `USE_FULL_SCREEN_INTENT` — so a reminder can fill the screen over the lock screen.
- `POST_NOTIFICATIONS` — asked for only on Android 13 and later; on Android 12, which the
  Kompakt runs, notifications are on unless you turn them off.

There is no `INTERNET` permission. Without it Android will not let the app open a network
connection, so nothing about your medicines could leave the phone through it even by
accident. There is no contacts permission either: choosing a pharmacy from Contacts hands the
app that one entry, through Android's own picker, and nothing else.

## What is stored

Everything is in one SQLite file in the app's own storage, `fukuyaku.db`, which no other app
can read and which is not backed up (`android:allowBackup="false"`): the medicines as you set
them up, and one row per dose with when it was due, whether it was taken or skipped, when it
was marked, and when its reminder rang. A few settings sit in `SharedPreferences`, all of them
in `data/Settings.kt`, plus the dark mode choice in `ui/DarkMode.kt`.

**Save a backup** (Settings → Backup and log) writes the medicines, the log and the choices on the Settings page to one JSON file you choose through the phone's own file picker, and only when you ask. **Restore from a backup** reads such a file the same way, checks all of it first, and only then replaces the medicines and log; a wrong file changes nothing.

Uninstalling the app deletes all of it. **Settings → Backup and log → Clear the log** deletes the log and keeps
the medicines.

## What leaves the app, and only when you ask

- **Share as text** and **Save as CSV**, under **Summary and sharing** on the Log tab, hand the log to an app or a folder you
  choose.
- **Call** and **Text**, on a medicine's page, open the phone's dialer or messaging app with
  the pharmacy's or the doctor's number filled in; **Put the refill in the calendar** opens Datebook's editor, and no
  other calendar app's, with the event filled in. Nothing is sent until you send it there.

## Other apps

Another app can ask for the list of medicines (names, amounts, when they are taken and the
doctor's name; not the doctor's number, the pharmacy, the supply or anything from the log). Medicine shows you the list and the asking app's name first, and hands it over only
when you press **Share** (`share/ShareMedicinesActivity.kt`). There is no way to read it
without that press. The asking app is named from the system's record of who started the
screen; when there is none, nothing can receive the list and Share is not offered.

Another app can also offer a contact as a medicine's pharmacy or doctor
(`share/SetWhoActivity.kt`). Medicine shows what is offered, with the medicines it would go to, and changes nothing until you
press **Set pharmacy** or **Set doctor**. When the system has no record of which app started
the screen, the offer is shown with no Set button.

## The lock screen

A reminder's notification follows the phone's own lock-screen setting: where the phone hides
what notifications say, it reads "A medicine is due" and nothing more.

The reminder screen is another matter. While **Settings → Screen and lock screen → Fill the screen when a reminder
rings** is on, as it is from the start, a ringing reminder fills the screen over the lock
screen with the medicine's name, amount, when it was last taken and its notes, whatever the
phone's lock-screen setting is, and anyone holding the phone can read them. Turn that setting
off to keep a reminder to its notification.

If the Glance app is installed and **Settings → Screen and lock screen → Next dose on the lock screen** is on, Medicine
hands Glance the next dose and any dose not yet marked — medicine names and times — to show on
the lock screen, where anyone holding the phone can read them. It is off until you turn it on.
It answers Glance alone, through a provider every other app is refused by
(`glance/GlanceProvider.kt`). Nothing leaves the phone.

## Not medical advice

Medicine is a record-keeping aid. It does not diagnose, treat or replace a doctor or pharmacist;
check doses and dates with them. The same words are in the app's About.

## No analytics

No crash reporting, no telemetry, no advertising identifier, no third-party SDK. The
dependency list in `app/build.gradle.kts` is AndroidX, Jetpack Compose and Mudita's MMD
component library, and nothing else.

## Checking for yourself

```
aapt2 dump badging app-release.apk | grep uses-permission
```

That prints every permission the built app actually carries.

Besides the four above it prints one more:

```
uses-permission: name='com.wanderwildwood.fukuyaku.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'
```

That one is not a permission in the sense you care about. AndroidX defines it automatically
for every app; it is a signature-level permission scoped to this package, which only this app
can hold, and it grants access to nothing.

<!-- shared-about privacy section -->
## Who we are

Medicine is made by wander wildwood, an independent developer: one person, not a company. wander wildwood is the data controller for anything the app itself handles, and that is very little. Medicine keeps what you put in it on your phone and sends nothing to the developer, so the developer holds no data about you.

## How to contact us

Write to email@wanderthe.dev about your data, this policy or anything else. The same address is in the app, under About.

## Your rights

If you are in the EU, the EEA or the UK, the GDPR gives you the right to:

- see the personal data held about you (access)
- have it corrected (rectification) or deleted (erasure)
- limit how it is used (restriction)
- object to its use (objection)
- get a copy to take elsewhere (portability)
- withdraw your consent at any time, where something rests on it
- complain to a data protection supervisory authority, for example the one where you live

Similar laws elsewhere, such as the CCPA in California, give you the right to know, delete and correct, and to opt out of the sale or sharing of your data. Nothing from Medicine is sold or shared.

Since Medicine keeps what it stores only on your phone, you can exercise most of these rights yourself: edit or delete a medicine in the app, take a dose out of the log or clear the whole log in Settings, save a copy of it all with Save a backup, clear the app's data in Android's settings, or uninstall the app, which deletes all of it. For anything you cannot do yourself, write to the address above.
<!-- /shared-about privacy section -->

<!-- shared-about legal section -->
## Legal basis (EU / EEA and UK)

The app gives the developer no personal data, so the developer needs no legal basis for it under the GDPR. What the app does on this phone, it does for you and for your own use.

## How long data is kept

What the app keeps on this phone stays until you delete it, clear the app's data in Android's settings or uninstall the app. Anything saved, shared or synced outside the app stays there until it is removed there.

## Dark mode

When Home, the author's launcher, is on the phone, the app follows its dark mode switch. It asks Home only whether dark mode is on, and the answer stays on the phone.
<!-- /shared-about legal section -->
