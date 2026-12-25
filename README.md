# Hair Loss Tracker for Android

The Android app of [HairLossCompare](https://hairlosscompare.com): is your hair loss treatment working? Hair changes too slowly to see in the mirror, so the app keeps one matching photo a month.

- **Photos**: the first photo shows faintly over the camera, so every new one is from the same spot. Slide between any two, or let someone pick the fuller one without seeing the dates.
- **Today**: which month a treatment can be judged, from its label and its trials, each figure with its source.
- **Shedding**: a 60-second comb count, drawn as a line over the months.
- **Prices**: what US sellers ask for FDA-approved finasteride, minoxidil, dutasteride and spironolactone, and for FDA-cleared laser caps.

Kotlin and Jetpack Compose, Android 8 and later. No account, no ads, no tracking: photos and notes stay on the phone. It is not a medical device, does not diagnose and gives no medical advice.

## The reading and the prices

`app/src/main/assets/engine.js` is the website's own reading code, bundled by `scripts/engine.sh` in the site's workspace and run in [Rhino](https://github.com/mozilla/rhino), a script engine written in Java. `assets/prices.json` is a copy of the public price file, `https://hairlosscompare.com/api/v1/tracker/android`, which the app reads again when there is a connection.

## Build

`gradle assembleDebug` with Gradle 9.9 and JDK 21. Every push runs the tests, builds the release, walks through it on two emulators (`scripts/walk.py`) and keeps the unsigned bundle and the pictures as a release.
