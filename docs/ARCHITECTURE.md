# Architecture
Java + XML, minSdk 24, package com.example.pawpoint. Single module. Keep the project's current Gradle versions.

## Packages
ui/ (auth, home, explore, guide, community, pets), adapter/, data/local/, data/remote/, data/repo/, model/, notify/, util/

## Libraries (free)
Material Components, RecyclerView, ViewPager2, Firebase Auth + Firestore (free Spark plan, no Storage, no Cloud Functions), osmdroid, Retrofit + Gson, ML Kit text recognition (bundled), WorkManager, Lottie.

## Local storage
SharedPreferences: onboarding done, city, saved filters, theme.
SQLite (SQLiteOpenHelper), each syncable row has a cloud id and updatedAt:
- places(id, name, category, lat, lng, address, phone, whatsapp, is24h, source, ownerUid)
- favourites(placeId)
- pets(id, name, type, breed, birthDate, photoUri)
- reminders(id, petId, title, dueDate, repeatDays, done)
- expenses(id, petId, label, amount, date)
- checklist(itemKey, done)

## Firestore
users/{uid}, users/{uid}/pets, /reminders, /expenses (owner only)
places/{id}, prices/{id} (signed-in read; creator may edit or delete)
posts/{id}, posts/{id}/comments/{id}, posts/{id}/likes/{uid}, posts/{id}/reports/{uid}

## Security rules (required, not optional)
Deny by default. One like and one report per user. Counts change by exactly 1, only together with the matching like/report document. Users cannot set vetVerified or edit others' content. Do not leave test mode on.

## Web services
Overpass API for places (amenity=veterinary, amenity=animal_shelter, shop=pet). Test the queries in Postman and save the collection in postman/.
OpenStreetMap coverage in Pakistan may be thin, so keep user submissions. Do not fabricate places, phone numbers or WhatsApp numbers; hide unavailable contact actions instead. There is no built-in fictional place seed (removed in SQLite v4).
Follow OSM usage policies: identify the app in the User-Agent, show attribution, cache, no bulk tile downloads.

## Other
WebView screen (back button, progress bar, error state) for animal welfare pages or the owner's own website.
Reminders: WorkManager; day-level timing, so no exact-alarm permission. Ask for notification permission on Android 13+.
google-services.json comes from the owner's Firebase project.
