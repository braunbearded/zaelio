package com.zaelio.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertThrows;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import java.util.ArrayList;
import java.util.List;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.SQLiteMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingDatabaseTest {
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
    public void seedCreatesTrainingTrackerWithFields() {
        Tracker tracker = db.trackers().get(0);

        assertEquals("Training", tracker.name);
        assertEquals(4, tracker.fields.size());
    }

    @Test
    public void bulkTrackersMatchSingleReadsIncludingEmptyTemplatesTiesAndMetadata() {
        Tracker seed = db.trackers().get(0);
        long empty = db.insertTracker(db.getWritableDatabase(), "Empty", null);
        db.getWritableDatabase().execSQL("UPDATE fields SET sortOrder=0");
        db.getWritableDatabase().execSQL("UPDATE fields SET required=1,prefillFromPrevious=0,decimals=10,defaultValue=NULL,incrementValue=2.25 WHERE id=?",
                new Object[]{seed.fields.get(1).id});
        db.reorderTrackers(Arrays.asList(empty, seed.id));
        List<Tracker> all = db.trackers();
        assertEquals(empty, all.get(0).id);
        assertTrue(all.get(0).fields.isEmpty());
        assertEquals(null, all.get(0).description);
        for (Tracker tracker : all) {
            Tracker single = db.readTracker(tracker.id);
            assertEquals(JsonUtil.trackerToJson(single), JsonUtil.trackerToJson(tracker));
            assertEquals(single.createdAt, tracker.createdAt);
            assertEquals(single.updatedAt, tracker.updatedAt);
            for (FieldDefinition field : tracker.fields) assertEquals(tracker.id, field.trackerId);
        }
        FieldDefinition changed = all.get(1).fields.get(1);
        assertEquals(seed.fields.get(1).id, changed.id);
        assertEquals(null, changed.defaultValue);
        assertEquals(10, changed.decimals);
        assertEquals(2.25, changed.increment, 0);
        assertTrue(changed.required);
        assertTrue(!changed.prefillFromPrevious);
    }

    @Test
    @Config(sdk = {23, 34}, shadows = OverviewPerformanceTest.QueryCounter.class)
    @SQLiteMode(SQLiteMode.Mode.NATIVE)
    public void batchRecordsHandleApi23BindLimitLongIdsEmptyRowsAndHiddenSessionsWithoutWrites() {
        Tracker tracker = db.trackers().get(0);
        FieldDefinition field = tracker.fields.get(0);
        List<Session> visible = new ArrayList<>();
        long base = 1L << 40;
        SQLiteDatabase sql = db.getWritableDatabase();
        sql.beginTransaction();
        try {
            for (int i = 0; i < 502; i++) {
                Session session = new Session();
                session.id = base + i;
                session.trackerId = tracker.id;
                sql.execSQL("INSERT INTO sessions(id,trackerId,createdAt,updatedAt,overviewOrder) VALUES(?,?,100,200,?)",
                        new Object[]{session.id, tracker.id, i});
                if (i < 501) visible.add(session);
                if (i % 2 == 0 || i == 501) {
                    sql.execSQL("INSERT INTO field_records(id,sessionId,trackerId,fieldId,fieldKey,valuesJson,createdAt,updatedAt) VALUES(?,?,?,?,?,?,333,444)",
                            new Object[]{700000 + i, session.id, tracker.id, field.id, field.key,
                                    "{\"" + field.key + "\":" + (i == 0 ? "null" : i) + "}"});
                }
            }
            sql.setTransactionSuccessful();
        } finally {
            sql.endTransaction();
        }
        OverviewPerformanceTest.QueryCounter.sql.clear();
        assertTrue(db.records(Collections.emptyList()).isEmpty());
        assertEquals(0, OverviewPerformanceTest.QueryCounter.sql.size());
        Map<Long, Map<Long, FieldRecord>> loaded = db.records(visible);
        assertEquals(2, OverviewPerformanceTest.QueryCounter.sql.size());
        assertEquals(501, loaded.size());
        assertTrue(!loaded.containsKey(base + 501));
        for (int i = 0; i < 501; i++) {
            Map<Long, FieldRecord> rows = loaded.get(base + i);
            assertEquals(i % 2 == 0 ? 1 : 0, rows.size());
            if (i % 2 == 0) {
                FieldRecord record = rows.get(field.id);
                assertEquals(700000 + i, record.id);
                assertEquals(base + i, record.sessionId);
                assertEquals(tracker.id, record.trackerId);
                assertEquals(field.id, record.fieldId);
                assertEquals(333, record.createdAt);
                assertEquals(444, record.updatedAt);
                assertEquals("{\"" + field.key + "\":" + (i == 0 ? "null" : i) + "}", record.valuesJson);
            }
            assertEquals(200, db.session(base + i).updatedAt);
        }
        try (Cursor plan = sql.rawQuery("EXPLAIN QUERY PLAN SELECT * FROM field_records WHERE sessionId IN (?,?)",
                new String[]{String.valueOf(base), String.valueOf(base + 500)})) {
            assertTrue(plan.moveToFirst());
            assertTrue(plan.getString(3), plan.getString(3).contains("sqlite_autoindex_field_records_1"));
        }
        assertEquals(9, sql.getVersion());
    }

    @Test
    public void sessionsRecordsPreviousValueAndDeletesWork() {
        Tracker tracker = db.trackers().get(0);
        FieldDefinition reps = tracker.fields.get(0);
        long sessionId = db.createSession(tracker.id);
        Session session = db.session(sessionId);
        Map<String, Object> values = new HashMap<>();
        values.put(reps.key, 10);

        Map<Long, Map<String, Object>> valuesByFieldId = new HashMap<>();
        valuesByFieldId.put(reps.id, values);
        db.saveRecords(session, valuesByFieldId);

        assertEquals(1, db.recordCount(sessionId));
        assertEquals(10, ((Number) db.previousValue(tracker.id, reps.id, reps.key)).intValue());
        db.deleteSession(sessionId);
        assertEquals(0, db.sessions().size());
        assertSame(TrackingDatabase.NO_PREVIOUS, db.previousValue(tracker.id, reps.id, reps.key));
    }

    @Test
    public void saveRecordsWritesFieldsInOneCall() {
        Tracker tracker = db.trackers().get(0);
        long sessionId = db.createSession(tracker.id);
        Session session = db.session(sessionId);
        Map<Long, Map<String, Object>> valuesByFieldId = new HashMap<>();
        for (FieldDefinition field : tracker.fields) {
            Map<String, Object> values = new HashMap<>();
            values.put(field.key, field.key);
            valuesByFieldId.put(field.id, values);
        }

        db.saveRecords(session, valuesByFieldId);

        assertEquals(tracker.fields.size(), db.recordCount(sessionId));
    }

    @Test
    public void saveRecordsUpdatesExistingFieldRecordWithoutReplacingIdentity() {
        Tracker tracker = db.trackers().get(0);
        FieldDefinition reps = tracker.fields.get(0);
        Session session = db.session(db.createSession(tracker.id));
        Map<String, Object> first = new HashMap<>();
        first.put(reps.key, 10);
        Map<Long, Map<String, Object>> firstSave = new HashMap<>();
        firstSave.put(reps.id, first);
        db.saveRecords(session, firstSave);
        db.getWritableDatabase().execSQL("UPDATE field_records SET createdAt=123,updatedAt=124 WHERE sessionId=?",
                new Object[]{session.id});
        FieldRecord before = db.records(session.id).get(reps.id);

        Map<String, Object> second = new HashMap<>();
        second.put(reps.key, 12);
        Map<Long, Map<String, Object>> secondSave = new HashMap<>();
        secondSave.put(reps.id, second);
        db.saveRecords(session, secondSave);

        assertEquals(1, db.recordCount(session.id));
        assertEquals(12, ((Number) db.previousValue(tracker.id, reps.id, reps.key)).intValue());
        FieldRecord after = db.records(session.id).get(reps.id);
        assertEquals(before.id, after.id);
        assertEquals(123, after.createdAt);
        assertTrue(after.updatedAt > before.updatedAt);
    }

    @Test
    public void failedRecordInsertRollsBackEarlierUpdatesAndSessionTimestamp() {
        Tracker tracker = db.trackers().get(0);
        FieldDefinition first = tracker.fields.get(0);
        FieldDefinition second = tracker.fields.get(1);
        Session session = db.session(db.createSession(tracker.id));
        db.saveRecords(session, Collections.singletonMap(first.id, Collections.singletonMap(first.key, 10)));
        FieldRecord before = db.records(session.id).get(first.id);
        long sessionUpdatedAt = db.session(session.id).updatedAt;
        db.getWritableDatabase().execSQL("CREATE TRIGGER reject_record BEFORE INSERT ON field_records BEGIN SELECT RAISE(ABORT,'test failure'); END");
        Map<Long, Map<String, Object>> changed = new LinkedHashMap<>();
        changed.put(first.id, Collections.singletonMap(first.key, 20));
        changed.put(second.id, Collections.singletonMap(second.key, 2.5));

        assertThrows(android.database.sqlite.SQLiteConstraintException.class, () -> db.saveRecords(session, changed));

        assertEquals(1, db.recordCount(session.id));
        assertEquals(before.valuesJson, db.records(session.id).get(first.id).valuesJson);
        assertEquals(before.id, db.records(session.id).get(first.id).id);
        assertEquals(before.updatedAt, db.records(session.id).get(first.id).updatedAt);
        assertEquals(sessionUpdatedAt, db.session(session.id).updatedAt);
    }

    @Test
    public void deleteTrackerRemovesSessionsToo() {
        Tracker tracker = db.trackers().get(0);
        long sessionId = db.createSession(tracker.id);

        db.deleteTracker(tracker.id);

        assertEquals(0, db.trackers().size());
        assertEquals(0, db.sessions().size());
        assertEquals(0, db.recordCount(sessionId));
    }

    @Test
    public void createSessionUsesNewId() {
        Tracker tracker = db.trackers().get(0);

        long first = db.createSession(tracker.id);
        long second = db.createSession(tracker.id);

        assertNotEquals(first, second);
        assertNotNull(db.session(second));
    }

    @Test
    public void overviewOrderPersistsForTrackersAndSessions() {
        Tracker seed = db.trackers().get(0);
        long secondTrackerId = db.insertTracker(db.getWritableDatabase(), "Second", "");
        long firstSessionId = db.createSession(seed.id);
        long secondSessionId = db.createSession(seed.id);

        assertEquals(secondTrackerId, db.trackers().get(0).id);
        assertEquals(secondSessionId, db.sessions().get(0).id);

        db.reorderTrackers(Arrays.asList(seed.id, secondTrackerId));
        db.reorderSessions(Arrays.asList(firstSessionId, secondSessionId));
        db.close();
        db = new TrackingDatabase(context);

        assertEquals(seed.id, db.trackers().get(0).id);
        assertEquals(secondTrackerId, db.trackers().get(1).id);
        assertEquals(firstSessionId, db.sessions().get(0).id);
        assertEquals(secondSessionId, db.sessions().get(1).id);
    }

    @Test
    public void schemaHasNoItemTablesOrFieldColumns() {
        SQLiteDatabase sqlite = db.getReadableDatabase();
        Cursor tables = sqlite.rawQuery("SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name IN ('items','item_records')", null);
        try {
            tables.moveToFirst();
            assertEquals(0, tables.getInt(0));
        } finally {
            tables.close();
        }
        Cursor columns = sqlite.rawQuery("PRAGMA table_info(fields)", null);
        try {
            while (columns.moveToNext()) {
                String name = columns.getString(1);
                assertNotEquals("itemTitle", name);
                assertNotEquals("itemOrder", name);
                assertNotEquals("itemId", name);
                assertNotEquals("u" + "nit", name);
            }
        } finally {
            columns.close();
        }
    }

    @Test
    public void unsupportedUpgradeLeavesOldDatabaseAndVersionIntact() {
        db.close();
        context.deleteDatabase("tracking.sqlite");
        SQLiteDatabase old = SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath("tracking.sqlite"), null);
        old.execSQL("CREATE TABLE trackers(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,description TEXT,createdAt INTEGER NOT NULL,updatedAt INTEGER NOT NULL)");
        old.execSQL("CREATE TABLE items(id INTEGER PRIMARY KEY AUTOINCREMENT,trackerId INTEGER NOT NULL,title TEXT NOT NULL,sortOrder INTEGER NOT NULL)");
        old.execSQL("INSERT INTO trackers(id,name,description,createdAt,updatedAt) VALUES(1,'Old','',100,100)");
        old.execSQL("INSERT INTO items(id,trackerId,title,sortOrder) VALUES(1,1,'Old item',0)");
        old.setVersion(6);
        old.close();

        db = new TrackingDatabase(context);

        assertThrows(android.database.sqlite.SQLiteException.class, () -> db.getReadableDatabase());
        try (SQLiteDatabase unchanged = SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath("tracking.sqlite"), null);
                Cursor cursor = unchanged.rawQuery("SELECT name FROM trackers", null)) {
            assertEquals(6, unchanged.getVersion());
            assertTrue(cursor.moveToFirst());
            assertEquals("Old", cursor.getString(0));
            try (Cursor items = unchanged.rawQuery("SELECT title FROM items", null)) {
                assertTrue(items.moveToFirst());
                assertEquals("Old item", items.getString(0));
            }
        }
    }

    @Test
    public void version8UpgradePreservesAllRowsIdentityTimestampsAndManualOrderAcrossReopen() throws Exception {
        db.close();
        context.deleteDatabase("tracking.sqlite");
        try (SQLiteDatabase old = SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath("tracking.sqlite"), null);
                java.io.InputStream in = getClass().getClassLoader().getResourceAsStream("database-fixtures/v8.sql")) {
            String sql = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            for (String statement : sql.split(";")) {
                if (!statement.trim().isEmpty()) old.execSQL(statement);
            }
        }
        db = new TrackingDatabase(context);
        assertEquals(9, db.getReadableDatabase().getVersion());
        assertEquals(22, db.trackers().get(0).id);
        assertEquals(11, db.trackers().get(1).id);
        assertEquals(42, db.sessions().get(0).id);
        assertEquals(41, db.sessions().get(1).id);
        Tracker tracker = db.readTracker(11);
        assertEquals("Eigener Tracker", tracker.name);
        assertEquals("Beschreibung", tracker.description);
        assertEquals(100, tracker.createdAt);
        assertEquals(200, tracker.updatedAt);
        assertEquals(33, tracker.fields.get(0).id);
        assertEquals(31, tracker.fields.get(1).id);
        assertEquals("8", tracker.fields.get(1).defaultValue);
        assertTrue(tracker.fields.get(1).required);
        assertTrue(tracker.fields.get(1).prefillFromPrevious);
        assertEquals(1, tracker.fields.get(0).decimals);
        FieldRecord record = db.records(41).get(31L);
        assertEquals(51, record.id);
        assertEquals("{\"count\":42}", record.valuesJson);
        assertEquals(900, record.createdAt);
        assertEquals(1000, record.updatedAt);
        assertEquals(500, db.session(41).createdAt);
        assertEquals(600, db.session(41).updatedAt);
        assertEquals("{\"weight\":null}", db.records(42).get(33L).valuesJson);
        assertEquals(1100, db.records(42).get(33L).createdAt);
        assertEquals(1200, db.records(42).get(33L).updatedAt);
        String backup = BackupJsonRepository.exportAll(db);
        db.close();
        db = new TrackingDatabase(context);
        assertEquals(backup, BackupJsonRepository.exportAll(db));
        assertTrue(db.insertTracker(db.getWritableDatabase(), "Neu", "") > 90);
        try (Cursor cursor = db.getReadableDatabase().rawQuery("PRAGMA foreign_key_check", null)) {
            assertEquals(0, cursor.getCount());
        }
    }
}
