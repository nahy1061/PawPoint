package com.example.pawpoint.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.example.pawpoint.model.Expense;
import com.example.pawpoint.model.Pet;
import com.example.pawpoint.model.Reminder;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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
 * Stage 6 adds CRUD for the pet, reminder and expense tables created in version 2.
 * Stage 7 uses the checklist table created in version 2 for Guide tick boxes.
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
     * Stage 5 Explore pool: every cached OpenStreetMap row and every user-added row.
     * Explore then applies the pure-Java radius / city-browse rules in PlaceArea and
     * the category, 24-hour, search and sort rules in PlaceFilter. Returning all rows
     * here lets one cached OSM row be reused when the user moves or changes radius.
     */
    public List<Place> getExplorePlaces() {
        List<Place> result = new ArrayList<>();
        String where = "p.source = ? OR p.source = ?";
        String[] args = new String[]{Place.SOURCE_OSM, Place.SOURCE_USER};
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + PLACE_COLUMNS + " FROM " + T_PLACES + " p WHERE " + where
                        + " ORDER BY p.name COLLATE NOCASE ASC",
                args)) {
            while (c.moveToNext()) {
                result.add(readPlace(c));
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
     * The city label is the nearest detected city (or the browsed city) for this fetch.
     *
     * @return how many rows were saved
     */
    public int cacheOsmPlaces(String cityLabel, List<Place> fetched) {
        if (fetched == null || fetched.isEmpty()
                || cityLabel == null || cityLabel.trim().isEmpty()) {
            return 0;
        }
        String safeCity = cityLabel.trim();
        SQLiteDatabase db = getWritableDatabase();
        int saved = 0;
        db.beginTransaction();
        try {
            long now = System.currentTimeMillis();
            for (Place p : fetched) {
                if (p.getOsmId() == null || p.getOsmId().isEmpty()) {
                    continue;
                }
                p.setCity(safeCity);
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

    // ------------------------------------------------------ Stage 6: pets

    /** All pets owned by the signed-in account, sorted by name. */
    public List<Pet> getPets(String ownerUid) {
        List<Pet> result = new ArrayList<>();
        if (ownerUid == null || ownerUid.isEmpty()) {
            return result;
        }
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id, cloud_id, name, type, breed, birth_date, photo_uri, owner_uid, updated_at "
                        + "FROM " + T_PETS + " WHERE owner_uid = ? "
                        + "ORDER BY name COLLATE NOCASE ASC, id ASC",
                new String[]{ownerUid})) {
            while (c.moveToNext()) {
                result.add(readPet(c));
            }
        }
        return result;
    }

    /** One pet, only when it belongs to this account. */
    public Pet getPet(long id, String ownerUid) {
        if (ownerUid == null || ownerUid.isEmpty()) {
            return null;
        }
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id, cloud_id, name, type, breed, birth_date, photo_uri, owner_uid, updated_at "
                        + "FROM " + T_PETS + " WHERE id = ? AND owner_uid = ? LIMIT 1",
                new String[]{String.valueOf(id), ownerUid})) {
            return c.moveToFirst() ? readPet(c) : null;
        }
    }

    public int countPets(String ownerUid) {
        if (ownerUid == null || ownerUid.isEmpty()) {
            return 0;
        }
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM " + T_PETS + " WHERE owner_uid = ?",
                new String[]{ownerUid})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    public long insertPet(Pet pet) {
        if (pet.getUpdatedAt() <= 0) {
            pet.setUpdatedAt(System.currentTimeMillis());
        }
        long id = getWritableDatabase().insert(T_PETS, null, petValues(pet));
        if (id >= 0) {
            pet.setId(id);
        }
        return id;
    }

    public int updatePet(Pet pet) {
        if (pet.getUpdatedAt() <= 0) {
            pet.setUpdatedAt(System.currentTimeMillis());
        }
        return getWritableDatabase().update(T_PETS, petValues(pet),
                "id = ? AND owner_uid = ?",
                new String[]{String.valueOf(pet.getId()), pet.getOwnerUid()});
    }

    /** Deleting a pet also removes its reminders and expenses on this phone. */
    public int deletePet(long id, String ownerUid) {
        if (ownerUid == null || ownerUid.isEmpty()) {
            return 0;
        }
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            int deleted = db.delete(T_PETS, "id = ? AND owner_uid = ?",
                    new String[]{String.valueOf(id), ownerUid});
            if (deleted > 0) {
                db.delete(T_REMINDERS, "pet_id = ? AND owner_uid = ?",
                        new String[]{String.valueOf(id), ownerUid});
                db.delete(T_EXPENSES, "pet_id = ? AND owner_uid = ?",
                        new String[]{String.valueOf(id), ownerUid});
            }
            db.setTransactionSuccessful();
            return deleted;
        } finally {
            db.endTransaction();
        }
    }

    private static ContentValues petValues(Pet pet) {
        ContentValues v = new ContentValues();
        v.put("cloud_id", pet.getCloudId());
        v.put("name", pet.getName());
        v.put("type", pet.getType());
        v.put("breed", emptyToNull(pet.getBreed()));
        v.put("birth_date", emptyToNull(pet.getBirthDate()));
        v.put("photo_uri", emptyToNull(pet.getPhotoUri()));
        v.put("owner_uid", pet.getOwnerUid());
        v.put("updated_at", pet.getUpdatedAt());
        return v;
    }

    private static Pet readPet(Cursor c) {
        Pet pet = new Pet();
        pet.setId(c.getLong(0));
        pet.setCloudId(c.isNull(1) ? null : c.getString(1));
        pet.setName(nullToEmpty(c.getString(2)));
        pet.setType(nullToEmpty(c.getString(3)));
        pet.setBreed(nullToEmpty(c.getString(4)));
        pet.setBirthDate(nullToEmpty(c.getString(5)));
        pet.setPhotoUri(nullToEmpty(c.getString(6)));
        pet.setOwnerUid(nullToEmpty(c.getString(7)));
        pet.setUpdatedAt(c.getLong(8));
        return pet;
    }

    // -------------------------------------------------- Stage 6: reminders

    private static final String REMINDER_COLUMNS =
            "id, cloud_id, pet_id, title, due_date, repeat_days, done, owner_uid, updated_at";

    /** Active reminders first (soonest first), then completed reminders. */
    public List<Reminder> getRemindersForPet(String ownerUid, long petId) {
        List<Reminder> result = new ArrayList<>();
        if (ownerUid == null || ownerUid.isEmpty()) {
            return result;
        }
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + REMINDER_COLUMNS + " FROM " + T_REMINDERS
                        + " WHERE owner_uid = ? AND pet_id = ? "
                        + "ORDER BY done ASC, due_date ASC, id ASC",
                new String[]{ownerUid, String.valueOf(petId)})) {
            while (c.moveToNext()) {
                result.add(readReminder(c));
            }
        }
        return result;
    }

    /** The next incomplete reminder for Home, earliest due date first. */
    public Reminder getNextReminder(String ownerUid) {
        if (ownerUid == null || ownerUid.isEmpty()) {
            return null;
        }
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + REMINDER_COLUMNS + " FROM " + T_REMINDERS
                        + " WHERE owner_uid = ? AND done = 0 "
                        + "ORDER BY due_date ASC, id ASC LIMIT 1",
                new String[]{ownerUid})) {
            return c.moveToFirst() ? readReminder(c) : null;
        }
    }

    /** All incomplete reminders across all pets, nearest due date first, for Home's deck. */
    public List<Reminder> getActiveReminders(String ownerUid) {
        List<Reminder> result = new ArrayList<>();
        if (ownerUid == null || ownerUid.isEmpty()) {
            return result;
        }
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + REMINDER_COLUMNS + " FROM " + T_REMINDERS
                        + " WHERE owner_uid = ? AND done = 0 "
                        + "ORDER BY due_date ASC, id ASC",
                new String[]{ownerUid})) {
            while (c.moveToNext()) {
                result.add(readReminder(c));
            }
        }
        return result;
    }

    /** Every reminder across all pets: active first by due date, completed last. */
    public List<Reminder> getAllReminders(String ownerUid) {
        List<Reminder> result = new ArrayList<>();
        if (ownerUid == null || ownerUid.isEmpty()) {
            return result;
        }
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + REMINDER_COLUMNS + " FROM " + T_REMINDERS
                        + " WHERE owner_uid = ? "
                        + "ORDER BY done ASC, due_date ASC, id ASC",
                new String[]{ownerUid})) {
            while (c.moveToNext()) {
                result.add(readReminder(c));
            }
        }
        return result;
    }

    public Reminder getReminder(long id) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + REMINDER_COLUMNS + " FROM " + T_REMINDERS + " WHERE id = ? LIMIT 1",
                new String[]{String.valueOf(id)})) {
            return c.moveToFirst() ? readReminder(c) : null;
        }
    }

    /** Pending future reminders used after reboot/time changes. */
    public List<Reminder> getPendingRemindersAfter(long after) {
        List<Reminder> result = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + REMINDER_COLUMNS + " FROM " + T_REMINDERS
                        + " WHERE done = 0 AND due_date > ? ORDER BY due_date ASC",
                new String[]{String.valueOf(after)})) {
            while (c.moveToNext()) {
                result.add(readReminder(c));
            }
        }
        return result;
    }

    public long insertReminder(Reminder reminder) {
        if (reminder.getUpdatedAt() <= 0) {
            reminder.setUpdatedAt(System.currentTimeMillis());
        }
        long id = getWritableDatabase().insert(T_REMINDERS, null, reminderValues(reminder));
        if (id >= 0) {
            reminder.setId(id);
        }
        return id;
    }

    public int updateReminder(Reminder reminder) {
        if (reminder.getUpdatedAt() <= 0) {
            reminder.setUpdatedAt(System.currentTimeMillis());
        }
        return getWritableDatabase().update(T_REMINDERS, reminderValues(reminder),
                "id = ? AND owner_uid = ?",
                new String[]{String.valueOf(reminder.getId()), reminder.getOwnerUid()});
    }

    public int deleteReminder(long id, String ownerUid) {
        if (ownerUid == null || ownerUid.isEmpty()) {
            return 0;
        }
        return getWritableDatabase().delete(T_REMINDERS, "id = ? AND owner_uid = ?",
                new String[]{String.valueOf(id), ownerUid});
    }

    private static ContentValues reminderValues(Reminder reminder) {
        ContentValues v = new ContentValues();
        v.put("cloud_id", reminder.getCloudId());
        v.put("pet_id", reminder.getPetId());
        v.put("title", reminder.getTitle());
        v.put("due_date", reminder.getDueDate());
        v.put("repeat_days", reminder.getRepeatDays());
        v.put("done", reminder.isDone() ? 1 : 0);
        v.put("owner_uid", reminder.getOwnerUid());
        v.put("updated_at", reminder.getUpdatedAt());
        return v;
    }

    private static Reminder readReminder(Cursor c) {
        Reminder reminder = new Reminder();
        reminder.setId(c.getLong(0));
        reminder.setCloudId(c.isNull(1) ? null : c.getString(1));
        reminder.setPetId(c.getLong(2));
        reminder.setTitle(nullToEmpty(c.getString(3)));
        reminder.setDueDate(c.getLong(4));
        reminder.setRepeatDays(nullToEmpty(c.getString(5)));
        reminder.setDone(c.getInt(6) == 1);
        reminder.setOwnerUid(nullToEmpty(c.getString(7)));
        reminder.setUpdatedAt(c.getLong(8));
        return reminder;
    }

    // ------------------------------------------------- Stage 7: checklist

    /**
     * Keys of every Guide checklist item that is currently ticked.
     * unchecked rows (done = 0) are left out, which keeps the UI binding simple.
     */
    public Set<String> getDoneChecklistKeys() {
        Set<String> done = new HashSet<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT item_key FROM " + T_CHECKLIST + " WHERE done = 1", null)) {
            while (c.moveToNext()) {
                String key = c.getString(0);
                if (key != null && !key.isEmpty()) {
                    done.add(key);
                }
            }
        }
        return done;
    }

    /** Saves one tick box. item_key is the primary key, so replace an older row safely. */
    public void setChecklistDone(String itemKey, boolean done) {
        if (itemKey == null || itemKey.trim().isEmpty()) {
            return;
        }
        ContentValues values = new ContentValues();
        values.put("item_key", itemKey.trim());
        values.put("done", done ? 1 : 0);
        values.put("updated_at", System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict(
                T_CHECKLIST, null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    /** Clears the first-week and plan ticks for one pet type only. */
    public int clearChecklistForType(String petType) {
        if (petType == null || petType.trim().isEmpty()) {
            return 0;
        }
        String safeType = petType.trim();
        return getWritableDatabase().delete(T_CHECKLIST,
                "item_key LIKE ? OR item_key LIKE ?",
                new String[]{"first_week:" + safeType + ":%", "plan:" + safeType + ":%"});
    }

    // --------------------------------------------------- Stage 6: expenses

    private static final String EXPENSE_COLUMNS =
            "id, cloud_id, pet_id, label, amount, date, owner_uid, updated_at";

    /** Expenses for one pet inside [startInclusive, endExclusive), newest first. */
    public List<Expense> getExpensesForPetMonth(String ownerUid, long petId,
                                                long startInclusive, long endExclusive) {
        List<Expense> result = new ArrayList<>();
        if (ownerUid == null || ownerUid.isEmpty()) {
            return result;
        }
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + EXPENSE_COLUMNS + " FROM " + T_EXPENSES
                        + " WHERE owner_uid = ? AND pet_id = ? AND date >= ? AND date < ? "
                        + "ORDER BY date DESC, id DESC",
                new String[]{ownerUid, String.valueOf(petId),
                        String.valueOf(startInclusive), String.valueOf(endExclusive)})) {
            while (c.moveToNext()) {
                result.add(readExpense(c));
            }
        }
        return result;
    }

    public long insertExpense(Expense expense) {
        if (expense.getUpdatedAt() <= 0) {
            expense.setUpdatedAt(System.currentTimeMillis());
        }
        long id = getWritableDatabase().insert(T_EXPENSES, null, expenseValues(expense));
        if (id >= 0) {
            expense.setId(id);
        }
        return id;
    }

    public int updateExpense(Expense expense) {
        if (expense.getUpdatedAt() <= 0) {
            expense.setUpdatedAt(System.currentTimeMillis());
        }
        return getWritableDatabase().update(T_EXPENSES, expenseValues(expense),
                "id = ? AND owner_uid = ?",
                new String[]{String.valueOf(expense.getId()), expense.getOwnerUid()});
    }

    public int deleteExpense(long id, String ownerUid) {
        if (ownerUid == null || ownerUid.isEmpty()) {
            return 0;
        }
        return getWritableDatabase().delete(T_EXPENSES, "id = ? AND owner_uid = ?",
                new String[]{String.valueOf(id), ownerUid});
    }

    private static ContentValues expenseValues(Expense expense) {
        ContentValues v = new ContentValues();
        v.put("cloud_id", expense.getCloudId());
        v.put("pet_id", expense.getPetId());
        v.put("label", expense.getLabel());
        v.put("amount", expense.getAmount());
        v.put("date", expense.getDate());
        v.put("owner_uid", expense.getOwnerUid());
        v.put("updated_at", expense.getUpdatedAt());
        return v;
    }

    private static Expense readExpense(Cursor c) {
        Expense expense = new Expense();
        expense.setId(c.getLong(0));
        expense.setCloudId(c.isNull(1) ? null : c.getString(1));
        expense.setPetId(c.getLong(2));
        expense.setLabel(nullToEmpty(c.getString(3)));
        expense.setAmount(c.getDouble(4));
        expense.setDate(c.getLong(5));
        expense.setOwnerUid(nullToEmpty(c.getString(6)));
        expense.setUpdatedAt(c.getLong(7));
        return expense;
    }

    private static String emptyToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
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
