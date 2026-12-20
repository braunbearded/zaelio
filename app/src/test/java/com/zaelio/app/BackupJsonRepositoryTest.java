package com.zaelio.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class BackupJsonRepositoryTest {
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
    public void exportAllIncludesTrackersSessionsAndRecords() throws Exception {
        Tracker tracker = db.trackers().get(0);
        FieldDefinition field = tracker.fields.get(0);
        Session session = db.session(db.createSession(tracker.id));
        Map<String, Object> values = new HashMap<>();
        values.put(field.key, 15);
        Map<Long, Map<String, Object>> valuesByFieldId = new HashMap<>();
        valuesByFieldId.put(field.id, values);
        db.saveRecords(session, valuesByFieldId);

        JSONObject export = new JSONObject(BackupJsonRepository.exportAll(db));

        assertEquals("zaelio-backup", export.getString("type"));
        assertEquals(1, export.getJSONArray("trackers").length());
        assertEquals(1, export.getJSONArray("sessions").length());
        assertEquals(1, export.getJSONArray("sessions").getJSONObject(0).getJSONArray("records").length());
    }

    @Test
    public void importAllRecreatesExportedDataWithNewIds() throws Exception {
        Tracker tracker = db.trackers().get(0);
        FieldDefinition field = tracker.fields.get(0);
        Session session = db.session(db.createSession(tracker.id));
        Map<String, Object> values = new HashMap<>();
        values.put(field.key, 20);
        Map<Long, Map<String, Object>> valuesByFieldId = new HashMap<>();
        valuesByFieldId.put(field.id, values);
        db.saveRecords(session, valuesByFieldId);
        String json = BackupJsonRepository.exportAll(db);

        db.deleteTracker(tracker.id);
        int imported = BackupJsonRepository.importAll(db, json);
        Tracker importedTracker = db.trackers().get(0);
        Session importedSession = db.sessions().get(0);

        assertEquals(1, imported);
        assertEquals("Training", importedTracker.name);
        assertEquals(importedTracker.id, importedSession.trackerId);
        assertEquals(1, db.recordCount(importedSession.id));
        assertTrue(BackupJsonRepository.exportSessions(db).contains("sessions"));
    }

    @Test
    public void trackerOnlyExportSkipsSessions() throws Exception {
        Tracker tracker = db.trackers().get(0);
        db.createSession(tracker.id);

        JSONObject export = new JSONObject(BackupJsonRepository.exportTrackers(db));

        assertEquals(1, export.getJSONArray("trackers").length());
        assertEquals(0, export.getJSONArray("sessions").length());
    }

    @Test
    public void exportVariantsMatchExampleJson() throws Exception {
        resetDb();
        BackupJsonRepository.importAll(db, fixture("backup-fixtures/all.json"));
        assertJsonEquals(fixture("backup-fixtures/all.json"), BackupJsonRepository.exportAll(db));
        assertJsonEquals(fixture("backup-fixtures/trackers.json"), BackupJsonRepository.exportTrackers(db));
        assertJsonEquals(fixture("backup-fixtures/sessions.json"), BackupJsonRepository.exportSessions(db));
    }

    @Test
    public void importVariantsLoadExampleJson() throws Exception {
        resetDb();
        assertEquals(1, BackupJsonRepository.importAll(db, fixture("backup-fixtures/all.json")));
        assertEquals(1, db.trackers().size());
        assertEquals(1, db.sessions().size());
        assertEquals(1, db.recordCount(db.sessions().get(0).id));

        resetDb();
        assertEquals(1, BackupJsonRepository.importTrackers(db, fixture("backup-fixtures/trackers.json")));
        assertEquals(1, db.trackers().size());
        assertEquals(0, db.sessions().size());

        resetDb();
        BackupJsonRepository.importTrackers(db, fixture("backup-fixtures/trackers.json"));
        assertEquals(1, BackupJsonRepository.importSessions(db, fixture("backup-fixtures/sessions.json")));
        assertEquals(1, db.trackers().size());
        assertEquals(1, db.sessions().size());
        assertEquals(1, db.recordCount(db.sessions().get(0).id));
    }

    @Test
    public void malformedBackupRollsBackImportedTrackersSessionsAndRecords() throws Exception {
        Tracker tracker = db.trackers().get(0);
        FieldDefinition field = tracker.fields.get(0);
        Session session = db.session(db.createSession(tracker.id));
        db.saveRecords(session, Collections.singletonMap(field.id, Collections.singletonMap(field.key, 55)));
        String before = BackupJsonRepository.exportAll(db);
        JSONObject invalid = new JSONObject(before);
        JSONArray sessions = invalid.getJSONArray("sessions");
        sessions.put(new JSONObject(sessions.getJSONObject(0).toString())
                .put("records", new JSONArray().put("not-a-record")));

        assertThrows(JSONException.class, () -> BackupJsonRepository.importAll(db, invalid.toString()));

        assertFalse(db.getWritableDatabase().inTransaction());
        assertEquals(before, BackupJsonRepository.exportAll(db));
        assertEquals(1, BackupJsonRepository.importAll(db, before));
        assertEquals(2, db.trackers().size());
        assertEquals(2, db.sessions().size());
        assertEquals(55, new JSONObject(db.records(session.id).get(field.id).valuesJson).getInt(field.key));
    }

    @Test
    public void duplicateRecordsRollBackFullAndSessionOnlyImportsAndAllowRetry() throws Exception {
        Tracker tracker = db.trackers().get(0);
        FieldDefinition field = tracker.fields.get(0);
        Session session = db.session(db.createSession(tracker.id));
        db.saveRecords(session, Collections.singletonMap(field.id, Collections.singletonMap(field.key, 55)));
        String before = BackupJsonRepository.exportAll(db);
        JSONObject invalid = new JSONObject(before);
        JSONArray records = invalid.getJSONArray("sessions").getJSONObject(0).getJSONArray("records");
        records.put(new JSONObject(records.getJSONObject(0).toString()));

        assertThrows(SQLiteConstraintException.class, () -> BackupJsonRepository.importAll(db, invalid.toString()));
        assertFalse(db.getWritableDatabase().inTransaction());
        assertEquals(before, BackupJsonRepository.exportAll(db));
        assertThrows(SQLiteConstraintException.class, () -> BackupJsonRepository.importSessions(db, invalid.toString()));
        assertFalse(db.getWritableDatabase().inTransaction());
        assertEquals(before, BackupJsonRepository.exportAll(db));

        assertEquals(1, BackupJsonRepository.importAll(db, before));
        assertEquals(1, BackupJsonRepository.importSessions(db, before));
        assertEquals(2, db.trackers().size());
        assertEquals(3, db.sessions().size());
        assertEquals(55, new JSONObject(db.records(session.id).get(field.id).valuesJson).getInt(field.key));
    }

    @Test
    public void sessionOnlyImportAfterReorderKeepsIdsAndSkipsUnknownReferences() throws Exception {
        Tracker tracker = db.trackers().get(0);
        FieldDefinition field = tracker.fields.get(0);
        Session session = db.session(db.createSession(tracker.id));
        db.saveRecords(session, Collections.singletonMap(field.id, Collections.singletonMap(field.key, 15)));
        FieldRecord before = db.records(session.id).get(field.id);
        JSONObject backup = new JSONObject(BackupJsonRepository.exportSessions(db));
        JSONObject valid = backup.getJSONArray("sessions").getJSONObject(0);
        valid.getJSONArray("records").put(new JSONObject().put("fieldId", -123)
                .put("values", new JSONObject().put("unknown", 99)));
        backup.getJSONArray("sessions").put(new JSONObject(valid.toString()).put("id", session.id + 1000).put("trackerId", -123));
        JSONObject edited = new JSONObject(JsonUtil.trackerToJson(tracker));
        edited.getJSONArray("fields").getJSONObject(0).put("order", 10);
        TrackerJsonRepository.updateTracker(db, tracker.id, edited.toString());

        assertEquals(1, BackupJsonRepository.importSessions(db, backup.toString()));

        assertEquals(1, db.trackers().size());
        assertEquals(2, db.sessions().size());
        for (Session saved : db.sessions()) {
            assertEquals(1, db.recordCount(saved.id));
            assertEquals(15, new JSONObject(db.records(saved.id).get(field.id).valuesJson).getInt(field.key));
        }
        assertEquals(before.id, db.records(session.id).get(field.id).id);
        assertEquals(before.createdAt, db.records(session.id).get(field.id).createdAt);
        assertEquals(before.updatedAt, db.records(session.id).get(field.id).updatedAt);
    }

    @Test
    public void crossTrackerFieldsRollBackBothImportModes() throws Exception {
        Tracker tracker = db.trackers().get(0);
        long otherId = TrackerJsonRepository.duplicateTracker(db, tracker.id, "Unnamed", "Copy");
        FieldDefinition foreign = db.readTracker(otherId).fields.get(0);
        Session session = db.session(db.createSession(tracker.id));
        FieldDefinition own = tracker.fields.get(0);
        db.saveRecords(session, Collections.singletonMap(own.id, Collections.singletonMap(own.key, 10)));
        String before = BackupJsonRepository.exportAll(db);
        JSONObject invalid = new JSONObject(before);
        invalid.getJSONArray("sessions").getJSONObject(0).getJSONArray("records").getJSONObject(0)
                .put("fieldId", foreign.id);

        assertThrows(JSONException.class, () -> BackupJsonRepository.importAll(db, invalid.toString()));
        assertEquals(before, BackupJsonRepository.exportAll(db));
        assertThrows(JSONException.class, () -> BackupJsonRepository.importSessions(db, invalid.toString()));
        assertEquals(before, BackupJsonRepository.exportAll(db));
    }

    @Test
    public void unsupportedFormatsAndDuplicateSourceIdsLeaveDatabaseUnchanged() throws Exception {
        Tracker tracker = db.trackers().get(0);
        db.createSession(tracker.id);
        String before = BackupJsonRepository.exportAll(db);
        JSONObject invalid = new JSONObject(before).put("type", "foreign-backup");
        assertThrows(JSONException.class, () -> BackupJsonRepository.importAll(db, invalid.toString()));
        invalid.put("type", "zaelio-backup").put("version", 999);
        assertThrows(JSONException.class, () -> BackupJsonRepository.importAll(db, invalid.toString()));
        invalid.put("version", 1.5);
        assertThrows(JSONException.class, () -> BackupJsonRepository.importAll(db, invalid.toString()));
        for (String table : new String[]{"trackers", "sessions"}) {
            JSONObject duplicate = new JSONObject(before);
            JSONArray rows = duplicate.getJSONArray(table);
            rows.put(new JSONObject(rows.getJSONObject(0).toString()));
            assertThrows(JSONException.class, () -> BackupJsonRepository.importAll(db, duplicate.toString()));
        }
        JSONObject duplicateFields = new JSONObject(before);
        JSONArray fields = duplicateFields.getJSONArray("trackers").getJSONObject(0).getJSONArray("fields");
        fields.getJSONObject(1).put("id", fields.getJSONObject(0).getLong("id"));
        assertThrows(JSONException.class, () -> BackupJsonRepository.importAll(db, duplicateFields.toString()));
        assertEquals(before, BackupJsonRepository.exportAll(db));
        assertFalse(db.getWritableDatabase().inTransaction());
    }

    @Test
    public void invalidFieldDefinitionsAreRejectedByBackupAndEditorPersistence() throws Exception {
        Tracker tracker = db.trackers().get(0);
        String before = BackupJsonRepository.exportAll(db);
        Object[][] invalidValues = {{"key", ""}, {"key", tracker.fields.get(1).key}, {"type", "unknown"},
                {"increment", "NaN"}, {"increment", "Infinity"}, {"increment", "broken"},
                {"increment", 0}, {"increment", 1.5}, {"defaultValue", "2.5"},
                {"decimals", -1}, {"decimals", 100}, {"required", "yes"}};
        for (Object[] entry : invalidValues) {
            JSONObject backup = new JSONObject(before);
            JSONObject edited = new JSONObject(JsonUtil.trackerToJson(tracker));
            backup.getJSONArray("trackers").getJSONObject(0).getJSONArray("fields").getJSONObject(0)
                    .put((String) entry[0], entry[1]);
            edited.getJSONArray("fields").getJSONObject(0).put((String) entry[0], entry[1]);
            assertThrows(JSONException.class, () -> BackupJsonRepository.importAll(db, backup.toString()));
            assertThrows(JSONException.class, () -> TrackerJsonRepository.updateTracker(db, tracker.id, edited.toString()));
            assertEquals(before, BackupJsonRepository.exportAll(db));
        }
    }

    @Test
    public void onlyRecognizedLegacyTrackersAreImportedAndAllCreationPathsPlaceNewRowsFirst() throws Exception {
        Tracker tracker = db.trackers().get(0);
        String before = BackupJsonRepository.exportAll(db);
        assertThrows(JSONException.class, () -> BackupJsonRepository.importAll(db, "{\"unrelated\":true}"));
        assertEquals(before, BackupJsonRepository.exportAll(db));
        long created = TrackerJsonRepository.saveTracker(db, -1, JsonUtil.trackerToJson(tracker), true);
        assertEquals(created, db.trackers().get(0).id);
        long duplicated = TrackerJsonRepository.duplicateTracker(db, tracker.id, "Unnamed", "Copy");
        assertEquals(duplicated, db.trackers().get(0).id);
        assertEquals(1, BackupJsonRepository.importTrackers(db, JsonUtil.trackerToJson(tracker)));
        assertTrue(db.trackers().get(0).id > duplicated);
        Session oldSession = db.session(db.createSession(tracker.id));
        String sessionJson = BackupJsonRepository.exportSessions(db);
        assertEquals(1, BackupJsonRepository.importSessions(db, sessionJson));
        assertTrue(db.sessions().get(0).id > oldSession.id);
    }

    @Test
    public void recordKeysAndNumericValuesMustMatchTheKnownField() throws Exception {
        Tracker tracker = db.trackers().get(0);
        FieldDefinition field = tracker.fields.get(0);
        Session session = db.session(db.createSession(tracker.id));
        db.saveRecords(session, Collections.singletonMap(field.id, Collections.singletonMap(field.key, 10)));
        String before = BackupJsonRepository.exportAll(db);
        for (JSONObject values : new JSONObject[]{new JSONObject().put("wrong", 10),
                new JSONObject().put(field.key, "NaN"), new JSONObject().put(field.key, new JSONObject())}) {
            JSONObject invalid = new JSONObject(before);
            invalid.getJSONArray("sessions").getJSONObject(0).getJSONArray("records").getJSONObject(0)
                    .put("values", values);
            assertThrows(JSONException.class, () -> BackupJsonRepository.importAll(db, invalid.toString()));
            assertEquals(before, BackupJsonRepository.exportAll(db));
        }
    }

    @Test
    public void decimalsRoundTripThroughReopenDuplicateAndBothTrackerImportFormats() throws Exception {
        Tracker tracker = db.trackers().get(0);
        for (int decimals : new int[]{0, 3, 10}) {
            JSONObject edited = new JSONObject(JsonUtil.trackerToJson(db.readTracker(tracker.id)));
            edited.getJSONArray("fields").getJSONObject(1).put("decimals", decimals);
            TrackerJsonRepository.updateTracker(db, tracker.id, edited.toString());
            db.close();
            db = new TrackingDatabase(context);
            assertEquals(decimals, db.readTracker(tracker.id).fields.get(1).decimals);
            long copy = TrackerJsonRepository.duplicateTracker(db, tracker.id, "Unnamed", "Copy");
            assertEquals(decimals, db.readTracker(copy).fields.get(1).decimals);
            String legacy = JsonUtil.trackerToJson(db.readTracker(tracker.id));
            assertEquals(1, BackupJsonRepository.importTrackers(db, legacy));
            assertEquals(decimals, db.trackers().get(0).fields.get(1).decimals);
            JSONObject backup = new JSONObject(BackupJsonRepository.exportTrackers(db));
            JSONArray onlyOriginal = new JSONArray();
            for (int i = 0; i < backup.getJSONArray("trackers").length(); i++) {
                JSONObject row = backup.getJSONArray("trackers").getJSONObject(i);
                if (row.getLong("id") == tracker.id) onlyOriginal.put(row);
            }
            backup.put("trackers", onlyOriginal);
            assertEquals(1, BackupJsonRepository.importTrackers(db, backup.toString()));
            assertEquals(decimals, db.trackers().get(0).fields.get(1).decimals);
        }
        JSONObject old = new JSONObject(JsonUtil.trackerToJson(tracker));
        old.getJSONArray("fields").getJSONObject(1).remove("decimals");
        BackupJsonRepository.importTrackers(db, old.toString());
        assertEquals(1, db.trackers().get(0).fields.get(1).decimals);
    }

    private void resetDb() {
        SQLiteDatabase writable = db.getWritableDatabase();
        writable.delete("field_records", null, null);
        writable.delete("sessions", null, null);
        writable.delete("fields", null, null);
        writable.delete("trackers", null, null);
        writable.delete("sqlite_sequence", null, null);
    }

    private String fixture(String path) throws Exception {
        InputStream input = getClass().getClassLoader().getResourceAsStream(path);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[1024];
        for (int read; (read = input.read(buffer)) != -1; ) {
            output.write(buffer, 0, read);
        }
        return output.toString(StandardCharsets.UTF_8.name());
    }

    private void assertJsonEquals(String expected, String actual) throws Exception {
        assertEquals(new JSONObject(expected).toString(), new JSONObject(actual).toString());
    }
}
