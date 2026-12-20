package com.zaelio.app;

import static org.junit.Assert.*;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.os.Handler;
import android.os.Looper;
import androidx.fragment.app.FragmentActivity;
import androidx.test.core.app.ApplicationProvider;
import com.zaelio.app.theme.ThemeStore;
import com.zaelio.app.ui.AppUi;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.SQLiteMode;
import org.robolectric.util.ReflectionHelpers;
import org.robolectric.util.ReflectionHelpers.ClassParameter;

/** JVM allocation/time diagnostics, not peak memory or Android-device benchmarks. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, shadows = OverviewPerformanceTest.QueryCounter.class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public class DataReadPerformanceTest {
    private Context context;
    private TrackingDatabase db;
    private ActivityController<FragmentActivity> controller;
    private TrackerFlowUi flow;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        context.deleteDatabase("tracking.sqlite");
        db = new TrackingDatabase(context);
        db.getWritableDatabase();
        controller = Robolectric.buildActivity(FragmentActivity.class);
        controller.get().setTheme(R.style.AppTheme);
        controller.setup();
        ThemeStore theme = new ThemeStore(context);
        flow = new TrackerFlowUi(controller.get(), db, theme, new AppUi(controller.get(), theme),
                new Handler(Looper.getMainLooper()), () -> {}, () -> {}, back -> {});
    }

    @After
    public void tearDown() {
        flow.closeScreen();
        controller.pause().stop().destroy();
        db.close();
        context.deleteDatabase("tracking.sqlite");
    }

    @Test
    public void prefillAndExportQueryBudgetsAndJvmMedians() throws Exception {
        // Android's test compile classpath omits JVM management APIs; reflection keeps this test-only.
        Object memory = Class.forName("java.lang.management.ManagementFactory").getMethod("getThreadMXBean").invoke(null);
        for (int[] size : new int[][]{{10, 10}, {100, 100}, {501, 501}}) {
            populate(size[0], size[1]);
            Session session = db.session(db.createSession(1));
            Tracker tracker = db.readTracker(1);
            String expectedExport = BackupJsonRepository.exportAll(db);
            for (int mode = 0; mode < 4; mode++) {
                long[] times = new long[3];
                long[] allocations = new long[3];
                int queries = 0;
                int bytes = 0;
                for (int run = -1; run < 3; run++) {
                    OverviewPerformanceTest.QueryCounter.sql.clear();
                    long allocated = allocatedBytes(memory);
                    long started = System.nanoTime();
                    Object result = mode == 0 ? ReflectionHelpers.callInstanceMethod(flow, "initialValues",
                            ClassParameter.from(Session.class, session), ClassParameter.from(java.util.List.class, tracker.fields))
                            : mode == 1 ? BackupJsonRepository.exportAll(db)
                            : mode == 2 ? BackupJsonRepository.exportSessions(db) : BackupJsonRepository.exportTrackers(db);
                    long elapsed = System.nanoTime() - started;
                    long used = allocatedBytes(memory) - allocated;
                    queries = OverviewPerformanceTest.QueryCounter.sql.size();
                    if (mode == 0) {
                        Map<?, ?> values = (Map<?, ?>) result;
                        assertEquals(size[0], values.size());
                        assertEquals(size[1], ((Number) values.get("f0")).intValue());
                    } else {
                        bytes = ((String) result).getBytes(StandardCharsets.UTF_8).length;
                        if (mode == 1) assertEquals(expectedExport, result);
                        JSONObject root = new JSONObject((String) result);
                        assertEquals(mode == 2 ? 0 : 1, root.getJSONArray("trackers").length());
                        assertEquals(mode == 3 ? 0 : size[1] + 1, root.getJSONArray("sessions").length());
                    }
                    if (run >= 0) { times[run] = elapsed; allocations[run] = used; }
                }
                Arrays.sort(times);
                Arrays.sort(allocations);
                System.out.printf(java.util.Locale.US,
                        "DATA_READ_BENCH fields=%d sessions=%d case=%s queries=%d median_ms=%.2f median_allocated_bytes=%d json_utf8_bytes=%d%n",
                        size[0], size[1] + 1, new String[]{"prefill", "export-all", "export-sessions", "export-trackers"}[mode],
                        queries, times[1] / 1_000_000.0, allocations[1], bytes);
                assertEquals(mode == 0 ? 1 + (size[0] + 499) / 500 : mode == 1 ? 3 + (size[1] + 500) / 500
                        : mode == 2 ? 1 + (size[1] + 500) / 500 : 2, queries);
            }
        }
    }

    @Test
    @Config(sdk = {23, 34})
    public void batchedPrefillKeepsLatestNullMissingStoredDefaultsAndOwnershipWithoutWrites() throws Exception {
        populate(501, 3);
        SQLiteDatabase sql = db.getWritableDatabase();
        // Most recently updated, not most recently created session; newest empty/missing values must not fall back to older history.
        sql.execSQL("UPDATE field_records SET valuesJson='{\"f0\":null}',updatedAt=100 WHERE sessionId=1");
        sql.execSQL("UPDATE field_records SET valuesJson='{}' WHERE fieldId=2");
        sql.execSQL("UPDATE fields SET prefillFromPrevious=0 WHERE id=3");
        sql.execSQL("UPDATE fields SET defaultValue='42' WHERE id=4");
        sql.execSQL("DELETE FROM field_records WHERE fieldId=4");
        sql.execSQL("UPDATE field_records SET valuesJson='invalid but not requested' WHERE fieldId=3");
        long other = db.insertTracker(sql, "Other", "");
        long foreign = db.insertField(sql, other, "foreign", "Foreign", "int", 0, "9", 1, true);
        Session target = db.session(db.createSession(1));
        db.saveRecords(target, java.util.Collections.singletonMap(5L, java.util.Collections.singletonMap("f4", 99)));
        db.saveRecords(db.session(db.createSession(other)), java.util.Collections.singletonMap(foreign, java.util.Collections.singletonMap("foreign", 88)));
        Tracker tracker = db.readTracker(1);
        OverviewPerformanceTest.QueryCounter.sql.clear();
        Map<String, Object> values = ReflectionHelpers.callInstanceMethod(flow, "initialValues",
                ClassParameter.from(Session.class, target), ClassParameter.from(java.util.List.class, tracker.fields));
        assertEquals(2, OverviewPerformanceTest.QueryCounter.sql.size()); // Only 499 missing, enabled fields.
        assertTrue(values.containsKey("f0"));
        assertNull(values.get("f0"));
        assertEquals(7L, values.get("f1"));
        assertEquals(7L, values.get("f2"));
        assertEquals(42L, values.get("f3"));
        assertEquals(99, values.get("f4"));
        assertEquals(3, values.get("f500"));
        assertEquals(1, db.records(target.id).size());
        assertTrue(db.previousValues(other, tracker.fields).isEmpty());
        assertTrue(db.previousValues(1, java.util.Collections.emptyList()).isEmpty());
        // An existing empty record, like an existing explicit null, suppresses previous/default lookup.
        sql.execSQL("UPDATE field_records SET valuesJson='{}' WHERE sessionId=?", new Object[]{target.id});
        values = ReflectionHelpers.callInstanceMethod(flow, "initialValues",
                ClassParameter.from(Session.class, target), ClassParameter.from(java.util.List.class, tracker.fields));
        assertFalse(values.containsKey("f4"));
    }

    private long allocatedBytes(Object memory) throws Exception {
        return (Long) Class.forName("com.sun.management.ThreadMXBean").getMethod("getThreadAllocatedBytes", long.class)
                .invoke(memory, Thread.currentThread().getId());
    }

    private void populate(int fields, int sessions) {
        SQLiteDatabase sql = db.getWritableDatabase();
        sql.beginTransaction();
        try {
            for (String table : new String[]{"field_records", "sessions", "fields", "trackers"}) sql.delete(table, null, null);
            sql.execSQL("INSERT INTO trackers(id,name,description,createdAt,updatedAt) VALUES(1,'Tracker','',1,2)");
            for (int f = 0; f < fields; f++) {
                sql.execSQL("INSERT INTO fields(id,trackerId,fieldKey,label,type,sortOrder,defaultValue,incrementValue,required,prefillFromPrevious) VALUES(?,1,?,?,'int',?, '7',1,0,1)",
                        new Object[]{f + 1, "f" + f, "Field " + f, f});
            }
            for (int s = 0; s < sessions; s++) {
                sql.execSQL("INSERT INTO sessions(id,trackerId,createdAt,updatedAt) VALUES(?,1,1,2)", new Object[]{s + 1});
                // A long history for f0 plus one latest record per other field, avoiding a quadratic JSON fixture.
                int count = s == sessions - 1 ? fields : 1;
                for (int f = 0; f < count; f++) {
                    sql.execSQL("INSERT INTO field_records(sessionId,trackerId,fieldId,fieldKey,valuesJson,createdAt,updatedAt) VALUES(?,1,?,?,?,3,?)",
                            new Object[]{s + 1, f + 1, "f" + f, "{\"f" + f + "\":" + (s + 1) + "}", s + 4});
                }
            }
            sql.setTransactionSuccessful();
        } finally { sql.endTransaction(); }
    }
}
