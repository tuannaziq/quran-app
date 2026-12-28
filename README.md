# Quran

**For Android phones only, for now. It does not work on iPhone.**

A Quran app in English, Sinhala and Tamil. Listen with each verse highlighted as it is recited, see exact prayer times for where you are, hear the athaan, find the Qibla and follow the Islamic calendar.

No ads and no account. Built by Tuan Naziq Abdeen with Claude.

<p>
<img src="docs/mini.png" width="190" alt="Surah list with playback controls">
<img src="docs/prayers.png" width="190" alt="Prayer times">
<img src="docs/calendar.png" width="190" alt="Islamic calendar">
<img src="docs/qibla.png" width="190" alt="Qibla finder">
</p>

## Download
Get the APK from the [latest release](https://github.com/tuannaziq/quran-app/releases/latest). Open it on your phone, allow installing from your browser or file manager if asked, then tap Install. It needs Android 8 or newer.

> **Still being checked.** The Sinhala and Tamil menus are drafts and have not yet been checked by fluent speakers, and the Arabic text still needs a final check by a hafiz against a printed Mushaf. The Sinhala and Tamil translations of the Quran are published ones, used word for word.

## What it does
**Quran**
* Six reciters, with the verse being recited highlighted and its translation below
* English, Sinhala and Tamil translations included, and more than 120 others to download
* Plays in the background and on the lock screen, and can be downloaded to use offline
* Plays through your car's screen, if the car supports Android Auto

**Prayer**
* Prayer times for your location, using the All Ceylon Jamiyyathul Ulama timetable in Sri Lanka and the usual method for your country elsewhere
* The full athaan when your phone is on ring, or a sound, vibration or silent reminder, set for each prayer
* Iqamah times you can adjust, and a live countdown to the next prayer, also in the status bar and Samsung's Now Bar on newer phones
* Qibla finder and nearby masjids

**Every day**
* Islamic calendar with important dates
* Verse of the day, Jumu'ah reminder and a reminder to read Al-Kahf
* Duas from the Quran and authentic hadith, with their sources
* Five home screen widgets, including a big one with both dates and all prayer times

## Hijri calendar updates
In Sri Lanka each new Hijri month follows the announced moon sighting. If the announcement changes a date, the calendar is updated online at the end of the month and the app picks it up by itself, with no new install. Months that have not been announced are marked as expected.

If an update seems to be missing, or you have a concern about anything in the app, please ask.

## Questions and mistakes
Please [open an issue](https://github.com/tuannaziq/quran-app/issues). If it is about a verse, translation or prayer time, include the surah and verse, or the place and date.

## Using it on your car's screen
Many newer cars can show phone apps on their built in screen. On Android phones this is called Android Auto, and it lets you choose a surah or reciter without touching your phone. In any other car, you can still play through Bluetooth like any audio.

Apps from outside the Play Store are hidden on the car screen at first. To show this one:
1. On your phone, open the Android Auto settings and tap **Version and permission info** ten times.
2. Open the three dot menu, choose **Developer settings** and turn on **Unknown sources**.
3. Reconnect to the car.

## Privacy
The app has no tracking and no account. Your location is saved on your phone and used in two other places: your phone's own location service looks up the name of your town, and OpenStreetMap's search service receives it when you open the nearby masjid list.

## Sources
* **Arabic text:** Hafs, King Fahd Complex encoding. Every build checks it against a recorded fingerprint and against QuranEnc.com.
* **Translations and Sinhala and Tamil surah names:** [QuranEnc.com](https://quranenc.com), used word for word. Saheeh International, Rowwad Translation Center (Sinhala) and Omar Sharif (Tamil).
* **Recitation and verse timings:** [quran.com](https://quran.com) and QuranicAudio. A'udhu billah from EveryAyah.
* **Everyday duas:** [HadeethEnc.com](https://hadeethenc.com), full hadith with source and grade.
* **Athaan:** recited by Ahmed Al-Kourdi, and for Fajr by Ahmed Nawaf Al-Majlad. Both were published by [IslamWeb](https://www.islamweb.net), which allows its material to be used without profit if it is named as the source ([fatwa 379009](https://www.islamweb.net/en/fatwa/379009/)). The volume was levelled and nothing else was changed. The recordings remain the property of IslamWeb and the reciters, and may not be used commercially.
* **Nearby masjids:** © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors.
* **Prayer times in Sri Lanka:** All Ceylon Jamiyyathul Ulama timetable. This is an independent app, not an official ACJU app.
* **Hijri dates in Sri Lanka:** `hijri/sri-lanka.json`, updated after each announced moon sighting. Months not yet announced are marked expected.
* **Fonts:** Amiri, Figtree and Noto Sans, under the SIL Open Font License (see `licenses`).

## Building
Push to a branch whose name starts with `v`. GitHub fetches and checks the data, builds the app, tests it on a virtual phone and adds the APK to Releases. If any check fails, nothing is released.

The app is currently signed with the public key in `app/test-only.keystore`, so only install the app from this page. A later version will move to a private key, and will need a fresh install.
