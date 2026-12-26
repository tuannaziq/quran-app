# Quran

A Quran app for Android with live verse highlighting, exact prayer times, reminders, a Qibla finder and an Islamic calendar. In English, Sinhala and Tamil.

Built by Tuan Naziq Abdeen with Claude.

**Status:** test build. The Sinhala and Tamil menus are drafts and still need checking by fluent speakers.

## Sources
* **Arabic text:** Hafs, King Fahd Complex encoding. Every build checks it against a recorded fingerprint and against QuranEnc.com.
* **Translations and Sinhala and Tamil surah names:** [QuranEnc.com](https://quranenc.com), used word for word. Saheeh International, Rowwad Translation Center (Sinhala) and Omar Sharif (Tamil).
* **Recitation and verse timings:** [quran.com](https://quran.com) and QuranicAudio. A'udhu billah from EveryAyah.
* **Prayer times in Sri Lanka:** All Ceylon Jamiyyathul Ulama timetable. This is an independent app, not an official ACJU app.
* **Hijri dates in Sri Lanka:** `hijri/sri-lanka.json`, updated after each announced moon sighting. Months not yet announced are marked expected.
* **Fonts:** Amiri, Figtree and Noto Sans, under the SIL Open Font License (see `licenses`).

## Building
Push to a branch whose name starts with `v`. GitHub fetches and checks the data, builds the app, tests it on a virtual phone and adds the APK to Releases. If any check fails, nothing is released.

Test builds are signed with the public key in `app/test-only.keystore` and use their own package name. The final app will use a private key.

Found a mistake in a verse, translation or prayer time? Please open an issue.
