# Şehir Rehberi (City Guide)

A native Android app for discovering a city. It shows places and events around you on a map. You can
log in, add your own places, write reviews with 1–5 stars, get directions and save favourites that also
work offline. The app talks to its own REST server with an SQL database. The sample data is set in
Antalya, Turkey, and the app's interface is in Turkish.

Built for a university mobile programming course.

| Map | Place details | Add a place | Favourites |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/map.png" width="200" alt="Map of Antalya with a coloured pin for each place and a card for the selected one"> | <img src="docs/screenshots/details.png" width="200" alt="Details of Hadrian's Gate with rating, address, directions button and review form"> | <img src="docs/screenshots/add-place.png" width="200" alt="Form for adding a place, with a map for choosing the location"> | <img src="docs/screenshots/saved.png" width="200" alt="List of favourite places"> |

| Part | Folder | Built with |
|---|---|---|
| Android app | `app/` | Kotlin, Jetpack Compose, osmdroid (OpenStreetMap), Retrofit, Room |
| Back-end | `server/` | Kotlin, Ktor, SQLite, JWT login |

How the code works, file by file: [docs/WALKTHROUGH.md](docs/WALKTHROUGH.md)

## How to run it

You need Android Studio (latest version). It includes Java and the emulator.

1. **Open** this folder in Android Studio (*File > Open*) and wait until the Gradle sync is finished.
2. **Start the server.** Open the *Terminal* tab at the bottom of Android Studio and run:
   - Windows: `.\gradlew.bat :server:run`
   - Mac/Linux: `./gradlew :server:run`

   It is ready when you see `Responding at http://0.0.0.0:8080`. Leave this terminal open.
   You can check it in a browser: <http://localhost:8080>. If Windows Firewall asks, allow it.
3. **Create an emulator** in *Device Manager* if you have none. Choose a system image **with Google Play**,
   so that Google Maps is there for the directions button.
4. **Put the emulator in Antalya:** press `...` next to the emulator, open *Location*, search for
   Antalya and press *Set Location*. (Otherwise the emulator thinks it is in California.)
5. **Start the app:** choose `app` at the top and press the green Run button.

If `gradlew` says that Java is not found, set `JAVA_HOME` to the `jbr` folder inside the Android Studio folder.

### Ready-made users

| Username | Password |
|---|---|
| ayse | 123456 |
| mehmet | 123456 |
| zeynep | 123456 |

### Using a real phone

The phone and the laptop must be on the same Wi-Fi. In `gradle.properties`, change `serverUrl` to the
laptop's IP address (for example `http://192.168.1.20:8080/`) and run the app again.

### Starting over with fresh data

Stop the server, delete the `server/data` folder and start the server again. The ready-made users, places
and events are created again, and the event dates are counted from that day.

### Tests

`./gradlew :server:test` starts the server with an empty database and checks login, permissions,
reviews, favourites and photo upload.

## Sample photos

The server looks for the photos of the ready-made places in `server/src/main/resources/seed_photos/`.
A place without a photo shows its category icon instead. The file names it looks for:
`hadrian_1.jpg`, `hadrian_2.jpg`, `duden_1.jpg`, `duden_2.jpg`, `hidirlik_1.jpg`, `yivli_1.jpg`,
`karaalioglu_1.jpg`, `konyaalti_1.jpg`, `perge_1.jpg`. After adding photos, start over with fresh data (above).

Suggested free photos are listed in [docs/PHOTOS.md](docs/PHOTOS.md).

The sights are real. Cafés, study places, restaurants and events marked "(örnek)" are invented examples,
and so are all reviews.

## Map data

Map and address search: © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors.
