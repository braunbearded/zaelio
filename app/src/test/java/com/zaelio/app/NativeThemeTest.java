package com.zaelio.app;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.Dialog;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.os.ConfigurationCompat;
import androidx.test.core.app.ApplicationProvider;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.chip.Chip;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.textfield.TextInputLayout;
import com.zaelio.app.theme.ThemeStore;
import com.zaelio.app.ui.AppUi;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.function.Predicate;
import java.util.concurrent.TimeUnit;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.SQLiteMode;
import org.robolectric.shadows.ShadowDialog;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {23, 34}, qualifiers = "en-rUS")
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public class NativeThemeTest {
    private Context context;
    private Locale originalLocale;
    private TimeZone originalTimeZone;
    private ActivityController<MainActivity> controller;

    @Before
    public void setUp() {
        originalLocale = Locale.getDefault();
        originalTimeZone = TimeZone.getDefault();
        context = ApplicationProvider.getApplicationContext();
        context.getSharedPreferences("app_settings", 0).edit().clear().commit();
        context.getSharedPreferences("overview_options", 0).edit().clear().commit();
        context.deleteDatabase("tracking.sqlite");
    }

    @After
    public void tearDown() {
        for (Dialog dialog : ShadowDialog.getShownDialogs()) dialog.dismiss();
        if (controller != null) controller.pause().stop().destroy();
        context.deleteDatabase("tracking.sqlite");
        Locale.setDefault(originalLocale);
        TimeZone.setDefault(originalTimeZone);
    }

    @Test
    public void datePickerUsesSelectedLocaleMonthNamesAndNativePaletteAcrossThemes() {
        ThemeStore theme = new ThemeStore(context);
        for (String language : new String[]{"de", "en", "es"}) {
            theme.setLanguage(language);
            for (int mode : new int[]{ThemeStore.THEME_LIGHT, ThemeStore.THEME_DARK}) {
                theme.setThemeMode(mode);
                theme.setAccentIndex(mode == ThemeStore.THEME_DARK ? 2 : 3);
                if (controller == null) controller = Robolectric.buildActivity(MainActivity.class).setup();
                else controller.recreate();
                MainActivity activity = controller.get();
                assertEquals(language, Locale.getDefault().getLanguage());
                assertEquals(language, ConfigurationCompat.getLocales(activity.getResources().getConfiguration()).get(0).getLanguage());
                assertTrue(theme.nativeConfigurationMatches(activity));
                try (TrackingDatabase db = new TrackingDatabase(context)) {
                    Tracker tracker = db.trackers().get(0);
                    for (Session session : db.sessions()) db.deleteSession(session.id);
                    long id = db.createSession(tracker.id);
                    Calendar date = Calendar.getInstance(TimeZone.getDefault(), Locale.US);
                    date.clear();
                    date.set(2026, Calendar.JANUARY, 10, 12, 0);
                    db.getWritableDatabase().execSQL("UPDATE sessions SET createdAt=? WHERE id=?", new Object[]{date.getTimeInMillis(), id});
                    AppUi ui = new AppUi(activity, theme);
                    new OverviewFilterUi(activity, theme, ui, () -> {}).show(
                            new OverviewOptions(activity, "sessions"), true, db.trackers(), db.sessions());
                    Dialog dialog = ShadowDialog.getLatestDialog();
                    find(dialog.getWindow().getDecorView(), Chip.class,
                            view -> ui.t("Eigener Zeitraum").contentEquals(view.getText())).get(0).performClick();
                    find(dialog.getWindow().getDecorView(), TextInputLayout.class,
                            view -> ui.t("Von").contentEquals(view.getHint())).get(0).getEditText().performClick();
                    activity.getSupportFragmentManager().executePendingTransactions();
                    shadowOf(Looper.getMainLooper()).idleFor(300, TimeUnit.MILLISECONDS);
                    MaterialDatePicker<?> picker = (MaterialDatePicker<?>) activity.getSupportFragmentManager().findFragmentByTag("overview-date");
                    assertNotNull(picker);
                    View pickerView = picker.requireView();
                    Button cancel = pickerView.findViewById(com.google.android.material.R.id.cancel_button);
                    assertEquals(ui.t("Abbrechen"), cancel.getText().toString());
                    TextView month = pickerView.findViewById(com.google.android.material.R.id.month_navigation_fragment_toggle);
                    String expectedMonth = "de".equals(language) ? "januar" : "es".equals(language) ? "enero" : "january";
                    assertTrue(month.getText().toString(), month.getText().toString().toLowerCase(theme.locale()).contains(expectedMonth));
                    assertEquals(theme.accentTextColor(), color(pickerView.getContext(), androidx.appcompat.R.attr.colorPrimary));
                    assertEquals(theme.surfaceAltColor(), color(pickerView.getContext(), com.google.android.material.R.attr.colorSurfaceContainerHigh));
                    GridView grid = find(pickerView, GridView.class, view -> view.getAdapter() != null && view.getAdapter().getCount() > 7).get(0);
                    long selected = OverviewOptions.utcDay(2026, Calendar.JANUARY, 10);
                    int selectedCells = 0;
                    for (int index = 0; index < grid.getAdapter().getCount(); index++) {
                        if (Long.valueOf(selected).equals(grid.getAdapter().getItem(index))) {
                            TextView cell = (TextView) grid.getAdapter().getView(index, null, grid);
                            assertEquals(color(cell.getContext(), com.google.android.material.R.attr.colorOnPrimary), cell.getCurrentTextColor());
                            selectedCells++;
                        }
                    }
                    assertEquals(1, selectedCells);
                    picker.dismissNow();
                    dialog.dismiss();
                }
            }
        }
    }

    @Test
    public void systemChoiceUsesDeviceResourcesRatherThanPreviouslySelectedProcessLocale() {
        ThemeStore theme = new ThemeStore(context);
        theme.setLanguage("es");
        theme.setThemeMode(ThemeStore.THEME_DARK);
        controller = Robolectric.buildActivity(MainActivity.class).setup();
        assertEquals("es", Locale.getDefault().getLanguage());
        assertEquals("en", ConfigurationCompat.getLocales(context.getResources().getConfiguration()).get(0).getLanguage());
        theme.setLanguage(I18n.SYSTEM);
        theme.setThemeMode(ThemeStore.THEME_SYSTEM);
        controller.recreate();
        assertEquals("en", theme.resolvedLanguage());
        assertEquals("en", Locale.getDefault().getLanguage());
        assertFalse(theme.darkMode());
        assertTrue(theme.nativeConfigurationMatches(controller.get()));
        Configuration configuration = controller.get().getResources().getConfiguration();
        assertEquals(Configuration.UI_MODE_NIGHT_NO, configuration.uiMode & Configuration.UI_MODE_NIGHT_MASK);
        // Persisting the settings must produce the same native locale after a fresh start.
        controller.pause().stop().destroy();
        controller = Robolectric.buildActivity(MainActivity.class).setup();
        assertTrue(theme.nativeConfigurationMatches(controller.get()));
    }

    @Test
    public void compatLoadedToolbarAndNavigationIconsKeepThemeTintsOnApi23And34() {
        ThemeStore theme = new ThemeStore(context);
        theme.setAccentIndex(3);
        for (int mode : new int[]{ThemeStore.THEME_LIGHT, ThemeStore.THEME_DARK}) {
            theme.setThemeMode(mode);
            if (controller == null) controller = Robolectric.buildActivity(MainActivity.class).setup();
            else controller.recreate();
            MainActivity activity = controller.get();
            AppUi ui = new AppUi(activity, theme);
            View root = activity.getWindow().getDecorView();
            for (String label : new String[]{ui.t("Filter"), ui.t(OverviewOptions.SORT_LABELS[OverviewOptions.MANUAL])}) {
                MaterialButton button = find(root, MaterialButton.class, view -> label.contentEquals(view.getText())).get(0);
                assertNotNull(button.getIcon());
                assertEquals(theme.accentTextColor(), button.getIconTint().getDefaultColor());
            }
            MaterialButton menu = find(root, MaterialButton.class,
                    view -> ui.t("Menü").equals(view.getContentDescription())).get(0);
            assertNotNull(menu.getIcon());
            assertEquals(theme.primaryTextColor(), menu.getIconTint().getDefaultColor());
            View navigation = ui.bottomNav(true, view -> {}, view -> {});
            List<ImageView> icons = find(navigation, ImageView.class, view -> true);
            assertEquals(2, icons.size());
            for (ImageView icon : icons) assertNotNull(icon.getDrawable());
            assertEquals(theme.accentTextColor(), find(navigation, TextView.class,
                    view -> ui.t("Sessions").contentEquals(view.getText())).get(0).getCurrentTextColor());
            assertEquals(theme.mutedTextColor(), find(navigation, TextView.class,
                    view -> ui.t("Tracker").contentEquals(view.getText())).get(0).getCurrentTextColor());
        }
    }

    @Test
    public void recreationCancelsFilterAndDatePickerDraftsWithoutChangingAppliedOptions() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"));
        ThemeStore theme = new ThemeStore(context);
        try (TrackingDatabase db = new TrackingDatabase(context)) {
            Tracker tracker = db.trackers().get(0);
            long first = db.createSession(tracker.id);
            long second = db.createSession(tracker.id);
            Calendar date = Calendar.getInstance();
            date.clear();
            date.set(2026, Calendar.MARCH, 7, 12, 0);
            db.getWritableDatabase().execSQL("UPDATE sessions SET createdAt=? WHERE id=?", new Object[]{date.getTimeInMillis(), first});
            date.set(Calendar.DAY_OF_MONTH, 9);
            db.getWritableDatabase().execSQL("UPDATE sessions SET createdAt=? WHERE id=?", new Object[]{date.getTimeInMillis(), second});
            long fromDay = OverviewOptions.utcDay(2026, Calendar.MARCH, 7);
            long toDay = OverviewOptions.utcDay(2026, Calendar.MARCH, 9);
            long middleDay = OverviewOptions.utcDay(2026, Calendar.MARCH, 8);
            for (String language : new String[]{"de", "en", "es"}) {
                theme.setLanguage(language);
                for (int mode : new int[]{ThemeStore.THEME_LIGHT, ThemeStore.THEME_DARK}) {
                    theme.setThemeMode(mode);
                    boolean sessionsTab = mode == ThemeStore.THEME_LIGHT;
                    String key = sessionsTab ? "sessions" : "trackers";
                    context.getSharedPreferences("overview_options", 0).edit().clear().commit();
                    OverviewOptions applied = new OverviewOptions(context, key);
                    applied.sort = 1;
                    applied.period = OverviewOptions.CUSTOM;
                    applied.trackerIds.add(tracker.id);
                    applied.fromDay = fromDay;
                    applied.toDay = toDay;
                    applied.save();
                    if (controller != null) controller.pause().stop().destroy();
                    controller = Robolectric.buildActivity(MainActivity.class).setup();
                    MainActivity old = controller.get();
                    AppUi ui = new AppUi(old, theme);
                    if (!sessionsTab) find(old.getWindow().getDecorView(), View.class,
                            view -> ui.t("Tracker").equals(view.getContentDescription())).get(0).performClick();
                    find(old.getWindow().getDecorView(), Button.class,
                            view -> view.getText().toString().startsWith(ui.t("Filter"))).get(0).performClick();
                    Dialog filter = ShadowDialog.getLatestDialog();
                    View card = filter.getWindow().getDecorView();
                    find(card, MaterialCheckBox.class, view -> true).get(0).performClick();
                    find(card, TextInputLayout.class, view -> ui.t(sessionsTab ? "Von" : "Bis").contentEquals(view.getHint()))
                            .get(0).getEditText().performClick();
                    old.getSupportFragmentManager().executePendingTransactions();
                    MaterialDatePicker<?> picker = (MaterialDatePicker<?>) old.getSupportFragmentManager().findFragmentByTag("overview-date");
                    assertNotNull(picker);
                    selectDay(picker, middleDay);
                    Button staleConfirm = picker.requireView().findViewById(com.google.android.material.R.id.confirm_button);
                    controller.recreate();
                    controller.get().getSupportFragmentManager().executePendingTransactions();
                    assertNull("An orphaned restored calendar must not survive its discarded filter draft",
                            controller.get().getSupportFragmentManager().findFragmentByTag("overview-date"));
                    assertFalse("The old filter must release its Activity/window", filter.isShowing());
                    OverviewOptions restored = new OverviewOptions(context, key);
                    assertEquals(1, restored.sort);
                    assertEquals(OverviewOptions.CUSTOM, restored.period);
                    assertEquals(applied.trackerIds, restored.trackerIds);
                    assertEquals(fromDay, restored.fromDay);
                    assertEquals(toDay, restored.toDay);
                    MainActivity fresh = controller.get();
                    AppUi freshUi = new AppUi(fresh, theme);
                    find(fresh.getWindow().getDecorView(), Button.class,
                            view -> view.getText().toString().startsWith(freshUi.t("Filter"))).get(0).performClick();
                    Dialog reopened = ShadowDialog.getLatestDialog();
                    View reopenedCard = reopened.getWindow().getDecorView();
                    staleConfirm.performClick();
                    assertEquals("07.03.2026", find(reopenedCard, TextInputLayout.class,
                            view -> freshUi.t("Von").contentEquals(view.getHint())).get(0).getEditText().getText().toString());
                    find(reopenedCard, TextInputLayout.class, view -> freshUi.t("Von").contentEquals(view.getHint()))
                            .get(0).getEditText().performClick();
                    fresh.getSupportFragmentManager().executePendingTransactions();
                    MaterialDatePicker<?> current = (MaterialDatePicker<?>) fresh.getSupportFragmentManager().findFragmentByTag("overview-date");
                    selectDay(current, middleDay);
                    current.requireView().findViewById(com.google.android.material.R.id.confirm_button).performClick();
                    fresh.getSupportFragmentManager().executePendingTransactions();
                    assertEquals("08.03.2026", find(reopenedCard, TextInputLayout.class,
                            view -> freshUi.t("Von").contentEquals(view.getHint())).get(0).getEditText().getText().toString());
                    find(reopenedCard, Button.class, view -> String.format(freshUi.t(sessionsTab
                            ? "%d Sessions anzeigen" : "%d Tracker anzeigen"), 1).contentEquals(view.getText())).get(0).performClick();
                    assertEquals(middleDay, new OverviewOptions(context, key).fromDay);
                }
            }
        }
    }

    private void selectDay(MaterialDatePicker<?> picker, long day) {
        shadowOf(Looper.getMainLooper()).idleFor(300, TimeUnit.MILLISECONDS);
        GridView grid = find(picker.requireView(), GridView.class,
                view -> view.getAdapter() != null && view.getAdapter().getCount() > 7).get(0);
        for (int index = 0; index < grid.getAdapter().getCount(); index++) {
            if (Long.valueOf(day).equals(grid.getAdapter().getItem(index))) {
                grid.performItemClick(grid.getAdapter().getView(index, null, grid), index, grid.getAdapter().getItemId(index));
                assertEquals(day, picker.getSelection());
                return;
            }
        }
        fail("Day not in visible calendar");
    }

    private int color(Context context, int attribute) {
        android.util.TypedValue value = new android.util.TypedValue();
        assertTrue(context.getTheme().resolveAttribute(attribute, value, true));
        return value.data;
    }

    private <T extends View> List<T> find(View root, Class<T> type, Predicate<T> predicate) {
        List<T> result = new ArrayList<>();
        if (type.isInstance(root) && predicate.test(type.cast(root))) result.add(type.cast(root));
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int index = 0; index < group.getChildCount(); index++) result.addAll(find(group.getChildAt(index), type, predicate));
        }
        return result;
    }
}
