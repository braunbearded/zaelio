package com.zaelio.app;

import static org.junit.Assert.*;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.fragment.app.FragmentActivity;
import androidx.test.core.app.ApplicationProvider;

import com.zaelio.app.theme.ThemeStore;
import com.zaelio.app.ui.AppUi;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.annotation.RealObject;
import org.robolectric.annotation.SQLiteMode;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.util.ReflectionHelpers.ClassParameter;

/** Query budgets are assertions; wall-clock timings are diagnostics, never device benchmarks. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, shadows = OverviewPerformanceTest.QueryCounter.class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public class OverviewPerformanceTest {
    private Context context;
    private TrackingDatabase db;
    private ActivityController<FragmentActivity> controller;
    private ThemeStore theme;
    private AppUi ui;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        context.deleteDatabase("tracking.sqlite");
        context.getSharedPreferences("overview_options", 0).edit().clear().commit();
        db = new TrackingDatabase(context);
        db.getWritableDatabase();
        controller = Robolectric.buildActivity(FragmentActivity.class);
        controller.get().setTheme(R.style.AppTheme);
        controller.setup();
        theme = new ThemeStore(context);
        theme.setLanguage("en");
        ui = new AppUi(controller.get(), theme);
    }

    @After
    public void tearDown() {
        controller.pause().stop().destroy();
        db.close();
        context.deleteDatabase("tracking.sqlite");
    }

    @Test
    public void largeOverviewQueryCountsAndReadRenderMedians() {
        for (int[] size : new int[][]{{10, 100}, {100, 1000}}) {
            populate(size[0], size[1]);
            for (int screen = 0; screen < 3; screen++) {
                long[] samples = new long[3];
                int queries = 0;
                for (int run = -1; run < samples.length; run++) {
                    QueryCounter.sql.clear();
                    long started = System.nanoTime();
                    if (screen == 0) {
                        assertEquals(size[0], db.trackers().size());
                    } else {
                        FrameLayout body = new FrameLayout(controller.get());
                        HomeUi home = new HomeUi(controller.get(), db, theme, ui, id -> {}, id -> {}, () -> {});
                        if (screen == 1) home.renderSessions(body);
                        else home.renderTrackers(body);
                        body.measure(View.MeasureSpec.makeMeasureSpec(320, View.MeasureSpec.EXACTLY),
                                View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY));
                        body.layout(0, 0, 320, 640);
                    }
                    if (run >= 0) samples[run] = System.nanoTime() - started;
                    queries = QueryCounter.sql.size();
                }
                Arrays.sort(samples);
                System.out.printf(Locale.US, "OVERVIEW_BENCH trackers=%d sessions=%d records=%d case=%s queries=%d median_ms=%.2f%n",
                        size[0], size[1], size[1] * 4, new String[]{"read-trackers", "render-sessions", "render-trackers"}[screen],
                        queries, samples[1] / 1_000_000.0);
                assertEquals(screen == 0 ? 2 : screen == 1 ? 3 + (size[1] + 499) / 500 : 3, queries);
            }
        }
    }

    @Test
    public void filteredPreviewBatchKeepsValuesOrderAndDatabaseSnapshotAcrossReopen() throws Exception {
        populate(10, 100);
        String before = BackupJsonRepository.exportAll(db);
        OverviewOptions options = new OverviewOptions(context, "sessions");
        options.trackerIds.add(1L);
        options.sort = 1;
        options.save();
        FrameLayout body = new FrameLayout(controller.get());
        HomeUi home = new HomeUi(controller.get(), db, theme, ui, id -> {}, id -> {}, () -> {});
        QueryCounter.sql.clear();
        home.renderSessions(body);
        assertEquals(4, QueryCounter.sql.size());
        List<String> previews = new ArrayList<>();
        collectPreviews(body, previews);
        assertEquals(10, previews.size());
        for (int i = 0; i < previews.size(); i++) {
            int value = 91 - i * 10;
            assertEquals("Field 3: 00:00:00 · Field 2: " + value + " · Field 1: " + value + ".0 · Field 0: " + value,
                    previews.get(i));
        }
        assertEquals(before, BackupJsonRepository.exportAll(db));
        db.close();
        db = new TrackingDatabase(context);
        assertEquals(before, BackupJsonRepository.exportAll(db));
    }

    private void collectPreviews(View view, List<String> previews) {
        if (view instanceof TextView) {
            String text = ((TextView) view).getText().toString();
            if (text.startsWith("Field 3:")) previews.add(text);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) collectPreviews(group.getChildAt(i), previews);
        }
    }

    private void populate(int trackers, int sessions) {
        SQLiteDatabase sql = db.getWritableDatabase();
        sql.beginTransaction();
        try {
            for (String table : new String[]{"field_records", "sessions", "fields", "trackers"}) sql.delete(table, null, null);
            for (int t = 0; t < trackers; t++) {
                sql.execSQL("INSERT INTO trackers(id,name,description,createdAt,updatedAt,overviewOrder) VALUES(?,?,?,1,2,?)",
                        new Object[]{t + 1, "Tracker " + t, "Description " + t, trackers - t});
                for (int f = 0; f < 4; f++) {
                    sql.execSQL("INSERT INTO fields(id,trackerId,fieldKey,label,type,sortOrder,incrementValue,required,prefillFromPrevious) VALUES(?,?,?,?,?,?,1,0,0)",
                            new Object[]{t * 4 + f + 1, t + 1, "f" + f, "Field " + f, new String[]{"int", "float", "string", "duration"}[f], 3 - f});
                }
            }
            for (int s = 0; s < sessions; s++) {
                int tracker = s % trackers;
                sql.execSQL("INSERT INTO sessions(id,trackerId,createdAt,updatedAt,overviewOrder) VALUES(?,?,?,2,?)",
                        new Object[]{s + 1, tracker + 1, 1000L + s * 86400000L, sessions - s});
                for (int f = 0; f < 4; f++) {
                    sql.execSQL("INSERT INTO field_records(id,sessionId,trackerId,fieldId,fieldKey,valuesJson,createdAt,updatedAt) VALUES(?,?,?,?,?,?,3,4)",
                            new Object[]{s * 4 + f + 1, s + 1, tracker + 1, tracker * 4 + f + 1, "f" + f, "{\"f" + f + "\":" + (s + 1) + "}"});
                }
            }
            sql.setTransactionSuccessful();
        } finally {
            sql.endTransaction();
        }
    }

    @Implements(SQLiteDatabase.class)
    public static class QueryCounter {
        static final List<String> sql = new ArrayList<>();
        @RealObject private SQLiteDatabase database;

        @Implementation
        protected Cursor rawQueryWithFactory(SQLiteDatabase.CursorFactory factory, String statement, String[] args,
                                             String editTable, CancellationSignal signal) {
            sql.add(statement);
            return Shadow.directlyOn(database, SQLiteDatabase.class, "rawQueryWithFactory",
                    ClassParameter.from(SQLiteDatabase.CursorFactory.class, factory), ClassParameter.from(String.class, statement),
                    ClassParameter.from(String[].class, args), ClassParameter.from(String.class, editTable),
                    ClassParameter.from(CancellationSignal.class, signal));
        }
    }
}
