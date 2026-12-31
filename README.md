# Kemas

A private, offline Android app for before/after cleaning photos. Take a BEFORE
photo of an area, clean it, take an AFTER photo with the BEFORE ghosted on top
for alignment, and the app shows what visibly changed: a difference overlay,
a percentage, a tally of recognized objects, and a short verdict that says
plainly what it can and cannot see.

Everything happens on the phone. The app has no internet permission, no
account, no ads, no analytics. Photos never leave the app unless you share
them yourself.

Anything you add can be deleted again. An area on the home list has a Delete,
and each check on an area's screen has one too, finished or still waiting for
its AFTER photo. Both ask first. Deleting removes the photos from the phone as
well as the record: the BEFORE photo, and the AFTER photo and its change
overlay when the check had them.

The roadmap is the [Roadmap ideas](#roadmap-ideas): one line per item, each pointing at its issue.

## Install

1. Get app-debug.apk onto the phone (send it to yourself as a WhatsApp
   document, USB cable, or Drive).
2. Tap the file. Android asks once to allow installs from that source - that
   prompt is the normal sideload flow and is fine to accept for this file.
3. If Play Protect warns or blocks: stop there and tell me the exact message.
   Do not tap through it - we look at it together first.
4. Open "Kemas" and allow the camera permission.

Updates are manual: install the newer APK the same way, over the existing
app; there is no in-app updater.

## Uninstall / recovery

Uninstalling removes the app and everything it created or stored: your
before/after photos, history, and its copy of the sample all live in
app-private storage and are excluded from Android backup and device-transfer,
so uninstalling wipes them completely.

Separate copies you made yourself are not affected and stay until you delete
them: the downloaded APK file and the source archive if you saved it.
Clearing the app's data without uninstalling resets it to the fresh sample
state.

## Privacy

Camera permission only. No INTERNET permission at all. Backup and
device-to-device transfer are disabled for app data. The bundled sample is a
generic, synthetic illustration, not a real photo of any actual place (see
NOTICE for the licenses, which keep all your rights intact).

## Research notes

- [Small speech and pose model download sizes](docs/research/small-model-sizes-whisper-yolo.md) - host-listed file sizes and configured demo routes; no speed or memory measurements.
- [Raised-hand pose-model comparison (historical, unreproduced)](docs/research/pose-models-for-raised-hand-counting-unreproduced.md) - a limited three-photo laptop test record; not a benchmark or current performance claim.
- [On-device AI on Android](docs/research/on-device-ai-on-android.md) - an exploration of model options; no phone measurements were made.
- [Soft talking ball](docs/research/soft-talking-ball.md) - a turn-taking idea, with recording explicitly optional and consent-based.

## Roadmap ideas


### What this build is


A personal test build, made for one phone (Samsung Galaxy A24).
It is a debug-signed APK installed by sideloading, not from Play Store.

Tested so far: the code compiles, its unit tests pass, and every screen has
been visually checked as a rendered preview. It has NOT yet run on a real
phone - camera, performance, and storage behavior on the actual device are
what the trial is for.

### Known limits (please read before judging it)


- The object recognizer knows the 80 general COCO categories (bottle, cup,
  bowl, chair, ...). It does NOT reliably recognize cookware or dishes; in
  ambiguous scenes the app can report "unable to assess recognized objects"
  rather than pretending.
- The verdict covers only recognized-object changes and pixel-visible change.
  It cannot see dirt, grease, dust, or hygiene, and says so next to every
  verdict.
- A dark photo scores lower regardless of mess. Good light helps.
- The streak counts real sessions only. The built-in "Kitchen sink (sample)"
  area uses a bundled generic illustration as its BEFORE and never counts toward
  the streak; attaching an AFTER to it asks for explicit confirmation first.
- **Cleaning-session pill (idea).** A BEFORE photo starts a real session: you put the phone down, clean, then come back for the AFTER shot. While an area has a BEFORE waiting for its AFTER, show an Android 16 Live Update (promoted ongoing notification): the area name and elapsed time as the status-bar chip, with one action that jumps straight to the AFTER camera. It clears when the AFTER is taken or the session is cancelled, and it never re-pings about an unfinished area later. Below Android 16 it degrades to the normal ongoing notification. Background: [Continue Reading pill](https://vanipy.com/kaji/continue-reading-pill/). Nothing built. Tracked as issue #1.
- **Coverage from the same browser run (idea).** The bombadil check proves the site does not throw;
  it does not say which lines the run touched. `tools/coverage.mjs` drives the page through its own
  file inputs and Compare button and prints the ranges V8 executed, so the next step is a gate that
  reads the figure beside the bombadil step. Tracked as issue #5.

- [#2 Coverage gate at 100%, no exclusions: JVM unit tests and the ratchet in the check list](https://github.com/irvan-putra/kemas/issues/2)
- [#5 Drive the site in a real browser before it deploys](https://github.com/irvan-putra/kemas/issues/5)
- [#6 Property-based testing on the app: Bombadil's Android driver against kemas](https://github.com/irvan-putra/kemas/issues/6)
- [#7 Mutation testing: the gate, the weekly run and the first measurement](https://github.com/irvan-putra/kemas/issues/7)

## License

AGPL-3.0: the GNU Affero General Public License, version 3 (see `LICENSE`). Declared for this repository by its owner on 2026-11-20, because the bundled YOLO models are AGPL-3.0. Other components keep their own licenses (see the "Sources and licenses" notes and `NOTICE`).

## Roadmap

- [#1 Cleaning-session pill](https://github.com/irvan-putra/kemas/issues/1)
- [#2 Coverage gate at 100%, no exclusions: JVM unit tests and the ratchet in the check list](https://github.com/irvan-putra/kemas/issues/2)
- [#6 Property-based testing on the app: Bombadil's Android driver against kemas](https://github.com/irvan-putra/kemas/issues/6)
- [#7 Mutation testing: the gate, the weekly run and the first measurement](https://github.com/irvan-putra/kemas/issues/7)
- [#8 Mutation testing: PIT on the JVM unit tests, the gate and the first measurement](https://github.com/irvan-putra/kemas/issues/8)
- [#9 Coverage red on the unit tests since d9df5cc1](https://github.com/irvan-putra/kemas/issues/9)


---

Built with AI assistance (Instinct and others). Not everything has been reviewed by Irvan.
