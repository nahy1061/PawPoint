package com.example.pawpoint.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.example.pawpoint.util.PlaceArea;

import java.util.ArrayList;
import java.util.List;

/**
 * Local SQLite data source.
 * Stage 1 (A3): places (vets, shops, shelters).
 * Stage 2: sync columns on every syncable row (cloud id, updatedAt, ownerUid, source),
 * a favourites table, and empty tables ready for pets, reminders, expenses and checklist.
 * Accounts moved to Firebase Auth, so the old local users table is removed in version 2.
 * Stage 3: places gain OpenStreetMap coordinates, WhatsApp, osm id and cached city,
 * and OpenStreetMap results are cached in the same places table (source = osm).
 * Version 4 removes the old fictional sample places now that Explore loads real
 * OpenStreetMap data and user places.
 */
public class DBHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "pawpoint.db";
    private static final int DB_VERSION = 4;

    // Special filters used by the places screens (besides the real categories)
    public static final String FILTER_FAVOURITES = "Favourites";
    public static final String FILTER_EMERGENCY = "Emergency";

    public static final String SORT_NAME = "name";
    public static final String SORT_RATING = "rating";
    public static final String SORT_DISTANCE = "distance";

    private static final String T_PLACES = "places";
    private static final String T_FAVOURITES = "favourites";
    private static final String T_PETS = "pets";
    private static final String T_REMINDERS = "reminders";
    private static final String T_EXPENSES = "expenses";
    private static final String T_CHECKLIST = "checklist";

    /** Column list shared by every place query so the cursor mapping stays in one place. */
    private static final String PLACE_COLUMNS =
            "p.id, p.name, p.category, p.address, p.phone, p.open24, p.rating, "
                    + "EXISTS(SELECT 1 FROM " + T_FAVOURITES + " f WHERE f.place_id = p.id), "
                    + "p.user_added, p.cloud_id, p.updated_at, p.owner_uid, p.source, "
                    + "p.lat, p.lng, p.whatsapp, p.osm_id, p.city";

    private static DBHelper instance;

    public static synchronized DBHelper getInstance(Context context) {
        if (instance == null) {
            instance = new DBHelper(context.getApplicationContext());
        }
        return instance;
    }

    private DBHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + T_PLACES + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "name TEXT NOT NULL, "
                + "category TEXT NOT NULL, "
                + "address TEXT, "
                + "phone TEXT, "
                + "whatsapp TEXT, "
                + "lat REAL NOT NULL DEFAULT 0, "
                + "lng REAL NOT NULL DEFAULT 0, "
                + "open24 INTEGER NOT NULL DEFAULT 0, "
                + "rating REAL NOT NULL DEFAULT 0, "
                + "user_added INTEGER NOT NULL DEFAULT 0, "
                + "cloud_id TEXT, "
                + "updated_at INTEGER NOT NULL DEFAULT 0, "
                + "owner_uid TEXT, "
                + "source TEXT NOT NULL DEFAULT '" + Place.SOURCE_SAMPLE + "', "
                + "osm_id TEXT, "
                + "city TEXT)");
        createPlaceIndexes(db);

        createStage2Tables(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            // Accounts are now in Firebase Auth.
            db.execSQL("DROP TABLE IF EXISTS users");

            // Keep existing places, add the sync columns.
            db.execSQL("ALTER TABLE " + T_PLACES + " ADD COLUMN cloud_id TEXT");
            db.execSQL("ALTER TABLE " + T_PLACES + " ADD COLUMN updated_at INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE " + T_PLACES + " ADD COLUMN owner_uid TEXT");
            db.execSQL("ALTER TABLE " + T_PLACES + " ADD COLUMN source TEXT NOT NULL DEFAULT '"
                    + Place.SOURCE_SAMPLE + "'");
            db.execSQL("UPDATE " + T_PLACES + " SET source = '" + Place.SOURCE_USER
                    + "' WHERE user_added = 1");

            createStage2Tables(db);
            // Copy old favourite flags into the new favourites table (column kept for old data).
            db.execSQL("INSERT OR IGNORE INTO " + T_FAVOURITES + " (place_id, updated_at) "
                    + "SELECT id, 0 FROM " + T_PLACES + " WHERE favourite = 1");
        }
        if (oldVersion < 3) {
            // Stage 3: new place columns. Existing rows keep safe defaults.
            db.execSQL("ALTER TABLE " + T_PLACES + " ADD COLUMN whatsapp TEXT");
            db.execSQL("ALTER TABLE " + T_PLACES + " ADD COLUMN lat REAL NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE " + T_PLACES + " ADD COLUMN lng REAL NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE " + T_PLACES + " ADD COLUMN osm_id TEXT");
            db.execSQL("ALTER TABLE " + T_PLACES + " ADD COLUMN city TEXT");
            createPlaceIndexes(db);
        }
        if (oldVersion < 4) {
            // Stage 3 follow-up: remove the fictional sample places (and their favourites).
            db.execSQL("DELETE FROM " + T_FAVOURITES + " WHERE place_id IN (SELECT id FROM "
                    + T_PLACES + " WHERE source = '" + Place.SOURCE_SAMPLE + "')");
            db.execSQL("DELETE FROM " + T_PLACES + " WHERE source = '" + Place.SOURCE_SAMPLE + "'");
        }
    }

    private void createPlaceIndexes(SQLiteDatabase db) {
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_places_osm_id ON " + T_PLACES + " (osm_id)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_places_city ON " + T_PLACES + " (city)");
    }

    /** Tables added in Stage 2. Each syncable row carries cloud id + updatedAt (+ owner). */
    private void createStage2Tables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + T_FAVOURITES + " ("
                + "place_id INTEGER PRIMARY KEY, "
                + "cloud_id TEXT, "
                + "updated_at INTEGER NOT NULL DEFAULT 0)");

        db.execSQL("CREATE TABLE IF NOT EXISTS " + T_PETS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "cloud_id TEXT, "
                + "name TEXT NOT NULL, "
                + "type TEXT, "
                + "breed TEXT, "
                + "birth_date TEXT, "
                + "photo_uri TEXT, "
                + "owner_uid TEXT, "
                + "updated_at INTEGER NOT NULL DEFAULT 0)");

        db.execSQL("CREATE TABLE IF NOT EXISTS " + T_REMINDERS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "cloud_id TEXT, "
                + "pet_id INTEGER, "
                + "title TEXT NOT NULL, "
                + "due_date INTEGER, "
                + "repeat_days TEXT, "
                + "done INTEGER NOT NULL DEFAULT 0, "
                + "owner_uid TEXT, "
                + "updated_at INTEGER NOT NULL DEFAULT 0)");

        db.execSQL("CREATE TABLE IF NOT EXISTS " + T_EXPENSES + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "cloud_id TEXT, "
                + "pet_id INTEGER, "
                + "label TEXT, "
                + "amount REAL NOT NULL DEFAULT 0, "
                + "date INTEGER, "
                + "owner_uid TEXT, "
                + "updated_at INTEGER NOT NULL DEFAULT 0)");

        db.execSQL("CREATE TABLE IF NOT EXISTS " + T_CHECKLIST + " ("
                + "item_key TEXT PRIMARY KEY, "
                + "done INTEGER NOT NULL DEFAULT 0, "
                + "updated_at INTEGER NOT NULL DEFAULT 0)");
    }

    // ----------------------------------------------------------------- places

    /**
     * List used by the old A3 screens, Favourites and Emergency.
     *
     * @param filter Place.VET / SHOP / SHELTER, or FILTER_FAVOURITES / FILTER_EMERGENCY
     * @param query  text to search in name or address (may be empty)
     * @param sortBy SORT_NAME or SORT_RATING (Emergency re-sorts by 24h + distance)
     */
    public List<Place> getPlaces(String filter, String query, String sortBy) {
        StringBuilder where = new StringBuilder("1=1");
        List<String> args = new ArrayList<>();

        if (FILTER_FAVOURITES.equals(filter)) {
            where.append(" AND EXISTS(SELECT 1 FROM ").append(T_FAVOURITES)
                    .append(" f WHERE f.place_id = p.id)");
        } else if (FILTER_EMERGENCY.equals(filter)) {
            // Stage 4: all vets, so the Emergency screen can sort 24-hour and nearest first.
            where.append(" AND p.category = ?");
            args.add(Place.VET);
        } else {
            where.append(" AND p.category = ?");
            args.add(filter);
        }

        if (query != null && !query.trim().isEmpty()) {
            where.append(" AND (p.name LIKE ? OR p.address LIKE ?)");
            String like = "%" + query.trim() + "%";
            args.add(like);
            args.add(like);
        }

        String order = SORT_RATING.equals(sortBy)
                ? "p.rating DESC, p.name COLLATE NOCASE ASC"
                : "p.name COLLATE NOCASE ASC";

        List<Place> result = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + PLACE_COLUMNS + " FROM " + T_PLACES + " p WHERE " + where
                        + " ORDER BY " + order,
                args.toArray(new String[0]))) {
            while (c.moveToNext()) {
                result.add(readPlace(c));
            }
        }
        return result;
    }

    /**
     * Stage 3 Explore list: cached OpenStreetMap rows and user-added rows that belong
     * to the chosen city. PlaceArea decides user pins by distance and legacy rows by
     * their saved city or address, so places far away (such as Lahore under Rawalpindi)
     * are not shown. The actual category, 24-hour, search and distance filtering happens
     * in PlaceFilter so it can be unit tested.
     */
    public List<Place> getExplorePlaces(String city) {
        List<Place> result = new ArrayList<>();
        if (city == null || city.trim().isEmpty()) {
            return result;
        }
        String safeCity = city.trim();
        String where = "(p.source = ? AND LOWER(TRIM(p.city)) = LOWER(?)) OR p.source = ?";
        String[] args = new String[]{Place.SOURCE_OSM, safeCity, Place.SOURCE_USER};
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + PLACE_COLUMNS + " FROM " + T_PLACES + " p WHERE " + where
                        + " ORDER BY p.name COLLATE NOCASE ASC",
                args)) {
            while (c.moveToNext()) {
                Place place = readPlace(c);
                if (PlaceArea.belongsToCity(place, safeCity)) {
                    result.add(place);
                }
            }
        }
        return result;
    }

    /** Used by sync: find the local copy of a Firestore document. */
    public Place getPlaceByCloudId(String cloudId) {
        if (cloudId == null) {
            return null;
        }
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + PLACE_COLUMNS + " FROM " + T_PLACES + " p WHERE p.cloud_id = ?",
                new String[]{cloudId})) {
            return c.moveToFirst() ? readPlace(c) : null;
        }
    }

    /** User-added places owned by this account (the rows that may sync to Firestore). */
    public List<Place> getUserPlaces(String ownerUid) {
        List<Place> result = new ArrayList<>();
        if (ownerUid == null) {
            return result;
        }
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + PLACE_COLUMNS + " FROM " + T_PLACES
                        + " p WHERE p.source = ? AND p.owner_uid = ? ORDER BY p.updated_at ASC",
                new String[]{Place.SOURCE_USER, ownerUid})) {
            while (c.moveToNext()) {
                result.add(readPlace(c));
            }
        }
        return result;
    }

    /**
     * Saves OpenStreetMap results in SQLite. Rows are matched by osm_id so a refresh
     * updates the same local row and keeps the user's favourite flag.
     *
     * @return how many rows were saved
     */
    public int cacheOsmPlaces(String city, List<Place> fetched) {
        if (fetched == null || fetched.isEmpty() || city == null || city.trim().isEmpty()) {
            return 0;
        }
        SQLiteDatabase db = getWritableDatabase();
        int saved = 0;
        db.beginTransaction();
        try {
            long now = System.currentTimeMillis();
            for (Place p : fetched) {
                if (p.getOsmId() == null || p.getOsmId().isEmpty()) {
                    continue;
                }
                p.setCity(city.trim());
                p.setSource(Place.SOURCE_OSM);
                p.setUserAdded(false);
                p.setUpdatedAt(now);
                Place existing = findOsmPlace(db, p.getOsmId());
                if (existing == null) {
                    db.insert(T_PLACES, null, toValues(p));
                } else {
                    p.setId(existing.getId());
                    db.update(T_PLACES, toValues(p), "id = ?",
                            new String[]{String.valueOf(existing.getId())});
                }
                saved++;
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return saved;
    }

    private static Place findOsmPlace(SQLiteDatabase db, String osmId) {
        try (Cursor c = db.rawQuery(
                "SELECT " + PLACE_COLUMNS + " FROM " + T_PLACES + " p WHERE p.osm_id = ? LIMIT 1",
                new String[]{osmId})) {
            return c.moveToFirst() ? readPlace(c) : null;
        }
    }

    private static Place readPlace(Cursor c) {
        return new Place(
                c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4),
                c.getString(15), c.getDouble(13), c.getDouble(14),
                c.getInt(5) == 1, c.getDouble(6), c.getInt(7) == 1, c.getInt(8) == 1,
                c.getString(9), c.getLong(10), c.getString(11), c.getString(12),
                c.getString(16), c.getString(17));
    }

    public long insertPlace(Place p) {
        return getWritableDatabase().insert(T_PLACES, null, toValues(p));
    }

    public int updatePlace(Place p) {
        return getWritableDatabase().update(T_PLACES, toValues(p), "id = ?",
                new String[]{String.valueOf(p.getId())});
    }

    public int deletePlace(long id) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(T_FAVOURITES, "place_id = ?", new String[]{String.valueOf(id)});
        return db.delete(T_PLACES, "id = ?", new String[]{String.valueOf(id)});
    }

    public void setFavourite(long id, boolean favourite) {
        ContentValues v = new ContentValues();
        v.put("place_id", id);
        v.put("updated_at", System.currentTimeMillis());
        if (favourite) {
            getWritableDatabase().insertWithOnConflict(T_FAVOURITES, null, v,
                    SQLiteDatabase.CONFLICT_REPLACE);
        } else {
            getWritableDatabase().delete(T_FAVOURITES, "place_id = ?",
                    new String[]{String.valueOf(id)});
        }
    }

    public int countFavourites() {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM " + T_FAVOURITES + " f JOIN " + T_PLACES
                        + " p ON p.id = f.place_id", null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    private static ContentValues toValues(Place p) {
        ContentValues v = new ContentValues();
        v.put("name", p.getName());
        v.put("category", p.getCategory());
        v.put("address", p.getAddress());
        v.put("phone", p.getPhone());
        v.put("whatsapp", p.getWhatsapp());
        v.put("lat", p.getLat());
        v.put("lng", p.getLng());
        v.put("open24", p.isOpen24() ? 1 : 0);
        v.put("rating", p.getRating());
        v.put("user_added", p.isUserAdded() ? 1 : 0);
        v.put("cloud_id", p.getCloudId());
        v.put("updated_at", p.getUpdatedAt());
        v.put("owner_uid", p.getOwnerUid());
        v.put("source", p.getSource() == null ? Place.SOURCE_SAMPLE : p.getSource());
        v.put("osm_id", p.getOsmId());
        v.put("city", p.getCity());
        return v;
    }
}
