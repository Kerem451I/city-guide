# How the project works

Read this next to the code. Each section names the file to open.

## The big picture

```
 Phone (app/)                                    Laptop (server/)
 Screen -> ViewModel -> Repository -- HTTP/JSON --> Routes -> Repository -> SQLite file
                            |
                            +-> Room (favourites on the phone, for offline)
                            +-> Nominatim (address search of OpenStreetMap)
```

One sentence to remember: **the app sends requests to my Ktor server through a REST API, and the server
stores everything in an SQL database.**

## What happens when you tap a button (follow one example)

Sending a review:

1. `PlaceDetailScreen.kt`: the *Gönder* button calls `viewModel.sendReview()`.
2. `PlaceDetailViewModel` starts a coroutine, so the screen doesn't freeze while waiting, and calls
   `repository.addReview(...)`.
3. `data/Repository.kt` calls `api.addReview(...)`.
4. `data/Api.kt`: Retrofit turns it into `POST /places/5/reviews` with JSON like `{"rating":5,"comment":"Harika"}`.
   The interceptor adds the login token.
5. On the server, `Routes.kt` checks the token, the rating (1–5) and the comment.
6. The server's `Repository.kt` saves it with SQL and returns all reviews of the place.
7. Back in the ViewModel, `reviews = ...` changes the state, and Compose redraws the list by itself.

Every other action follows the same path.

## The app, file by file

| File | What it does |
|---|---|
| `CityGuideApp.kt` | Starts first. Creates the Repository and the database once for the whole app. |
| `MainActivity.kt` | The only Activity. Nobody logged in: shows `AuthScreen`. Otherwise: the map, with navigation to the other screens. |
| `data/Models.kt` | The data classes: `Place`, `Review`, ... |
| `data/Api.kt` | Retrofit: the list of server addresses. Also the Nominatim address search. |
| `data/Session.kt` | Remembers the login token in SharedPreferences. |
| `data/LocalDatabase.kt` | Room: the `favorites` table on the phone. |
| `data/Repository.kt` | Decides whether data comes from the server or from the phone. |
| `data/LocationTracker.kt` | Reads the GPS with Android's `LocationManager`. |
| `ui/OsmMap.kt` | The OpenStreetMap map, the pins and the blue dot. |
| `ui/Category.kt` | The categories with their icon and colour. |
| `ui/Components.kt` | Shared pieces: place card, stars, sharing, directions. |

### The five screens

1. **AuthScreen**: login and register. The password rules are checked by the server.
2. **ExploreMapScreen**: the map starts at the GPS position. The chips and the search text filter the list
   `visiblePlaces`, and the map draws a pin for each place in it. Tapping a pin sets `selectedId`, which shows
   the summary card. If the search key is pressed and no place matches, the text is searched as an address.
3. **PlaceDetailScreen**: photos (swipe), rating, hours, address, *Yol Tarifi Al*, reviews and the review form.
4. **AddPlaceScreen**: tap the map or use *Mevcut Konumumu Kullan*. The address is filled in from the point.
   Concerts and exhibitions also need a date. The same screen edits an existing place.
5. **SavedPlacesScreen**: *Favoriler* comes from the phone's database and works offline.
   *Eklediklerim* shows your own places with edit and delete.

## The server, file by file

| File | What it does |
|---|---|
| `Application.kt` | `main()`: starts the server on port 8080 and connects the parts. |
| `Routes.kt` | The REST API: which address does what, and who may do it. |
| `Auth.kt` | Creates and checks the login tokens (JWT). |
| `Repository.kt` | All SQL queries. |
| `Database.kt` | Opens the SQLite file and creates the tables. |
| `SeedData.kt` | The ready-made users, places, events and reviews. |

### Tables

| Table | Contents |
|---|---|
| `users` | username and password hash |
| `places` | places **and** events; an event has an `event_date`; `owner_id` is who added it |
| `photos` | file names, many per place (the files are in `server/data/photos`) |
| `reviews` | rating and comment; one per user and place |
| `favorites` | which user saved which place |

## Where each requirement is in the code

| Requirement | Where |
|---|---|
| Map library + GPS | `OsmMap.kt`, `LocationTracker.kt` |
| Different pin icons | `Category.kt`, `pinIcon()` in `OsmMap.kt` |
| Opens directions in Google Maps | `openDirections()` in `Components.kt` |
| Back-end | `server/` |
| Ready-made data | `SeedData.kt` |
| Rotation | the ViewModel in each screen file, and `rememberSaveable` |
| RecyclerView or similar | `LazyColumn` in the nearby list, reviews and saved places |
| Implicit intent, sharing data | `shareText()` in `Components.kt` (share a place or your location) |
| At least 5 screens | the five screens above |

## Questions you may be asked

**Why doesn't rotating lose the data?** Rotation destroys and recreates the Activity. The ViewModel survives it,
and the data is in the ViewModel. Small things such as the open tab use `rememberSaveable`. The map
position is in `MapCamera`, which is also in the ViewModel.

**Where is the RecyclerView?** The app uses Jetpack Compose. Its version of RecyclerView is `LazyColumn`:
it also creates only the rows that are visible. The assignment allows a similar widget.

**What is an implicit intent?** We say what we want ("share this text", "show directions") without naming a screen,
and Android offers the apps that can do it. An explicit intent names the exact class to open.
The first directions attempt asks for the Google Maps app; if it is missing, any map app or the browser is used.

**How does login work?** The server compares the password with a BCrypt hash, never with a stored password. It then
returns a signed token containing the user id. The app sends the token with every request. It is valid for 30 days.

**Why can't I delete somebody else's place?** The app only shows the buttons for your own places, and the server
checks again in `findOwnPlace()`. The server's check matters, because anyone could send a request without the app.

**What works offline?** The favourites list, and the details of a favourite (without reviews), come from Room. Photos and
map tiles that were opened before usually still show, because the libraries keep a copy.
Adding or changing something needs the server.

**Why SQLite?** It is a real SQL database in a single file, so there is nothing to install. Only the server opens the file.
For many users at once, a separate database server such as PostgreSQL would be better.

**What are Flow and mutableStateOf?** Both hold a value that the screen watches. When the value changes, Compose
redraws the parts that use it. `Flow` is used where data arrives over time: GPS and the favourites table.

**What is a suspend function?** A function that can wait (for example for the server) without blocking the screen.
It runs in a coroutine, started here with `viewModelScope.launch`.

**Why 10.0.2.2?** Inside the emulator, `localhost` means the emulator itself. 10.0.2.2 is the laptop.

**How do you stop SQL injection?** Every value is passed as a `?` parameter, never added to the SQL text (`Database.kt`).

## Try changing something yourself

These small changes are good practice before the presentation:

- Add a category: one line in `Category.kt`, one in `strings.xml`, one in `CATEGORIES` in `Routes.kt`.
- Change the app's colours in `Theme.kt`.
- Add a place to `SeedData.kt` and start over with fresh data.
