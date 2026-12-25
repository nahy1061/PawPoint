package com.example.pawpoint.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Local SQLite data source (A3).
 * Tables: users (login/register/reset) and places (vets, shops, shelters).
 */
public class DBHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "pawpoint.db";
    private static final int DB_VERSION = 1;

    // Special filters used by the places screens (besides the real categories)
    public static final String FILTER_FAVOURITES = "Favourites";
    public static final String FILTER_EMERGENCY = "Emergency";

    public static final String SORT_NAME = "name";
    public static final String SORT_RATING = "rating";

    private static final String T_USERS = "users";
    private static final String T_PLACES = "places";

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
        db.execSQL("CREATE TABLE " + T_USERS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "name TEXT NOT NULL, "
                + "email TEXT NOT NULL UNIQUE, "
                + "password_hash TEXT NOT NULL)");

        db.execSQL("CREATE TABLE " + T_PLACES + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "name TEXT NOT NULL, "
                + "category TEXT NOT NULL, "
                + "address TEXT, "
                + "phone TEXT, "
                + "open24 INTEGER NOT NULL DEFAULT 0, "
                + "rating REAL NOT NULL DEFAULT 0, "
                + "favourite INTEGER NOT NULL DEFAULT 0, "
                + "user_added INTEGER NOT NULL DEFAULT 0)");

        seedDemoUser(db);
        seedPlaces(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + T_PLACES);
        db.execSQL("DROP TABLE IF EXISTS " + T_USERS);
        onCreate(db);
    }

    // ------------------------------------------------------------------ users

    public boolean registerUser(String name, String email, String password) {
        String e = normalise(email);
        ContentValues v = new ContentValues();
        v.put("name", name.trim());
        v.put("email", e);
        v.put("password_hash", hash(e, password));
        return getWritableDatabase().insert(T_USERS, null, v) != -1;
    }

    public boolean emailExists(String email) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT 1 FROM " + T_USERS + " WHERE email = ?", new String[]{normalise(email)})) {
            return c.moveToFirst();
        }
    }

    /** Returns the user's name if the credentials are correct, otherwise null. */
    public String checkLogin(String email, String password) {
        String e = normalise(email);
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT name FROM " + T_USERS + " WHERE email = ? AND password_hash = ?",
                new String[]{e, hash(e, password)})) {
            return c.moveToFirst() ? c.getString(0) : null;
        }
    }

    public boolean updatePassword(String email, String newPassword) {
        String e = normalise(email);
        ContentValues v = new ContentValues();
        v.put("password_hash", hash(e, newPassword));
        return getWritableDatabase().update(T_USERS, v, "email = ?", new String[]{e}) > 0;
    }

    private static String normalise(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    /** SHA-256 of "email:password" so plain passwords are never stored. (Coursework level security.) */
    private static String hash(String email, String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest((email + ":" + password).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format(Locale.ROOT, "%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    // ----------------------------------------------------------------- places

    /**
     * @param filter Place.VET / SHOP / SHELTER, or FILTER_FAVOURITES / FILTER_EMERGENCY
     * @param query  text to search in name or address (may be empty)
     * @param sortBy SORT_NAME or SORT_RATING
     */
    public List<Place> getPlaces(String filter, String query, String sortBy) {
        StringBuilder where = new StringBuilder("1=1");
        List<String> args = new ArrayList<>();

        if (FILTER_FAVOURITES.equals(filter)) {
            where.append(" AND favourite = 1");
        } else if (FILTER_EMERGENCY.equals(filter)) {
            where.append(" AND category = ? AND open24 = 1");
            args.add(Place.VET);
        } else {
            where.append(" AND category = ?");
            args.add(filter);
        }

        if (query != null && !query.trim().isEmpty()) {
            where.append(" AND (name LIKE ? OR address LIKE ?)");
            String like = "%" + query.trim() + "%";
            args.add(like);
            args.add(like);
        }

        String order = SORT_RATING.equals(sortBy)
                ? "rating DESC, name COLLATE NOCASE ASC"
                : "name COLLATE NOCASE ASC";

        List<Place> result = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id, name, category, address, phone, open24, rating, favourite, user_added FROM "
                        + T_PLACES + " WHERE " + where + " ORDER BY " + order,
                args.toArray(new String[0]))) {
            while (c.moveToNext()) {
                result.add(new Place(
                        c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4),
                        c.getInt(5) == 1, c.getDouble(6), c.getInt(7) == 1, c.getInt(8) == 1));
            }
        }
        return result;
    }

    public long insertPlace(Place p) {
        return getWritableDatabase().insert(T_PLACES, null, toValues(p));
    }

    public int updatePlace(Place p) {
        return getWritableDatabase().update(T_PLACES, toValues(p), "id = ?",
                new String[]{String.valueOf(p.getId())});
    }

    public int deletePlace(long id) {
        return getWritableDatabase().delete(T_PLACES, "id = ?", new String[]{String.valueOf(id)});
    }

    public void setFavourite(long id, boolean favourite) {
        ContentValues v = new ContentValues();
        v.put("favourite", favourite ? 1 : 0);
        getWritableDatabase().update(T_PLACES, v, "id = ?", new String[]{String.valueOf(id)});
    }

    public int countFavourites() {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM " + T_PLACES + " WHERE favourite = 1", null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    private static ContentValues toValues(Place p) {
        ContentValues v = new ContentValues();
        v.put("name", p.getName());
        v.put("category", p.getCategory());
        v.put("address", p.getAddress());
        v.put("phone", p.getPhone());
        v.put("open24", p.isOpen24() ? 1 : 0);
        v.put("rating", p.getRating());
        v.put("favourite", p.isFavourite() ? 1 : 0);
        v.put("user_added", p.isUserAdded() ? 1 : 0);
        return v;
    }

    // ------------------------------------------------------------------- seed

    /** Demo account so the app can be tested without registering. */
    private void seedDemoUser(SQLiteDatabase db) {
        ContentValues v = new ContentValues();
        v.put("name", "Demo User");
        v.put("email", "demo@pawpoint.com");
        v.put("password_hash", hash("demo@pawpoint.com", "Demo@123"));
        db.insert(T_USERS, null, v);
    }

    /**
     * SAMPLE DATA ONLY. These names and phone numbers are fictional placeholders so the
     * app has something to show. Replace them with real, verified places before real use.
     */
    private void seedPlaces(SQLiteDatabase db) {
        Object[][] rows = {
                // name, category, address, phone, open24, rating
                {"Green Paw Veterinary Clinic", Place.VET, "Satellite Town, Rawalpindi", "0300-0000001", 0, 4.6},
                {"City Pet Hospital", Place.VET, "F-7 Markaz, Islamabad", "0300-0000002", 1, 4.8},
                {"Happy Tails Animal Clinic", Place.VET, "Bahria Town Phase 4, Rawalpindi", "0300-0000003", 0, 4.3},
                {"Night Owl Emergency Vets", Place.VET, "Saddar, Rawalpindi", "0300-0000004", 1, 4.4},
                {"Care & Cure Pet Clinic", Place.VET, "G-9 Markaz, Islamabad", "0300-0000005", 0, 4.1},
                {"Rapid Response Animal Hospital", Place.VET, "I-8 Markaz, Islamabad", "0300-0000006", 1, 4.7},

                {"Furry Friends Pet Mart", Place.SHOP, "Commercial Market, Rawalpindi", "0300-0000007", 0, 4.2},
                {"Pet Palace Supplies", Place.SHOP, "F-10 Markaz, Islamabad", "0300-0000008", 0, 4.5},
                {"The Pet Corner", Place.SHOP, "DHA Phase 2, Islamabad", "0300-0000009", 0, 4.0},
                {"Bird & Fish World", Place.SHOP, "Raja Bazaar, Rawalpindi", "0300-0000010", 0, 3.9},
                {"Paws Pantry Pet Food", Place.SHOP, "Chaklala Scheme 3, Rawalpindi", "0300-0000011", 0, 4.4},

                {"Safe Haven Animal Shelter", Place.SHELTER, "Westridge, Rawalpindi", "0300-0000012", 0, 4.7},
                {"Second Chance Rescue", Place.SHELTER, "Tarnol, Islamabad", "0300-0000013", 0, 4.5},
                {"Whisker Home Cat Shelter", Place.SHELTER, "G-11, Islamabad", "0300-0000014", 0, 4.3},
                {"Hope for Strays", Place.SHELTER, "Gulzar-e-Quaid, Rawalpindi", "0300-0000015", 0, 4.6},
        };
        for (Object[] r : rows) {
            ContentValues v = new ContentValues();
            v.put("name", (String) r[0]);
            v.put("category", (String) r[1]);
            v.put("address", (String) r[2]);
            v.put("phone", (String) r[3]);
            v.put("open24", (Integer) r[4]);
            v.put("rating", (Double) r[5]);
            db.insert(T_PLACES, null, v);
        }
    }
}
