package com.zaelio.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import androidx.test.core.app.ApplicationProvider;
import com.google.android.material.textfield.TextInputLayout;
import com.zaelio.app.theme.ThemeStore;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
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
import org.robolectric.shadows.ShadowActivity;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public class MainActivityTest {
    private Context context;
    private ActivityController<MainActivity> controller;
    private Locale originalLocale;

    @Before
    public void setUp() throws Exception {
        originalLocale = Locale.getDefault();
        context = ApplicationProvider.getApplicationContext();
        context.deleteDatabase("tracking.sqlite");
        new ThemeStore(context).setLanguage("de");
        controller = Robolectric.buildActivity(MainActivity.class).setup();
        assertEquals(controller.get().getDatabasePath("tracking.sqlite"),
                controller.get().getApplication().getDatabasePath("tracking.sqlite"));
        assertSame(controller.get().getApplication(), field("transfer", DataTransferViewModel.class).getApplication());
    }

    @After
    public void tearDown() {
        controller.pause().stop().destroy();
        context.deleteDatabase("tracking.sqlite");
        Locale.setDefault(originalLocale);
    }

    @Test
    public void backgroundingAndRecreationFlushSessionBeforeDebounceAndRestoreItsScreen() throws Exception {
        TrackingDatabase db = field("db", TrackingDatabase.class);
        Tracker tracker = db.trackers().get(0);
        long sessionId = db.createSession(tracker.id);
        field("trackerFlowUi", TrackerFlowUi.class).openSession(sessionId);
        input("Notiz").setText("Vor dem Hintergrundwechsel");
        assertEquals(0, db.recordCount(sessionId));

        controller.pause();

        assertEquals("Vor dem Hintergrundwechsel", new JSONObject(db.records(sessionId)
                .get(tracker.fields.get(2).id).valuesJson).getString("note"));
        controller.resume().recreate();
        db = field("db", TrackingDatabase.class);
        assertEquals("Vor dem Hintergrundwechsel", input("Notiz").getText().toString());
        input("Notiz").setText("Vor der Zerstörung");
        controller.pause().stop().destroy();
        try (TrackingDatabase reopened = new TrackingDatabase(context)) {
            assertEquals("Vor der Zerstörung", new JSONObject(reopened.records(sessionId)
                    .get(tracker.fields.get(2).id).valuesJson).getString("note"));
        }
        controller = Robolectric.buildActivity(MainActivity.class).setup();
    }

    @Test
    public void sessionOnlyPickerResultKeepsModeAndNavigationAfterRecreation() throws Exception {
        TrackingDatabase db = field("db", TrackingDatabase.class);
        db.createSession(db.trackers().get(0).id);
        String sessions = BackupJsonRepository.exportSessions(db);
        invoke("showHome", 1);
        invoke("showDataTransferScreen");
        invoke("chooseImportJson", 2);
        ShadowActivity.IntentForResult request = shadowOf(controller.get()).getNextStartedActivityForResult();
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, request.intent.getAction());

        controller.recreate();

        assertEquals(2, (int) field("transferMode", Integer.class));
        assertEquals(1, (int) field("currentTab", Integer.class));
        assertEquals("transfer", field("currentScreen", String.class));
        Uri uri = Uri.parse("content://test/sessions.json");
        shadowOf(context.getContentResolver()).registerInputStream(uri,
                new ByteArrayInputStream(sessions.getBytes(StandardCharsets.UTF_8)));
        assertTrue(controller.get().getActivityResultRegistry().dispatchResult(request.requestCode,
                Activity.RESULT_OK, new Intent().setData(uri)));
        awaitTransfer();
        db = field("db", TrackingDatabase.class);
        assertEquals(1, db.trackers().size());
        assertEquals(String.valueOf(org.robolectric.shadows.ShadowToast.getTextOfLatestToast()), 2, db.sessions().size());
    }

    @Test
    public void exportPickerKeepsSelectedModeAfterRecreationAndCancellationWritesNothing() throws Exception {
        TrackingDatabase db = field("db", TrackingDatabase.class);
        db.createSession(db.trackers().get(0).id);
        invoke("showDataTransferScreen");
        invoke("chooseExportJson", 1);
        ShadowActivity.IntentForResult request = shadowOf(controller.get()).getNextStartedActivityForResult();
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, request.intent.getAction());
        assertTrue(request.intent.getStringExtra(Intent.EXTRA_TITLE).contains("trackers"));
        controller.recreate();
        assertEquals(1, (int) field("transferMode", Integer.class));
        assertEquals("transfer", field("currentScreen", String.class));
        Uri uri = Uri.parse("content://test/trackers.json");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        shadowOf(context.getContentResolver()).registerOutputStream(uri, out);
        assertTrue(controller.get().getActivityResultRegistry().dispatchResult(request.requestCode,
                Activity.RESULT_OK, new Intent().setData(uri)));
        awaitTransfer();
        JSONObject exported = new JSONObject(out.toString("UTF-8"));
        assertEquals(1, exported.getJSONArray("trackers").length());
        assertEquals(0, exported.getJSONArray("sessions").length());
        invoke("chooseExportJson", 2);
        request = shadowOf(controller.get()).getNextStartedActivityForResult();
        assertTrue(controller.get().getActivityResultRegistry().dispatchResult(request.requestCode, Activity.RESULT_CANCELED, null));
        assertEquals(1, field("db", TrackingDatabase.class).sessions().size());
    }

    @Test
    public void destroyingActivityCancelsAllSessionCallbacks() throws Exception {
        TrackingDatabase db = field("db", TrackingDatabase.class);
        long id = db.createSession(db.trackers().get(0).id);
        field("trackerFlowUi", TrackerFlowUi.class).openSession(id);
        input("Notiz").setText("Gesichert");
        controller.destroy();
        shadowOf(Looper.getMainLooper()).idleFor(2, TimeUnit.SECONDS);
        try (TrackingDatabase reopened = new TrackingDatabase(context)) {
            assertEquals(4, reopened.recordCount(id));
        }
        controller = Robolectric.buildActivity(MainActivity.class).setup();
    }

    @Test
    public void importReaderRejectsNullAndOversizedStreamsAndAcceptsExactLimit() throws Exception {
        assertThrows(IOException.class, () -> DataTransferViewModel.readAll(null));
        assertEquals("ä", DataTransferViewModel.readAll(new ByteArrayInputStream("ä".getBytes(StandardCharsets.UTF_8))));
        InputStream oversized = new ByteArrayInputStream(new byte[DataTransferViewModel.MAX_IMPORT_BYTES + 1]);
        assertThrows(IOException.class, () -> DataTransferViewModel.readAll(oversized));
        assertEquals(DataTransferViewModel.MAX_IMPORT_BYTES,
                DataTransferViewModel.readAll(new ByteArrayInputStream(new byte[DataTransferViewModel.MAX_IMPORT_BYTES])).length());
    }

    @Test
    public void batchedWorkerExportFinishesSnapshotBeforeFileWriteAndConcurrentUiRename() throws Exception {
        TrackingDatabase db = field("db", TrackingDatabase.class);
        Tracker tracker = db.trackers().get(0);
        FieldDefinition field = tracker.fields.get(0);
        android.database.sqlite.SQLiteDatabase sql = db.getWritableDatabase();
        sql.beginTransaction();
        try {
            for (int i = 1; i <= 501; i++) {
                sql.execSQL("INSERT INTO sessions(id,trackerId,createdAt,updatedAt) VALUES(?,?,1,2)", new Object[]{i, tracker.id});
                sql.execSQL("INSERT INTO field_records(sessionId,trackerId,fieldId,fieldKey,valuesJson,createdAt,updatedAt) VALUES(?,?,?,?,?,1,2)",
                        new Object[]{i, tracker.id, field.id, field.key, "{\"" + field.key + "\":" + i + "}"});
            }
            sql.setTransactionSuccessful();
        } finally { sql.endTransaction(); }
        String snapshot = BackupJsonRepository.exportAll(db);
        CountDownLatch writing = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicReference<Thread> writer = new AtomicReference<>();
        ByteArrayOutputStream output = new ByteArrayOutputStream() {
            @Override public synchronized void write(byte[] buffer, int offset, int length) {
                writer.set(Thread.currentThread());
                writing.countDown();
                try {
                    if (!release.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("test timeout");
                } catch (InterruptedException e) { throw new IllegalStateException(e); }
                super.write(buffer, offset, length);
            }
        };
        Uri uri = Uri.parse("content://test/export-snapshot.json");
        shadowOf(context.getContentResolver()).registerOutputStream(uri, output);
        try {
            assertTrue(field("transfer", DataTransferViewModel.class).start(uri, false, 0, "Imported"));
            assertTrue(writing.await(5, TimeUnit.SECONDS));
            assertFalse(writer.get() == Looper.getMainLooper().getThread());
            JSONObject rename = new JSONObject(JsonUtil.trackerToJson(tracker));
            rename.getJSONArray("fields").getJSONObject(0).put("key", "renamed");
            TrackerJsonRepository.updateTracker(db, tracker.id, rename.toString());
            assertFalse(snapshot.equals(BackupJsonRepository.exportAll(db)));
        } finally { release.countDown(); }
        awaitTransfer();
        assertEquals(snapshot, output.toString("UTF-8"));
        assertEquals(501, new JSONObject(output.toString("UTF-8")).getJSONArray("sessions").length());
    }

    @Test
    public void workerDoesNotBlockUiAndSurvivesRecreationWithItsOriginalMode() throws Exception {
        TrackingDatabase db = field("db", TrackingDatabase.class);
        String json = BackupJsonRepository.exportAll(db);
        Uri uri = Uri.parse("content://test/blocked.json");
        CountDownLatch reading = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicReference<Thread> readerThread = new AtomicReference<>();
        registerBlockedInput(uri, json, reading, release, readerThread);
        invoke("showDataTransferScreen");
        DataTransferViewModel transfer = field("transfer", DataTransferViewModel.class);
        android.database.sqlite.SQLiteDatabase oldUiDb = db.getReadableDatabase();
        try {
            assertTrue(transfer.start(uri, true, 1, "Imported"));
            assertTrue(reading.await(5, TimeUnit.SECONDS));
            assertFalse(readerThread.get() == Looper.getMainLooper().getThread());
            assertFalse(transfer.start(uri, true, 0, "Other"));
            AtomicBoolean heartbeat = new AtomicBoolean();
            new android.os.Handler(Looper.getMainLooper()).post(() -> heartbeat.set(true));
            shadowOf(Looper.getMainLooper()).idle();
            assertTrue(heartbeat.get());
            invoke("chooseExportJson", 2);
            assertTrue(shadowOf(controller.get()).getNextStartedActivityForResult() == null);
            controller.recreate();
            assertSame(transfer, field("transfer", DataTransferViewModel.class));
            assertFalse(oldUiDb.isOpen());
            assertTrue(transfer.isBusy());
        } finally {
            release.countDown();
        }
        awaitTransfer();
        assertEquals(2, field("db", TrackingDatabase.class).trackers().size());
        assertEquals(0, field("db", TrackingDatabase.class).sessions().size());
    }

    @Test
    public void destroyedActivityDoesNotOwnWorkerDatabaseAndFailedImportsAllowRetry() throws Exception {
        TrackingDatabase db = field("db", TrackingDatabase.class);
        String json = BackupJsonRepository.exportAll(db);
        Uri uri = Uri.parse("content://test/destroyed.json");
        CountDownLatch reading = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        registerBlockedInput(uri, json, reading, release, new AtomicReference<>());
        DataTransferViewModel oldTransfer = field("transfer", DataTransferViewModel.class);
        try {
            assertTrue(oldTransfer.start(uri, true, 1, "Imported"));
            assertTrue(reading.await(5, TimeUnit.SECONDS));
            controller.pause().stop().destroy();
            controller = Robolectric.buildActivity(MainActivity.class).setup();
            assertFalse(oldTransfer == field("transfer", DataTransferViewModel.class));
        } finally {
            release.countDown();
        }
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (oldTransfer.result().getValue() == null && System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(10);
        }
        assertNotNull(oldTransfer.result().getValue());
        assertTrue(oldTransfer.result().getValue().error == null);
        assertEquals(2, field("db", TrackingDatabase.class).trackers().size());
        DataTransferViewModel transfer = field("transfer", DataTransferViewModel.class);
        Uri malformed = Uri.parse("content://test/malformed.json");
        shadowOf(context.getContentResolver()).registerInputStream(malformed, new ByteArrayInputStream("bad json".getBytes(StandardCharsets.UTF_8)));
        assertTrue(transfer.start(malformed, true, 0, "Imported"));
        awaitTransfer();
        assertEquals(2, field("db", TrackingDatabase.class).trackers().size());
        shadowOf(context.getContentResolver()).registerInputStream(uri, new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
        assertTrue(transfer.start(uri, true, 1, "Imported"));
        awaitTransfer();
        assertEquals(3, field("db", TrackingDatabase.class).trackers().size());
    }

    @Test
    public void editorPauseAndRecreationFlushPendingNameAndNewFieldIds() throws Exception {
        field("trackerFlowUi", TrackerFlowUi.class).createTracker();
        input("Tracker-Name").setText("Entwurf");
        controller.pause();
        Tracker created = field("db", TrackingDatabase.class).trackers().get(0);
        assertEquals("Entwurf", created.name);
        controller.resume().recreate();
        assertEquals("Entwurf", input("Tracker-Name").getText().toString());
        input("Tracker-Name").setText("Fortgesetzt");
        controller.pause();
        assertEquals(created.id, field("db", TrackingDatabase.class).trackers().get(0).id);
        assertEquals("Fortgesetzt", field("db", TrackingDatabase.class).readTracker(created.id).name);
    }

    @Test
    public void unsupportedSchemaShowsAnErrorInsteadOfCrashingOrResettingData() throws Exception {
        field("db", TrackingDatabase.class).getWritableDatabase().setVersion(7);
        controller.pause().stop().destroy();
        controller = Robolectric.buildActivity(MainActivity.class).setup();
        assertEquals("database-error", field("currentScreen", String.class));
        try (android.database.sqlite.SQLiteDatabase raw = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(
                context.getDatabasePath("tracking.sqlite"), null);
                android.database.Cursor cursor = raw.rawQuery("SELECT name FROM trackers", null)) {
            assertEquals(7, raw.getVersion());
            assertTrue(cursor.moveToFirst());
            assertEquals("Training", cursor.getString(0));
        }
    }

    private void registerBlockedInput(Uri uri, String json, CountDownLatch reading, CountDownLatch release,
            AtomicReference<Thread> readerThread) {
        AtomicBoolean first = new AtomicBoolean(true);
        shadowOf(context.getContentResolver()).registerInputStream(uri, new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)) {
            @Override public synchronized int read(byte[] buffer, int offset, int length) {
                if (first.compareAndSet(true, false)) {
                    readerThread.set(Thread.currentThread());
                    reading.countDown();
                    try {
                        if (!release.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("test timeout");
                    } catch (InterruptedException e) {
                        throw new IllegalStateException(e);
                    }
                }
                return super.read(buffer, offset, length);
            }
        });
    }

    @Test
    public void fabAndNavigationDescribeTheirActionsAndSelectionAcrossLanguages() throws Exception {
        ThemeStore theme = new ThemeStore(context);
        for (String language : new String[]{"de", "en", "es"}) {
            theme.setLanguage(language);
            for (int tab = 0; tab < 2; tab++) {
                invoke("showHome", tab);
                ViewGroup screen = (ViewGroup) ((ViewGroup) controller.get().findViewById(android.R.id.content)).getChildAt(0);
                ViewGroup body = (ViewGroup) screen.getChildAt(1);
                View fab = body.getChildAt(1);
                assertEquals(I18n.translate(tab == 0 ? "Neue Session" : "Neuen Tracker anlegen", language), fab.getContentDescription());
                ViewGroup nav = (ViewGroup) screen.getChildAt(2);
                assertTrue(nav.getChildAt(tab).isSelected());
                assertFalse(nav.getChildAt(1 - tab).isSelected());
                assertEquals(I18n.translate(tab == 0 ? "Sessions" : "Tracker", language), nav.getChildAt(tab).getContentDescription());
                fab.performClick();
                android.os.Bundle state = new android.os.Bundle();
                field("trackerFlowUi", TrackerFlowUi.class).saveState(state);
                assertEquals(tab == 0 ? "choose" : "editor", state.getString("flowScreen"));
            }
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w360dp-h640dp-mdpi")
    public void languageAndNightSettingsRecreateWithScrollAndAccentChangesKeepCrossfade() throws Exception {
        invoke("showHome", 1);
        invoke("showSettingsScreen");
        measureSettingsScreen();
        android.widget.ScrollView scroll = (android.widget.ScrollView) field("root", android.widget.LinearLayout.class).getChildAt(1);
        scroll.scrollTo(0, 120);
        assertEquals(120, scroll.getScrollY());
        MainActivity old = controller.get();
        controller.get().findViewById(9053).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse(old == controller.get());
        assertEquals("settings", field("currentScreen", String.class));
        assertEquals(1, (int) field("currentTab", Integer.class));
        assertEquals("es", Locale.getDefault().getLanguage());
        assertTrue(new ThemeStore(context).nativeConfigurationMatches(controller.get()));
        measureSettingsScreen();
        scroll = (android.widget.ScrollView) field("root", android.widget.LinearLayout.class).getChildAt(1);
        assertEquals(120, scroll.getScrollY());
        old = controller.get();
        controller.get().findViewById(9403).performClick();
        shadowOf(Looper.getMainLooper()).idleFor(200, TimeUnit.MILLISECONDS);
        assertSame(old, controller.get());
        android.util.TypedValue value = new android.util.TypedValue();
        controller.get().getTheme().resolveAttribute(androidx.appcompat.R.attr.colorPrimary, value, true);
        assertEquals(new ThemeStore(context).accentTextColor(), value.data);
        old = controller.get();
        controller.get().findViewById(9002).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse(old == controller.get());
        assertTrue(new ThemeStore(context).nativeConfigurationMatches(controller.get()));
        assertEquals("settings", field("currentScreen", String.class));
        controller.get().findViewById(9050).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals("en", Locale.getDefault().getLanguage());
        assertEquals("en", new ThemeStore(context).resolvedLanguage());
    }

    private void measureSettingsScreen() throws Exception {
        View root = field("root", android.widget.LinearLayout.class);
        root.measure(View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 360, 640);
    }

    private void awaitTransfer() throws Exception {
        DataTransferViewModel transfer = field("transfer", DataTransferViewModel.class);
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (transfer.isBusy() && System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(10);
        }
        assertTrue("Transfer did not finish", !transfer.isBusy());
    }

    private EditText input(String hint) {
        TextInputLayout layout = findInput(controller.get().findViewById(android.R.id.content), hint);
        assertNotNull(layout);
        return layout.getEditText();
    }

    private TextInputLayout findInput(View view, String hint) {
        if (view instanceof TextInputLayout && hint.contentEquals(((TextInputLayout) view).getHint())) {
            return (TextInputLayout) view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextInputLayout found = findInput(group.getChildAt(i), hint);
                if (found != null) return found;
            }
        }
        return null;
    }

    private <T> T field(String name, Class<T> type) throws Exception {
        Field field = MainActivity.class.getDeclaredField(name);
        field.setAccessible(true);
        return type.cast(field.get(controller.get()));
    }

    private void invoke(String name, int... args) throws Exception {
        Method method = args.length == 0 ? MainActivity.class.getDeclaredMethod(name)
                : MainActivity.class.getDeclaredMethod(name, int.class);
        method.setAccessible(true);
        if (args.length == 0) method.invoke(controller.get()); else method.invoke(controller.get(), args[0]);
    }
}
