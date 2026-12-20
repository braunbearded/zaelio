package com.zaelio.app;

import static org.junit.Assert.*;

import android.content.Context;
import android.database.Cursor;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import com.zaelio.app.theme.ThemeStore;
import java.util.ArrayList;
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
import org.robolectric.annotation.SQLiteMode;
import org.robolectric.util.ReflectionHelpers;
import org.robolectric.util.ReflectionHelpers.ClassParameter;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {23, 34})
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public class DataReadErrorTest {
    private Context context;
    private TrackingDatabase db;
    private ActivityController<MainActivity> controller;
    private Locale locale;
    private static final String TITLE = "Daten konnten nicht gelesen werden";

    @Before
    public void setUp() {
        locale = Locale.getDefault();
        context = ApplicationProvider.getApplicationContext();
        context.deleteDatabase("tracking.sqlite");
        db = new TrackingDatabase(context);
        db.getWritableDatabase();
    }

    @After
    public void tearDown() {
        if (controller != null) controller.pause().stop().destroy();
        db.close();
        context.deleteDatabase("tracking.sqlite");
        Locale.setDefault(locale);
    }

    @Test
    public void unreadableSessionHasSafeOverviewFlowRetryBackAndRecreationWithoutDataChanges() {
        Tracker tracker = db.trackers().get(0);
        FieldDefinition field = tracker.fields.get(2);
        long session = db.createSession(tracker.id);
        db.getWritableDatabase().execSQL("INSERT INTO field_records(sessionId,trackerId,fieldId,fieldKey,valuesJson,createdAt,updatedAt) VALUES(?,?,?,?,?,1,2)",
                new Object[]{session, tracker.id, field.id, field.key, "{\"note\":\"" + "x".repeat(3_000_000) + "\"}"});
        for (String language : new String[]{"de", "en", "es"}) {
            new ThemeStore(context).setLanguage(language);
            controller = Robolectric.buildActivity(MainActivity.class).setup();
            assertTitle(language);
            button(I18n.translate("Erneut versuchen", language)).performClick();
            assertTitle(language);
            ReflectionHelpers.callInstanceMethod(controller.get(), "showHome", ClassParameter.from(int.class, 1));
            assertTrue(texts(root()).stream().anyMatch(t -> "Training".contentEquals(t.getText())));
            TrackerFlowUi flow = ReflectionHelpers.getField(controller.get(), "trackerFlowUi");
            flow.openSession(session);
            assertTitle(language);
            Bundle state = new Bundle();
            flow.saveState(state);
            assertEquals("session", state.getString("flowScreen"));
            assertEquals(session, state.getLong("flowId"));
            controller.recreate();
            assertTitle(language);
            button(I18n.translate("Zurück", language)).performClick();
            assertTitle(language); // Overview still cannot preview the offending record, but menu/nav stay usable.
            ReflectionHelpers.callInstanceMethod(controller.get(), "showDataTransferScreen");
            assertNotNull(button(I18n.translate("Exportieren", language)));
            ReflectionHelpers.callInstanceMethod(controller.get(), "showSettingsScreen");
            assertTrue(texts(root()).stream().anyMatch(t -> I18n.translate("Einstellungen", language).contentEquals(t.getText())));
            java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
            android.net.Uri uri = android.net.Uri.parse("content://test/unreadable-export.json");
            org.robolectric.Shadows.shadowOf(context.getContentResolver()).registerOutputStream(uri, output);
            DataTransferViewModel transfer = ReflectionHelpers.getField(controller.get(), "transfer");
            assertTrue(transfer.start(uri, false, 0, "Imported"));
            long deadline = System.nanoTime() + 10_000_000_000L;
            while (transfer.isBusy() && System.nanoTime() < deadline) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
                try { Thread.sleep(5); } catch (InterruptedException e) { throw new AssertionError(e); }
            }
            assertFalse(transfer.isBusy());
            assertEquals(0, output.size());
            assertTrue(org.robolectric.shadows.ShadowToast.getTextOfLatestToast().contains(I18n.translate(
                    "Ein gespeicherter Text ist für Android zu groß. Deine Daten wurden nicht verändert.", language)));
            controller.pause().stop().destroy();
            controller = null;
        }
        try (Cursor row = db.getReadableDatabase().rawQuery("SELECT length(valuesJson),createdAt,updatedAt FROM field_records", null)) {
            assertTrue(row.moveToFirst());
            assertEquals(3_000_011, row.getLong(0));
            assertEquals(1, row.getLong(1));
            assertEquals(2, row.getLong(2));
        }
        assertEquals(1, db.recordCount(session));
    }

    @Test
    public void unreadableTrackerMetadataDoesNotCrashSelectionEditorOrSessionAndKeepsOriginalData() {
        Tracker tracker = db.trackers().get(0);
        long session = db.createSession(tracker.id);
        db.getWritableDatabase().execSQL("UPDATE fields SET defaultValue=? WHERE id=?",
                new Object[]{"x".repeat(3_000_000), tracker.fields.get(2).id});
        new ThemeStore(context).setLanguage("de");
        controller = Robolectric.buildActivity(MainActivity.class).setup();
        assertTitle("de");
        TrackerFlowUi flow = ReflectionHelpers.getField(controller.get(), "trackerFlowUi");
        flow.chooseTracker();
        assertTitle("de");
        button("Erneut versuchen").performClick();
        assertTitle("de");
        flow.editTracker(tracker.id);
        assertTitle("de");
        flow.openSession(session);
        assertTitle("de");
        assertTrue(flow.flushChanges()); // Error screen has no active form/timer/save callbacks.
        button("Zurück").performClick();
        ReflectionHelpers.callInstanceMethod(controller.get(), "showAboutScreen");
        assertTrue(texts(root()).stream().anyMatch(t -> "Über die App".contentEquals(t.getText())));
        try (Cursor row = db.getReadableDatabase().rawQuery("SELECT length(defaultValue) FROM fields WHERE id=?",
                new String[]{String.valueOf(tracker.fields.get(2).id)})) {
            assertTrue(row.moveToFirst());
            assertEquals(3_000_000, row.getInt(0));
        }
        assertEquals(0, db.recordCount(session));
    }

    private void assertTitle(String language) {
        assertTrue(texts(root()).stream().anyMatch(t -> I18n.translate(TITLE, language).contentEquals(t.getText())));
    }

    private View root() { return controller.get().findViewById(android.R.id.content); }

    private Button button(String label) {
        return (Button) texts(root()).stream().filter(t -> t instanceof Button && label.contentEquals(t.getText())).findFirst().get();
    }

    private List<TextView> texts(View view) {
        List<TextView> out = new ArrayList<>();
        if (view instanceof TextView) out.add((TextView) view);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) out.addAll(texts(group.getChildAt(i)));
        }
        return out;
    }
}
