# Privacy Policy

**Time Tracker for Nextcloud** (this Android app) is a client for the
[Time Tracker](https://github.com/mtierltd/timetracker) app on a Nextcloud
server that you choose. Last updated: 2026-12-24.

## What the app collects

Nothing. The app has no analytics, crash reporting, advertising or tracking,
and contains no Google Play Services or Firebase code. The developer receives
no data from the app.

## Where your data goes

The app talks only to the Nextcloud server you sign in to. Your time entries,
projects, clients, tags, goals, reports and timelines are read from and written
to that server over HTTPS. What happens to the data there is governed by the
server's operator and their privacy policy.

## What is stored on your device

- **Login:** your server address, user name and an app password (created by
  Nextcloud during login, not your account password). They are stored with
  Android's Keystore-backed encryption. If you sign in through the Nextcloud
  Files app, that app holds the account and this app only keeps a reference
  to it.
- **Cache:** a copy of your projects, clients and tags, so the app opens
  quickly.
- **Settings:** display preferences, such as which timer groups are folded.

The app turns off Android backups for this data. Signing out deletes the
login and the cache; uninstalling the app deletes everything.

## Sharing

The app shares data only when you ask it to, for example when you export a
report or send a timeline by email. The file then goes to the app you pick.

## Permissions

- **Internet:** to reach your Nextcloud server.
- **Notifications:** only used to show sign-in errors from the Nextcloud
  Files app integration. The app never asks for it; you can turn it on in
  the system settings.

## Changes and contact

Changes to this policy are made in this file and are visible in its history.
For questions, open an issue at
<https://github.com/Martin-1997/nc-timetracker-android/issues>.
