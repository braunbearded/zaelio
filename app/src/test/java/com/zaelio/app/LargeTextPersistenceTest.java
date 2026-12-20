package com.zaelio.app;

import static org.junit.Assert.*;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import androidx.test.core.app.ApplicationProvider;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.SQLiteMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {23, 34})
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public class LargeTextPersistenceTest {
    private Context context;
    private TrackingDatabase db;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        context.deleteDatabase("tracking.sqlite");
        db = new TrackingDatabase(context);
    }

    @After
    public void tearDown() {
        db.close();
        context.deleteDatabase("tracking.sqlite");
    }

    @Test
    public void legacyOversizedRecordRemainsUntouchedAndNativeReadLimitIsReproduced() {
        Tracker tracker = db.trackers().get(0);
        FieldDefinition field = tracker.fields.get(2);
        Session session = db.session(db.createSession(tracker.id));
        String oversized = "😀".repeat(800_000);
        // Bypass today's writer to reproduce an old unbounded write; do not hide/trim/delete legacy data.
        db.getWritableDatabase().execSQL("INSERT INTO field_records(sessionId,trackerId,fieldId,fieldKey,valuesJson,createdAt,updatedAt) VALUES(?,?,?,?,?,1,2)",
                new Object[]{session.id, tracker.id, field.id, field.key, JsonUtil.stringify(Collections.singletonMap(field.key, oversized))});
        assertThrows(android.database.sqlite.SQLiteBlobTooBigException.class, () -> db.records(session.id));
        assertThrows(android.database.sqlite.SQLiteBlobTooBigException.class, () -> BackupJsonRepository.exportAll(db));
        try (Cursor cursor = db.getReadableDatabase().rawQuery("SELECT length(CAST(valuesJson AS BLOB)),createdAt,updatedAt FROM field_records", null)) {
            assertTrue(cursor.moveToFirst());
            assertTrue(cursor.getLong(0) > 3_000_000);
            assertEquals(1, cursor.getLong(1));
            assertEquals(2, cursor.getLong(2));
        }
    }

    @Test
    public void serializedRowBudgetCountsUtf8CombinedColumnsAndJsonEscapingAndRoundTrips() throws Exception {
        Tracker tracker = db.trackers().get(0);
        FieldDefinition field = tracker.fields.get(2);
        Session session = db.session(db.createSession(tracker.id));
        int overhead = field.key.getBytes(StandardCharsets.UTF_8).length
                + JsonUtil.stringify(Collections.singletonMap(field.key, "")).getBytes(StandardCharsets.UTF_8).length;
        String exact = "x".repeat(JsonUtil.MAX_ROW_TEXT_BYTES - overhead);
        for (String text : new String[]{exact, "😀é".repeat(100_000), "\u0001\"\\".repeat(100_000)}) {
            db.saveRecords(session, Collections.singletonMap(field.id, Collections.singletonMap(field.key, text)));
            assertEquals(text, JsonUtil.toMap(db.records(session.id).get(field.id).valuesJson).get(field.key));
            String export = BackupJsonRepository.exportAll(db);
            db.close();
            db = new TrackingDatabase(context);
            assertEquals(export, BackupJsonRepository.exportAll(db));
            BackupJsonRepository.importAll(db, export);
            Session imported = db.sessions().get(0);
            assertEquals(text, JsonUtil.toMap(db.records(imported.id).values().iterator().next().valuesJson).get(field.key));
            db.deleteTracker(imported.trackerId);
        }
        String before = BackupJsonRepository.exportAll(db);
        for (String oversized : new String[]{exact + "x", "😀".repeat(270_000), "\u0001".repeat(180_000)}) {
            IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> db.saveRecords(session,
                    Collections.singletonMap(field.id, Collections.singletonMap(field.key, oversized))));
            assertEquals("Textdaten pro Eintrag sind größer als 1 MiB", error.getMessage());
            assertEquals(before, BackupJsonRepository.exportAll(db));
        }
        ContentValues combined = new ContentValues();
        combined.put("name", "x".repeat(600_000));
        combined.put("description", "x".repeat(600_000));
        assertThrows(IllegalArgumentException.class, () -> JsonUtil.validateRowText(combined));
    }

    @Test
    public void oversizedImportMetadataAndRecordsRollbackIncludingEarlierRows() throws Exception {
        String before = BackupJsonRepository.exportAll(db);
        String huge = "😀".repeat(270_000);
        for (int part = 0; part < 5; part++) {
            JSONObject root = new JSONObject(before);
            JSONObject tracker = root.getJSONArray("trackers").getJSONObject(0);
            if (part == 0) tracker.put("name", huge);
            if (part == 1) tracker.put("description", huge);
            if (part == 2) tracker.getJSONArray("fields").getJSONObject(1).put("label", huge);
            if (part == 3) tracker.getJSONArray("fields").getJSONObject(2).put("defaultValue", huge);
            if (part == 4) {
                root.getJSONArray("sessions").put(new JSONObject().put("id", 1).put("trackerId", tracker.getLong("id"))
                        .put("records", new JSONArray().put(new JSONObject().put("fieldId", tracker.getJSONArray("fields").getJSONObject(2).getLong("id"))
                                .put("values", new JSONObject().put("note", huge)))));
            }
            String json = root.toString();
            assertTrue(json.getBytes(StandardCharsets.UTF_8).length < DataTransferViewModel.MAX_IMPORT_BYTES);
            assertThrows(IllegalArgumentException.class, () -> BackupJsonRepository.importAll(db, json));
            if (part == 4) assertThrows(IllegalArgumentException.class, () -> BackupJsonRepository.importSessions(db, json));
            assertEquals(before, BackupJsonRepository.exportAll(db));
        }
        JSONObject legacy = new JSONObject(JsonUtil.trackerToJson(db.trackers().get(0)));
        legacy.getJSONArray("fields").getJSONObject(1).put("key", huge);
        assertThrows(IllegalArgumentException.class, () -> TrackerJsonRepository.saveTracker(db, -1, legacy.toString(), true));
        assertThrows(IllegalArgumentException.class, () -> BackupJsonRepository.importAll(db, legacy.toString()));
        assertEquals(before, BackupJsonRepository.exportAll(db));
    }

    @Test
    public void rejectedBatchAndKeyRenameKeepIdentitiesValuesTimestampsAndAllowRetry() throws Exception {
        Tracker tracker = db.trackers().get(0);
        FieldDefinition field = tracker.fields.get(2);
        Session session = db.session(db.createSession(tracker.id));
        String text = "x".repeat(JsonUtil.MAX_ROW_TEXT_BYTES - 100);
        db.saveRecords(session, Collections.singletonMap(field.id, Collections.singletonMap(field.key, text)));
        String before = BackupJsonRepository.exportAll(db);
        FieldRecord record = db.records(session.id).get(field.id);
        Map<Long, Map<String, Object>> batch = new LinkedHashMap<>();
        batch.put(tracker.fields.get(0).id, Collections.singletonMap("reps", 99));
        batch.put(field.id, Collections.singletonMap(field.key, text + "x".repeat(200)));
        assertThrows(IllegalArgumentException.class, () -> db.saveRecords(session, batch));
        assertEquals(before, BackupJsonRepository.exportAll(db));
        JSONObject rename = new JSONObject(JsonUtil.trackerToJson(tracker));
        rename.getJSONArray("fields").getJSONObject(2).put("key", "new".repeat(100));
        assertThrows(IllegalArgumentException.class, () -> TrackerJsonRepository.updateTracker(db, tracker.id, rename.toString()));
        assertEquals(before, BackupJsonRepository.exportAll(db));
        db.saveRecords(session, Collections.singletonMap(field.id, Collections.singletonMap(field.key, "Retry")));
        FieldRecord saved = db.records(session.id).get(field.id);
        assertEquals(record.id, saved.id);
        assertEquals(record.createdAt, saved.createdAt);
        assertEquals("Retry", JsonUtil.toMap(saved.valuesJson).get(field.key));
    }
}
