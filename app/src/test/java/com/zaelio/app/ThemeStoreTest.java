package com.zaelio.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import androidx.core.graphics.ColorUtils;
import androidx.test.core.app.ApplicationProvider;
import com.zaelio.app.theme.ThemeStore;
import com.zaelio.app.ui.AppUi;
import com.zaelio.app.ui.SettingsUi;
import com.google.android.material.chip.Chip;
import android.widget.LinearLayout;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ThemeStoreTest {
    private Context context;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        context.getSharedPreferences("app_settings", Context.MODE_PRIVATE).edit().clear().commit();
    }

    @Test
    public void accentAndDangerTextMeetContrastAndSharedControlsUsePalette() {
        ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class);
        Activity activity = controller.get();
        activity.setTheme(R.style.AppTheme);
        controller.setup();
        try {
            ThemeStore theme = new ThemeStore(activity);
            AppUi ui = new AppUi(activity, theme);
            for (int mode : new int[]{ThemeStore.THEME_LIGHT, ThemeStore.THEME_DARK}) {
                theme.setThemeMode(mode);
                for (int accent = 0; accent < theme.accentCount(); accent++) {
                    theme.setAccentIndex(accent);
                    int foreground = theme.onAccentColor();
                    assertTrue(ColorUtils.calculateContrast(foreground, theme.accentColor()) >= 4.5);
                    assertTrue(ColorUtils.calculateContrast(foreground, theme.accentColor()) >=
                            ColorUtils.calculateContrast(foreground == Color.WHITE ? Color.BLACK : Color.WHITE, theme.accentColor()));
                    assertTrue(ColorUtils.calculateContrast(theme.dangerTextColor(), theme.cautionFillColor()) >= 4.5);
                    assertEquals(foreground, ui.primaryButton("Start").getCurrentTextColor());
                    assertEquals(foreground, ui.floatingActionButton("Create", v -> {}).getCurrentTextColor());
                    Chip chip = ui.choiceChip("Text");
                    chip.setChecked(true);
                    assertEquals(foreground, chip.getCurrentTextColor());
                    assertEquals(theme.dangerTextColor(), ui.dangerButton("Stop").getCurrentTextColor());
                    LinearLayout root = new LinearLayout(activity);
                    new SettingsUi(activity, theme, ui, () -> {}, () -> {}).render(root);
                    assertEquals(foreground, ((Chip) root.findViewById(9400 + accent)).getCurrentTextColor());
                }
            }
        } finally {
            controller.pause().stop().destroy();
        }
    }

    @Test
    public void accentTextHasContrastOnNeutralAndSoftSurfacesAndNativeThemeUsesTheSamePalette() {
        ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup();
        Activity activity = controller.get();
        try {
            ThemeStore theme = new ThemeStore(activity);
            for (int mode : new int[]{ThemeStore.THEME_LIGHT, ThemeStore.THEME_DARK}) {
                theme.setThemeMode(mode);
                for (int accent = 0; accent < theme.accentCount(); accent++) {
                    theme.setAccentIndex(accent);
                    theme.applyNativeTheme(activity);
                    int text = theme.accentTextColor();
                    for (int surface : new int[]{theme.surfaceColor(), theme.surfaceAltColor(), theme.backgroundColor(), theme.navigationBarColor()}) {
                        assertTrue(ColorUtils.calculateContrast(text, surface) >= 4.5);
                        assertTrue(ColorUtils.calculateContrast(text, ColorUtils.compositeColors(theme.accentSoftColor(), surface)) >= 4.5);
                    }
                    assertEquals(text, nativeColor(activity, androidx.appcompat.R.attr.colorPrimary));
                    assertEquals(text, nativeColor(activity, com.google.android.material.R.attr.colorSecondary));
                    assertEquals(theme.surfaceColor(), nativeColor(activity, com.google.android.material.R.attr.colorSurface));
                    assertEquals(theme.surfaceAltColor(), nativeColor(activity, com.google.android.material.R.attr.colorSurfaceContainerHigh));
                    assertEquals(theme.primaryTextColor(), nativeColor(activity, com.google.android.material.R.attr.colorOnSurface));
                    assertEquals(theme.dangerTextColor(), nativeColor(activity, androidx.appcompat.R.attr.colorError));
                    assertTrue(ColorUtils.calculateContrast(nativeColor(activity, com.google.android.material.R.attr.colorOnPrimary), text) >= 4.5);
                    AppUi ui = new AppUi(activity, theme);
                    assertEquals(text, ui.backButton("Zurück").getCurrentTextColor());
                    assertEquals(text, ui.inputHintStateList().getColorForState(new int[]{android.R.attr.state_focused}, 0));
                    LinearLayout root = new LinearLayout(activity);
                    new SettingsUi(activity, theme, ui, () -> {}, () -> {}).render(root);
                    for (int index = 0; index < theme.accentCount(); index++) {
                        Chip chip = root.findViewById(9400 + index);
                        assertEquals(index == accent ? theme.onAccentColor(index) : theme.accentTextColor(index), chip.getCurrentTextColor());
                    }
                }
            }
        } finally {
            controller.pause().stop().destroy();
        }
    }

    private int nativeColor(Activity activity, int attr) {
        android.util.TypedValue value = new android.util.TypedValue();
        assertTrue(activity.getTheme().resolveAttribute(attr, value, true));
        return value.data;
    }

    @Test
    public void sessionFieldsCollapsedPersists() {
        ThemeStore theme = new ThemeStore(context);

        assertFalse(theme.sessionFieldsCollapsed());
        theme.setSessionFieldsCollapsed(true);

        assertTrue(new ThemeStore(context).sessionFieldsCollapsed());
    }
}
