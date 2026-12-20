package com.zaelio.app.ui;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.zaelio.app.I18n;
import com.zaelio.app.theme.ThemeStore;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.shape.ShapeAppearanceModel;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;

public final class SettingsUi {
    private final Activity activity;
    private final ThemeStore theme;
    private final AppUi ui;
    private final Runnable refreshSettings;
    private final Runnable backHome;

    public SettingsUi(Activity activity, ThemeStore theme, AppUi ui, Runnable refreshSettings, Runnable backHome) {
        this.activity = activity;
        this.theme = theme;
        this.ui = ui;
        this.refreshSettings = refreshSettings;
        this.backHome = backHome;
    }

    public void render(LinearLayout root) {
        LinearLayout box = ui.screenBody(root, "Einstellungen", backHome);
        box.addView(themeCard(), cardLp());
        box.addView(languageCard(), cardLp());
        box.addView(fontCard(), cardLp());
        box.addView(fieldSizeCard(), cardLp());
        box.addView(sessionFieldStateCard(), cardLp());
        box.addView(accentCard(), cardLp());
    }

    public void renderAbout(LinearLayout root) {
        LinearLayout box = ui.screenBody(root, "Über die App", backHome);
        String versionName = "unknown";
        long versionCode = 0;
        try {
            android.content.pm.PackageInfo info = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
            versionName = info.versionName == null ? "unknown" : info.versionName;
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                versionCode = info.getLongVersionCode();
            } else {
                versionCode = info.versionCode;
            }
        } catch (Exception ignored) {
        }

        LinearLayout appCard = ui.contentCard();
        ui.addSectionHeader(appCard, "Zaelio", "Offline Tracker ohne Google-Dienste");
        box.addView(appCard, cardLp());

        box.addView(aboutInfoCard("Quellcode", "github.com/braunbearded/zaelio", true));
        box.addView(aboutInfoCard("Version", versionName, false));
        box.addView(aboutInfoCard("Build", String.valueOf(versionCode), false));
    }

    private View aboutInfoCard(String label, String value, boolean clickable) {
        LinearLayout row = ui.contentCard();
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(ui.spaceL(), ui.spaceM(), ui.spaceM(), ui.spaceM());

        TextView labelView = ui.text(ui.t(label), 15, theme.primaryTextColor(), true);
        row.addView(labelView, new LinearLayout.LayoutParams(0, -2, 1));

        TextView valueView = ui.metaText(value);
        valueView.setGravity(android.view.Gravity.END);
        row.addView(valueView);

        if (clickable) {
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(v -> openUrl("https://github.com/braunbearded/zaelio"));
            row.setBackground(ui.makeRoundedCard(theme.surfaceAltColor(), theme.borderColor()));
        }

        row.setLayoutParams(cardLp());
        return row;
    }

    private LinearLayout.LayoutParams cardLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = ui.spaceSm();
        return lp;
    }

    private View themeCard() {
        int[] modes = {ThemeStore.THEME_SYSTEM, ThemeStore.THEME_LIGHT, ThemeStore.THEME_DARK};
        String[] labels = {"System", "Hell", "Dunkel"};
        return choiceCard("Darstellung", modes.length, selectedIndex(modes, theme.themeMode()), 9000,
                i -> ui.t(labels[i]), i -> theme.setThemeMode(modes[i]), refreshSettings);
    }

    private View languageCard() {
        String[] languages = {I18n.SYSTEM, I18n.GERMAN, I18n.ENGLISH, I18n.SPANISH};
        String[] labels = {"System", "Deutsch", "English", "Spanisch"};
        return choiceCard("Sprache", languages.length, selectedIndex(languages, theme.language()), 9050,
                i -> ui.t(labels[i]), i -> theme.setLanguage(languages[i]), refreshSettings);
    }

    private View fontCard() {
        return choiceCard("Schriftgröße", theme.fontScaleCount(), theme.fontScaleIndex(), 9100,
                i -> ui.t(theme.fontScaleName(i)), theme::setFontScaleIndex, refreshSettings);
    }

    private View fieldSizeCard() {
        final LinearLayout[] cardRef = new LinearLayout[1];
        cardRef[0] = (LinearLayout) choiceCard("Feldgröße", theme.fieldSizeCount(), theme.fieldSizeIndex(), 9200,
                i -> ui.t(theme.fieldSizeName(i)), theme::setFieldSizeIndex, () -> {
                    LinearLayout card = cardRef[0];
                    card.removeViewAt(card.getChildCount() - 1);
                    card.addView(fieldSizePreview());
                });
        cardRef[0].addView(fieldSizePreview());
        return cardRef[0];
    }

    private View sessionFieldStateCard() {
        String[] labels = {"Ausgeklappt", "Eingeklappt"};
        return choiceCard("Session-Felder beim Öffnen", labels.length, theme.sessionFieldsCollapsed() ? 1 : 0, 9300,
                i -> ui.t(labels[i]), i -> theme.setSessionFieldsCollapsed(i == 1));
    }

    private View fieldSizePreview() {
        LinearLayout preview = new LinearLayout(activity);
        preview.setOrientation(LinearLayout.VERTICAL);
        preview.setPadding(0, ui.spaceS(), 0, 0);

        EditText number = previewInput("12", InputType.TYPE_CLASS_NUMBER);
        preview.addView(ui.outlinedInput(ui.t("Zahlfeld"), number, ui.sessionFieldHeight()));

        int textLines = theme.fieldSizeIndex() + 1;
        EditText text = previewInput(ui.t("Textfeld") + (textLines > 1 ? "\n" + ui.t("zweite Zeile") : "")
                + (textLines > 2 ? "\n" + ui.t("dritte Zeile") : ""),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        text.setMinLines(1);
        text.setMaxLines(ui.sessionTextMaxLines());
        text.setGravity(Gravity.TOP | Gravity.START);
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(-1, -2);
        textLp.topMargin = ui.spaceS();
        preview.addView(ui.outlinedInput(ui.t("Textfeld"), text), textLp);
        return preview;
    }

    private EditText previewInput(String value, int inputType) {
        EditText input = ui.textInput("", value, inputType);
        input.setTextSize(ui.sp(ui.textSessionInputSp()));
        input.setFocusable(false);
        input.setCursorVisible(false);
        return input;
    }

    private View choiceCard(String title, int count, int selected, int idBase, IntFunction<String> labelAt, IntConsumer selectAt) {
        return choiceCard(title, count, selected, idBase, labelAt, selectAt, null);
    }

    private View choiceCard(String title, int count, int selected, int idBase, IntFunction<String> labelAt, IntConsumer selectAt, Runnable afterSelect) {
        LinearLayout card = ui.contentCard();
        ui.addSectionHeader(card, title, null);

        ChipGroup group = new ChipGroup(activity);
        group.setSingleSelection(true);
        group.setSelectionRequired(true);
        group.setChipSpacingHorizontal(ui.spaceS());
        group.setChipSpacingVertical(ui.spaceS());
        for (int i = 0; i < count; i++) {
            group.addView(choiceChip(idBase + i, labelAt.apply(i), i == selected));
        }
        group.check(idBase + selected);
        group.setOnCheckedStateChangeListener((chipGroup, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                selectAt.accept(checkedIds.get(0) - idBase);
                styleChoiceGroup(chipGroup);
                if (afterSelect != null) {
                    afterSelect.run();
                }
            }
        });
        card.addView(group);
        return card;
    }

    private Chip choiceChip(int id, String label, boolean selected) {
        Chip chip = new Chip(activity);
        chip.setId(id);
        chip.setText(label);
        chip.setTextSize(ui.sp(ui.textBodySp()));
        styleChoiceChip(chip, selected);
        return chip;
    }

    private int selectedIndex(String[] values, String selected) {
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(selected)) {
                return i;
            }
        }
        return 0;
    }

    private int selectedIndex(int[] values, int selected) {
        for (int i = 0; i < values.length; i++) {
            if (values[i] == selected) {
                return i;
            }
        }
        return 0;
    }

    private void styleChoiceChip(Chip chip, boolean selected) {
        chip.setCheckable(true);
        chip.setClickable(true);
        chip.setTextColor(selected ? theme.accentTextColor() : theme.primaryTextColor());
        chip.setChipBackgroundColor(ColorStateList.valueOf(selected ? theme.accentSoftColor() : theme.surfaceAltColor()));
        chip.setChipStrokeColor(ColorStateList.valueOf(selected ? theme.accentColor() : theme.borderColor()));
        chip.setChipStrokeWidth(ui.strokeWidth());
        chip.setShapeAppearanceModel(ShapeAppearanceModel.builder()
                .setAllCornerSizes(ui.spaceS())
                .build());
        chip.setCheckedIconVisible(false);
        chip.setCheckedIcon(null);
        chip.setElevation(0);
    }

    private void styleChoiceGroup(ChipGroup group) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child instanceof Chip) {
                styleChoiceChip((Chip) child, ((Chip) child).isChecked());
            }
        }
    }

    private View accentCard() {
        LinearLayout card = ui.contentCard();
        ui.addSectionHeader(card, "Akzentfarbe", null);

        ChipGroup group = new ChipGroup(activity);
        group.setSingleSelection(true);
        group.setSelectionRequired(true);
        group.setChipSpacingHorizontal(ui.spaceS());
        group.setChipSpacingVertical(ui.spaceS());
        for (int i = 0; i < theme.accentCount(); i++) {
            group.addView(accentChip(9400 + i, i));
        }
        group.check(9400 + theme.accentIndex());
        group.setOnCheckedStateChangeListener((chipGroup, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                theme.setAccentIndex(checkedIds.get(0) - 9400);
                refreshSettings.run();
            }
        });
        card.addView(group);
        return card;
    }

    private Chip accentChip(int id, int index) {
        Chip chip = choiceChip(id, ui.t(theme.accentName(index)), index == theme.accentIndex());
        int accent = theme.accentColor(index);
        boolean selected = index == theme.accentIndex();
        chip.setTextColor(selected ? theme.onAccentColor(index) : theme.accentTextColor(index));
        chip.setChipBackgroundColor(ColorStateList.valueOf(selected ? accent : theme.accentSoftColor(index)));
        chip.setChipStrokeColor(ColorStateList.valueOf(accent));
        return chip;
    }

    private void openUrl(String url) {
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            android.widget.Toast.makeText(activity, ui.t("Link konnte nicht geöffnet werden"), android.widget.Toast.LENGTH_SHORT).show();
        }
    }

}
