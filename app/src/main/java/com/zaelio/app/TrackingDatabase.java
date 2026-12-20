package com.zaelio.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.text.TextUtils;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONException;
import org.json.JSONObject;

final class TrackingDatabase extends SQLiteOpenHelper {
    static final Object NO_PREVIOUS = new Object();
    private static final String TRACKER_COLUMNS = "id,name,description,createdAt,updatedAt";
    private static final String FIELD_COLUMNS = "id,trackerId,fieldKey,label,type,sortOrder,defaultValue,incrementValue,required,prefillFromPrevious,decimals";
    private static final String RECORD_COLUMNS = "id,sessionId,trackerId,fieldId,valuesJson,createdAt,updatedAt";
    static final int RECORD_BATCH_SIZE = 500; // Below API-23 SQLite's 999 bind-variable limit.

    TrackingDatabase(Context context) {
        super(context, "tracking.sqlite", null, 9);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE trackers(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,description TEXT,createdAt INTEGER NOT NULL,updatedAt INTEGER NOT NULL,overviewOrder INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE fields(id INTEGER PRIMARY KEY AUTOINCREMENT,trackerId INTEGER NOT NULL,fieldKey TEXT NOT NULL,label TEXT NOT NULL,type TEXT NOT NULL,sortOrder INTEGER NOT NULL,defaultValue TEXT,incrementValue REAL,decimals INTEGER NOT NULL DEFAULT 1 CHECK(decimals BETWEEN 0 AND 10),required INTEGER NOT NULL,prefillFromPrevious INTEGER NOT NULL,FOREIGN KEY(trackerId) REFERENCES trackers(id) ON DELETE CASCADE)");
        db.execSQL("CREATE TABLE sessions(id INTEGER PRIMARY KEY AUTOINCREMENT,trackerId INTEGER NOT NULL,createdAt INTEGER NOT NULL,updatedAt INTEGER NOT NULL,overviewOrder INTEGER NOT NULL DEFAULT 0,FOREIGN KEY(trackerId) REFERENCES trackers(id))");
        db.execSQL("CREATE TABLE field_records(id INTEGER PRIMARY KEY AUTOINCREMENT,sessionId INTEGER NOT NULL,trackerId INTEGER NOT NULL,fieldId INTEGER NOT NULL,fieldKey TEXT NOT NULL,valuesJson TEXT NOT NULL,createdAt INTEGER NOT NULL,updatedAt INTEGER NOT NULL,UNIQUE(sessionId,fieldId),FOREIGN KEY(sessionId) REFERENCES sessions(id),FOREIGN KEY(fieldId) REFERENCES fields(id))");
        seed(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion != 8 || newVersion != 9) {
            throw new android.database.sqlite.SQLiteException("Unsupported database upgrade "
                    + oldVersion + " → " + newVersion + "; existing data was not changed");
        }
        db.execSQL("ALTER TABLE fields ADD COLUMN decimals INTEGER NOT NULL DEFAULT 1 CHECK(decimals BETWEEN 0 AND 10)");
    }

    private void seed(SQLiteDatabase db) {
        long trackerId = insertTracker(db, "Training", "Beispiel-Tracker");
        insertField(db, trackerId, "reps", "Wiederholungen", "int", 0, "8", 1, true);
        insertField(db, trackerId, "weight", "Zusatzgewicht", "float", 1, "0", 2.5, true);
        insertField(db, trackerId, "note", "Notiz", "string", 2, "", 1, false);
        insertField(db, trackerId, "duration", "Dauer", "duration", 3, "60000", 1, true);
    }

    long insertTracker(SQLiteDatabase db, String name, String desc) {
        ContentValues values = new ContentValues();
        long now = System.currentTimeMillis();
        values.put("name", name);
        values.put("description", desc);
        values.put("createdAt", now);
        values.put("updatedAt", now);
        values.put("overviewOrder", nextOverviewOrder(db, "trackers"));
        JsonUtil.validateRowText(values);
        return db.insert("trackers", null, values);
    }

    long insertField(
            SQLiteDatabase db,
            long trackerId,
            String key,
            String label,
            String type,
            int order,
            String def,
            double inc,
            boolean prefillFromPrevious) {
        ContentValues values = new ContentValues();
        values.put("trackerId", trackerId);
        values.put("fieldKey", key);
        values.put("label", label);
        values.put("type", type);
        values.put("sortOrder", order);
        values.put("defaultValue", def);
        values.put("incrementValue", inc);
        values.put("required", 0);
        values.put("prefillFromPrevious", prefillFromPrevious ? 1 : 0);
        JsonUtil.validateRowText(values);
        return db.insert("fields", null, values);
    }

    List<Tracker> trackers() {
        SQLiteDatabase db = getReadableDatabase();
        List<Tracker> list = new ArrayList<>();
        Map<Long, Tracker> byId = new HashMap<>();
        try (Cursor cursor = db.rawQuery("SELECT " + TRACKER_COLUMNS + " FROM trackers ORDER BY overviewOrder,id", null)) {
            while (cursor.moveToNext()) {
                Tracker tracker = readTrackerRow(cursor);
                list.add(tracker);
                byId.put(tracker.id, tracker);
            }
        }
        if (!list.isEmpty()) {
            try (Cursor cursor = db.rawQuery("SELECT " + FIELD_COLUMNS + " FROM fields ORDER BY trackerId,sortOrder,id", null)) {
                while (cursor.moveToNext()) {
                    Tracker tracker = byId.get(cursor.getLong(1));
                    if (tracker != null) tracker.fields.add(readFieldRow(cursor));
                }
            }
        }
        return list;
    }

    Tracker readTracker(long id) {
        return readTracker(getReadableDatabase(), id);
    }

    Tracker readTracker(SQLiteDatabase db, long id) {
        try (Cursor trackerCursor = db.rawQuery(
                "SELECT " + TRACKER_COLUMNS + " FROM trackers WHERE id=?",
                new String[]{String.valueOf(id)})) {
            if (!trackerCursor.moveToFirst()) {
                return null;
            }

            Tracker tracker = readTrackerRow(trackerCursor);
            try (Cursor fieldCursor = db.rawQuery(
                    "SELECT " + FIELD_COLUMNS + " FROM fields WHERE trackerId=? ORDER BY sortOrder,id",
                    new String[]{String.valueOf(id)})) {
                while (fieldCursor.moveToNext()) {
                    tracker.fields.add(readFieldRow(fieldCursor));
                }
            }

            return tracker;
        }
    }

    private Tracker readTrackerRow(Cursor cursor) {
        Tracker tracker = new Tracker();
        tracker.id = cursor.getLong(0);
        tracker.name = cursor.getString(1);
        tracker.description = cursor.getString(2);
        tracker.createdAt = cursor.getLong(3);
        tracker.updatedAt = cursor.getLong(4);
        return tracker;
    }

    private FieldDefinition readFieldRow(Cursor cursor) {
        FieldDefinition field = new FieldDefinition();
        field.id = cursor.getLong(0);
        field.trackerId = cursor.getLong(1);
        field.key = cursor.getString(2);
        field.label = cursor.getString(3);
        field.type = cursor.getString(4);
        field.order = cursor.getInt(5);
        field.defaultValue = cursor.getString(6);
        field.increment = cursor.getDouble(7);
        field.required = cursor.getInt(8) == 1;
        field.prefillFromPrevious = cursor.getInt(9) == 1;
        field.decimals = cursor.getInt(10);
        return field;
    }

    List<Session> sessions() {
        List<Session> sessions = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT id,trackerId,createdAt,updatedAt FROM sessions ORDER BY overviewOrder,id",
                null)) {
            while (cursor.moveToNext()) {
                Session session = new Session();
                session.id = cursor.getLong(0);
                session.trackerId = cursor.getLong(1);
                session.createdAt = cursor.getLong(2);
                session.updatedAt = cursor.getLong(3);
                sessions.add(session);
            }
        }
        return sessions;
    }

    Session session(long id) {
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT id,trackerId,createdAt,updatedAt FROM sessions WHERE id=?",
                new String[]{String.valueOf(id)})) {
            if (!cursor.moveToFirst()) {
                return null;
            }

            Session session = new Session();
            session.id = cursor.getLong(0);
            session.trackerId = cursor.getLong(1);
            session.createdAt = cursor.getLong(2);
            session.updatedAt = cursor.getLong(3);
            return session;
        }
    }

    long createSession(long trackerId) {
        ContentValues values = new ContentValues();
        long now = System.currentTimeMillis();
        values.put("trackerId", trackerId);
        values.put("createdAt", now);
        values.put("updatedAt", now);
        values.put("overviewOrder", nextOverviewOrder(getWritableDatabase(), "sessions"));
        return getWritableDatabase().insert("sessions", null, values);
    }

    void reorderTrackers(List<Long> ids) {
        reorderOverview("trackers", ids);
    }

    void reorderSessions(List<Long> ids) {
        reorderOverview("sessions", ids);
    }

    private void reorderOverview(String table, List<Long> ids) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (int i = 0; i < ids.size(); i++) {
                ContentValues values = new ContentValues();
                values.put("overviewOrder", i);
                db.update(table, values, "id=?", new String[]{String.valueOf(ids.get(i))});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    long nextOverviewOrder(SQLiteDatabase db, String table) {
        try (Cursor cursor = db.rawQuery("SELECT COALESCE(MIN(overviewOrder),0)-1 FROM " + table, null)) {
            return cursor.moveToFirst() ? cursor.getLong(0) : 0;
        }
    }

    void deleteSession(long sessionId) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("field_records", "sessionId=?", new String[]{String.valueOf(sessionId)});
            db.delete("sessions", "id=?", new String[]{String.valueOf(sessionId)});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    void deleteTracker(long trackerId) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("field_records", "trackerId=?", new String[]{String.valueOf(trackerId)});
            db.delete("sessions", "trackerId=?", new String[]{String.valueOf(trackerId)});
            db.delete("fields", "trackerId=?", new String[]{String.valueOf(trackerId)});
            db.delete("trackers", "id=?", new String[]{String.valueOf(trackerId)});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    Map<Long, FieldRecord> records(long sessionId) {
        Map<Long, FieldRecord> records = new HashMap<>();
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT " + RECORD_COLUMNS + " FROM field_records WHERE sessionId=?",
                new String[]{String.valueOf(sessionId)})) {
            while (cursor.moveToNext()) {
                FieldRecord record = readRecordRow(cursor);
                records.put(record.fieldId, record);
            }
        }
        return records;
    }

    Map<Long, Map<Long, FieldRecord>> records(List<Session> sessions) {
        Map<Long, Map<Long, FieldRecord>> records = new HashMap<>();
        for (Session session : sessions) records.put(session.id, new HashMap<>());
        for (int offset = 0; offset < sessions.size(); offset += RECORD_BATCH_SIZE) {
            int count = Math.min(RECORD_BATCH_SIZE, sessions.size() - offset);
            String[] ids = new String[count];
            for (int i = 0; i < count; i++) ids[i] = String.valueOf(sessions.get(offset + i).id);
            try (Cursor cursor = getReadableDatabase().rawQuery("SELECT " + RECORD_COLUMNS
                    + " FROM field_records WHERE sessionId IN (" + TextUtils.join(",", Collections.nCopies(count, "?")) + ")", ids)) {
                while (cursor.moveToNext()) {
                    FieldRecord record = readRecordRow(cursor);
                    records.get(record.sessionId).put(record.fieldId, record);
                }
            }
        }
        return records;
    }

    private FieldRecord readRecordRow(Cursor cursor) {
        FieldRecord record = new FieldRecord();
        record.id = cursor.getLong(0);
        record.sessionId = cursor.getLong(1);
        record.trackerId = cursor.getLong(2);
        record.fieldId = cursor.getLong(3);
        record.valuesJson = cursor.getString(4);
        record.createdAt = cursor.getLong(5);
        record.updatedAt = cursor.getLong(6);
        return record;
    }

    void saveRecords(Session session, Map<Long, Map<String, Object>> valuesByFieldId) {
        long now = System.currentTimeMillis();
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (Map.Entry<Long, Map<String, Object>> entry : valuesByFieldId.entrySet()) {
                saveRecordRow(db, session, entry.getKey(), entry.getValue(), now);
            }
            touchSession(db, session.id, now);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private void saveRecordRow(SQLiteDatabase db, Session session, long fieldId, Map<String, Object> values, long now) {
        ContentValues valuesToSave = new ContentValues();
        valuesToSave.put("sessionId", session.id);
        valuesToSave.put("trackerId", session.trackerId);
        valuesToSave.put("fieldId", fieldId);
        valuesToSave.put("fieldKey", values.isEmpty() ? "" : values.keySet().iterator().next());
        valuesToSave.put("valuesJson", JsonUtil.stringify(values));
        valuesToSave.put("updatedAt", now);
        JsonUtil.validateRowText(valuesToSave);
        if (db.update("field_records", valuesToSave, "sessionId=? AND fieldId=?",
                new String[]{String.valueOf(session.id), String.valueOf(fieldId)}) == 0) {
            valuesToSave.put("createdAt", now);
            db.insertOrThrow("field_records", null, valuesToSave);
        }
    }

    private void touchSession(SQLiteDatabase db, long sessionId, long now) {
        ContentValues sessionValues = new ContentValues();
        sessionValues.put("updatedAt", now);
        db.update("sessions", sessionValues, "id=?", new String[]{String.valueOf(sessionId)});
    }

    Object previousValue(long trackerId, long fieldId, String key) {
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT valuesJson FROM field_records WHERE trackerId=? AND fieldId=? ORDER BY updatedAt DESC LIMIT 1",
                new String[]{String.valueOf(trackerId), String.valueOf(fieldId)})) {
            if (!cursor.moveToFirst()) {
                return NO_PREVIOUS;
            }

            return previousJsonValue(cursor.getString(0), key);
        }
    }

    Map<Long, Object> previousValues(long trackerId, List<FieldDefinition> fields) {
        Map<Long, Object> values = new HashMap<>();
        Map<Long, FieldDefinition> byId = new HashMap<>();
        for (FieldDefinition field : fields) byId.put(field.id, field);
        for (int offset = 0; offset < fields.size(); offset += RECORD_BATCH_SIZE) {
            int count = Math.min(RECORD_BATCH_SIZE, fields.size() - offset);
            String[] args = new String[count + 1];
            args[0] = String.valueOf(trackerId);
            for (int i = 0; i < count; i++) args[i + 1] = String.valueOf(fields.get(offset + i).id);
            // SQLite's single MAX picks valuesJson from a latest row; equal timestamps, as before, have no tie order.
            try (Cursor cursor = getReadableDatabase().rawQuery("SELECT fieldId,valuesJson,MAX(updatedAt) FROM field_records"
                    + " WHERE trackerId=? AND fieldId IN (" + TextUtils.join(",", Collections.nCopies(count, "?")) + ") GROUP BY fieldId", args)) {
                while (cursor.moveToNext()) {
                    long fieldId = cursor.getLong(0);
                    values.put(fieldId, previousJsonValue(cursor.getString(1), byId.get(fieldId).key));
                }
            }
        }
        return values;
    }

    private Object previousJsonValue(String json, String key) {
        try {
            JSONObject object = new JSONObject(json);
            if (!object.has(key)) return NO_PREVIOUS;
            return object.isNull(key) ? null : object.get(key);
        } catch (JSONException e) {
            throw new IllegalArgumentException(e);
        }
    }

    int recordCount(long sessionId) {
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM field_records WHERE sessionId=?",
                new String[]{String.valueOf(sessionId)})) {
            cursor.moveToFirst();
            return cursor.getInt(0);
        }
    }

}
