package com.zaelio.app.ui;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.method.DigitsKeyListener;
import android.view.Gravity;
import android.view.View;
import android.view.ViewParent;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.zaelio.app.I18n;
import com.zaelio.app.R;
import com.zaelio.app.theme.ThemeStore;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.shape.ShapeAppearanceModel;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public final class AppUi {
    private static final int CORNER_RADIUS_DP = 6;
    private static final int SPACE_XS_DP = 4;
    private static final int SPACE_S_DP = 8;
    private static final int SPACE_SM_DP = 10;
    private static final int SPACE_M_DP = 12;
    private static final int SPACE_ML_DP = 14;
    private static final int SPACE_L_DP = 16;
    private static final int SPACE_DIALOG_Y_DP = 18;
    private static final int SPACE_XL_DP = 20;
    private static final int CHECK_ROW_HEIGHT_DP = 48;
    private static final int BUTTON_HEIGHT_DP = 48;
    private static final int ICON_BUTTON_SIZE_DP = 48;
    private static final int ROW_HEIGHT_DP = 56;
    private static final int DRAG_HANDLE_WIDTH_DP = 48;
    private static final int LIST_ACTION_WIDTH_DP = 48;

    private final Activity activity;
    private final ThemeStore theme;

    public AppUi(Activity activity, ThemeStore theme) {
        this.activity = activity;
        this.theme = theme;
    }

    public void applyWindowInsets(View root) {
        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            view.setPadding(left + insets.left, top + insets.top, right + insets.right, bottom + insets.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        root.post(() -> ViewCompat.requestApplyInsets(root));
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(activity.getWindow(), activity.getWindow().getDecorView());
        controller.setAppearanceLightStatusBars(!theme.darkMode());
        controller.setAppearanceLightNavigationBars(!theme.darkMode());
    }

    public String t(String text) {
        return I18n.translate(text, theme.resolvedLanguage());
    }

    public TextView tv(String text, float sizeSp) {
        TextView view = text(text, sizeSp, theme.primaryTextColor(), false);
        view.setPadding(spaceL(), spaceM(), spaceL(), spaceS());
        return view;
    }

    // Render data verbatim; callers translate UI labels explicitly with t().
    public TextView text(String text, float sizeSp, int color, boolean bold) {
        TextView view = new TextView(activity);
        view.setText(text);
        view.setTextSize(sp(sizeSp));
        view.setTextColor(color);
        view.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        return view;
    }

    public TextView titleText(String text) {
        return text(text, textTitleSp(), theme.primaryTextColor(), true);
    }

    public TextView metaText(String text) {
        return text(text, 13, theme.mutedTextColor(), false);
    }

    public TextView bodyText(String text) {
        return text(text, textBodySp(), theme.secondaryTextColor(), false);
    }

    public LinearLayout twoLineText(TextView title, TextView meta) {
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.addView(title);
        if (meta != null) {
            box.addView(meta);
        }
        return box;
    }

    public Button button(String text, int fillColor, int textColor, int strokeColor) {
        MaterialButton button = new MaterialButton(activity);
        button.setText(t(text));
        button.setAllCaps(false);
        button.setTextColor(textColor);
        button.setTextSize(sp(textBodySp()));
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setCornerRadius(px(CORNER_RADIUS_DP));
        button.setMinHeight(px(BUTTON_HEIGHT_DP));
        button.setMinimumHeight(px(BUTTON_HEIGHT_DP));
        button.setMinWidth(rowHeight() + spaceS());
        button.setPadding(spaceL(), 0, spaceL(), 0);
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setGravity(Gravity.CENTER);
        button.setBackgroundTintList(ColorStateList.valueOf(fillColor));
        button.setStrokeColor(ColorStateList.valueOf(strokeColor));
        button.setStrokeWidth(strokeColor == fillColor ? 0 : strokeWidth());
        button.setRippleColor(ColorStateList.valueOf(theme.withAlpha(textColor, 0x22)));
        return button;
    }

    public Button primaryButton(String text) {
        return button(text, theme.accentColor(), theme.onAccentColor(), theme.accentColor());
    }

    public Button secondaryButton(String text) {
        return button(text, theme.surfaceColor(), theme.primaryTextColor(), theme.borderColor());
    }

    public Button ghostButton(String text) {
        return button(text, theme.surfaceAltColor(), theme.primaryTextColor(), theme.borderColor());
    }

    public Button dangerButton(String text) {
        return button(text, theme.cautionFillColor(), theme.dangerTextColor(), theme.cautionStrokeColor());
    }

    public Button backButton(String text) {
        return button(text, theme.surfaceColor(), theme.accentTextColor(), theme.accentTextColor());
    }

    public View bottomNav(boolean sessionsSelected, View.OnClickListener onSessions, View.OnClickListener onTracker) {
        LinearLayout nav = new LinearLayout(activity);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        nav.setMinimumHeight(buttonHeight() + spaceXl());
        nav.setBackgroundColor(theme.navigationBarColor());
        nav.setElevation(spaceS());
        nav.addView(navItem(t("Sessions"), android.R.drawable.ic_menu_agenda, sessionsSelected, onSessions),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        nav.addView(navItem(t("Tracker"), android.R.drawable.ic_menu_sort_by_size, !sessionsSelected, onTracker),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        return nav;
    }

    public View navItem(String label, int iconRes, boolean selected, View.OnClickListener onClick) {
        FrameLayout item = new FrameLayout(activity);
        item.setClickable(true);
        item.setFocusable(true);
        item.setContentDescription(label);
        ViewCompat.setScreenReaderFocusable(item, true);
        item.setSelected(selected);
        item.setMinimumHeight(buttonHeight() + spaceXl());
        item.setBackground(squareRipple(theme.navigationBarColor(), theme.withAlpha(theme.accentColor(), 0x18)));
        item.setOnClickListener(onClick);

        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER);
        content.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        content.setPadding(0, spaceS(), 0, spaceS());

        Drawable icon = AppCompatResources.getDrawable(activity, iconRes);
        if (icon != null) {
            icon = icon.mutate();
            icon.setTint(selected ? theme.accentTextColor() : theme.mutedTextColor());
        }

        ImageView iconView = new ImageView(activity);
        iconView.setImageDrawable(icon);
        iconView.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(spaceXl(), spaceXl());
        content.addView(iconView, iconLp);

        TextView labelView = new TextView(activity);
        labelView.setText(label);
        labelView.setTextSize(sp(11));
        labelView.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        labelView.setMaxLines(2);
        labelView.setTextColor(selected ? theme.accentTextColor() : theme.mutedTextColor());
        labelView.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        labelLp.topMargin = spaceXs();
        content.addView(labelView, labelLp);

        content.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        item.addView(content);
        return item;
    }

    public Button floatingActionButton(String contentDescription, View.OnClickListener onClick) {
        MaterialButton fab = new MaterialButton(activity);
        fab.setText("+");
        fab.setContentDescription(contentDescription);
        fab.setAllCaps(false);
        fab.setTextSize(sp(26));
        fab.setTypeface(Typeface.DEFAULT_BOLD);
        fab.setTextColor(theme.onAccentColor());
        fab.setCornerRadius(px(CORNER_RADIUS_DP));
        fab.setBackgroundTintList(ColorStateList.valueOf(theme.accentColor()));
        fab.setRippleColor(ColorStateList.valueOf(theme.withAlpha(theme.onAccentColor(), 0x22)));
        fab.setElevation(spaceSm());
        fab.setMinWidth(px(ICON_BUTTON_SIZE_DP));
        fab.setMinHeight(px(ICON_BUTTON_SIZE_DP));
        fab.setInsetTop(0);
        fab.setInsetBottom(0);
        fab.setPadding(0, 0, 0, spaceXs());
        android.graphics.Paint.FontMetricsInt metrics = fab.getPaint().getFontMetricsInt();
        int textHeight = metrics.bottom - metrics.top + fab.getPaddingBottom();
        fab.setMinHeight(Math.max(px(ICON_BUTTON_SIZE_DP), textHeight));
        fab.setMinimumHeight(Math.max(px(ICON_BUTTON_SIZE_DP), textHeight));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.END | Gravity.BOTTOM);
        lp.rightMargin = spaceXl();
        lp.bottomMargin = spaceS();
        fab.setLayoutParams(lp);
        fab.setOnClickListener(onClick);
        return fab;
    }

    public View appBar(String titleText, boolean showOverflow, View.OnClickListener overflowClick) {
        LinearLayout bar = new LinearLayout(activity);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setMinimumHeight(rowHeight());
        bar.setPadding(spaceMl(), spaceM(), spaceM(), spaceM());
        bar.setBackgroundColor(theme.surfaceColor());
        bar.setElevation(strokeWidth());

        TextView title = new TextView(activity);
        title.setText(titleText);
        title.setTextSize(sp(textScreenTitleSp()));
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(theme.accentTextColor());
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, -2, 1f);
        bar.addView(title, titleLp);

        if (showOverflow) {
            bar.addView(iconButton(R.drawable.ic_more_vert_24, t("Menü"), overflowClick),
                    new LinearLayout.LayoutParams(px(ICON_BUTTON_SIZE_DP), px(ICON_BUTTON_SIZE_DP)));
        }

        return bar;
    }

    public MaterialButton iconButton(int iconRes, String contentDescription, View.OnClickListener onClick) {
        MaterialButton button = new MaterialButton(activity);
        button.setText("");
        button.setAllCaps(false);
        button.setIcon(AppCompatResources.getDrawable(activity, iconRes));
        button.setIconTint(ColorStateList.valueOf(theme.primaryTextColor()));
        button.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        button.setIconPadding(0);
        button.setBackgroundTintList(ColorStateList.valueOf(theme.surfaceAltColor()));
        button.setRippleColor(ColorStateList.valueOf(theme.withAlpha(theme.primaryTextColor(), 0x18)));
        button.setCornerRadius(px(CORNER_RADIUS_DP));
        button.setMinWidth(px(ICON_BUTTON_SIZE_DP));
        button.setMinHeight(px(ICON_BUTTON_SIZE_DP));
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setPadding(spaceM(), 0, spaceM(), 0);
        button.setContentDescription(contentDescription);
        button.setOnClickListener(onClick);
        return button;
    }

    public LinearLayout contentCard() {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(spaceL(), spaceL(), spaceL(), spaceL());
        card.setBackground(makeRoundedCard(theme.surfaceColor(), theme.borderColor()));
        card.setElevation(focusedStrokeWidth());
        return card;
    }

    public LinearLayout readErrorCard(Runnable retry) {
        LinearLayout card = contentCard();
        addSectionHeader(card, "Daten konnten nicht gelesen werden", null);
        card.addView(bodyText(t("Ein gespeicherter Text ist für Android zu groß. Deine Daten wurden nicht verändert.")));
        Button button = secondaryButton("Erneut versuchen");
        button.setOnClickListener(v -> retry.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = spaceM();
        card.addView(button, lp);
        return card;
    }

    public LinearLayout compactCard() {
        LinearLayout card = contentCard();
        card.setPadding(spaceM(), spaceS(), spaceS(), spaceS());
        return card;
    }

    public LinearLayout altCard() {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(spaceL(), spaceL(), spaceL(), spaceL());
        card.setBackground(makeRoundedCard(theme.surfaceAltColor(), theme.borderColor()));
        return card;
    }

    public EditText textInput(String label, String value, int inputType) {
        EditText input = new TextInputEditText(activity);
        input.setText(value == null ? "" : value);
        input.setHint(label);
        input.setInputType(inputType);
        input.setPadding(spaceM(), spaceM(), spaceM(), spaceM());
        input.setBackground(makeRoundedCard(theme.surfaceColor(), theme.borderColor()));
        input.setTextColor(theme.primaryTextColor());
        input.setTextSize(sp(textInputSp()));
        input.setHintTextColor(theme.mutedTextColor());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = spaceM();
        input.setLayoutParams(lp);
        return input;
    }

    public LinearLayout screenBody(LinearLayout root, String title, Runnable onBack) {
        root.addView(appBar(t(title), false, null));
        ScrollView scrollView = new ScrollView(activity);
        scrollView.setFillViewport(true);
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(spaceL(), spaceL(), spaceL(), spaceL());
        scrollView.addView(body);
        root.addView(scrollView, new LinearLayout.LayoutParams(-1, 0, 1));
        if (onBack != null) {
            root.addView(backFooter(onBack));
        }
        return body;
    }

    public LinearLayout backFooter(Runnable onBack) {
        LinearLayout footer = new LinearLayout(activity);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setPadding(spaceL(), spaceS(), spaceL(), spaceL());
        Button button = backButton("Zurück");
        button.setOnClickListener(v -> onBack.run());
        footer.addView(button, new LinearLayout.LayoutParams(-1, -2));
        return footer;
    }

    public LinearLayout listRow(View leading, View content, View action) {
        return listRow(leading, content, action, null);
    }

    public LinearLayout listRow(View leading, View content, View primaryAction, View secondaryAction) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(rowHeight());
        if (leading != null) {
            row.addView(leading, new LinearLayout.LayoutParams(dragHandleWidth(), -1));
        }
        row.addView(content, new LinearLayout.LayoutParams(0, -2, 1));
        addListAction(row, primaryAction);
        addListAction(row, secondaryAction);
        return row;
    }

    private void addListAction(LinearLayout row, View action) {
        if (action != null) {
            row.addView(action, new LinearLayout.LayoutParams(listActionWidth(), -1));
        }
    }

    public void onTextChanged(EditText input, Runnable onChange) {
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { onChange.run(); }
            @Override public void afterTextChanged(Editable s) { }
        });
    }

    public TextInputLayout outlinedInput(String hint, EditText input) {
        return outlinedInput(hint, input, rowHeight());
    }

    public TextInputLayout outlinedInput(String hint, EditText input, int minHeight) {
        TextInputLayout layout = new TextInputLayout(activity);
        layout.setHint(hint);
        layout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        layout.setBoxBackgroundColor(theme.surfaceColor());
        layout.setBoxStrokeColorStateList(inputBorderStateList());
        layout.setBoxStrokeWidth(strokeWidth());
        layout.setBoxStrokeWidthFocused(focusedStrokeWidth());
        layout.setDefaultHintTextColor(inputHintStateList());
        layout.setHintTextColor(inputHintStateList());
        layout.setBoxCornerRadii(cornerRadius(), cornerRadius(), cornerRadius(), cornerRadius());
        input.setHint(null);
        input.setHintTextColor(inputHintStateList());
        input.setBackground(null);
        boolean multiline = (input.getInputType() & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0;
        if (!multiline) {
            input.setMinHeight(minHeight);
            input.setMinimumHeight(minHeight);
        }
        layout.addView(input, new LinearLayout.LayoutParams(-1, -2));
        return layout;
    }

    public void allowDecimalSeparators(EditText input) {
        input.setKeyListener(DigitsKeyListener.getInstance("0123456789+-.,eE"));
        input.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
    }

    public void setInputError(EditText input, String message) {
        for (ViewParent parent = input.getParent(); parent != null; parent = parent.getParent()) {
            if (parent instanceof TextInputLayout) {
                ((TextInputLayout) parent).setError(message == null ? null : t(message));
                return;
            }
        }
        input.setError(message == null ? null : t(message));
    }

    public ColorStateList inputHintStateList() {
        int accent = theme.accentTextColor();
        int normal = theme.mutedTextColor();
        return new ColorStateList(
                new int[][]{
                        new int[]{android.R.attr.state_focused},
                        new int[]{android.R.attr.state_hovered},
                        new int[]{android.R.attr.state_enabled},
                        new int[]{}
                },
                new int[]{accent, accent, normal, normal});
    }

    public ColorStateList inputBorderStateList() {
        int accent = theme.accentTextColor();
        int normal = theme.darkMode() ? theme.secondaryTextColor() : theme.borderColor();
        return new ColorStateList(
                new int[][]{
                        new int[]{android.R.attr.state_focused},
                        new int[]{android.R.attr.state_hovered},
                        new int[]{android.R.attr.state_enabled},
                        new int[]{}
                },
                new int[]{accent, accent, normal, normal});
    }

    public ColorStateList checkedColorStateList() {
        return new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{theme.accentTextColor(), theme.mutedTextColor()});
    }

    public Chip choiceChip(String label) {
        Chip chip = new Chip(activity);
        chip.setText(label);
        chip.setTextSize(sp(textBodySp()));
        chip.setCheckable(true);
        chip.setCheckedIconVisible(false);
        chip.setShapeAppearanceModel(ShapeAppearanceModel.builder().setAllCornerSizes(buttonHeight() / 2f).build());
        chip.setChipStartPadding(spaceS());
        chip.setChipEndPadding(spaceS());
        chip.setTextStartPadding(0);
        chip.setTextEndPadding(0);
        int[][] states = {new int[]{android.R.attr.state_checked}, new int[]{}};
        chip.setTextColor(new ColorStateList(states, new int[]{theme.onAccentColor(), theme.primaryTextColor()}));
        chip.setChipBackgroundColor(new ColorStateList(states, new int[]{theme.accentColor(), theme.surfaceAltColor()}));
        chip.setChipStrokeColor(new ColorStateList(states, new int[]{theme.accentColor(), theme.borderColor()}));
        chip.setChipStrokeWidth(strokeWidth());
        return chip;
    }

    public Chip filterChip(String label, Runnable remove) {
        Chip chip = choiceChip(label);
        chip.setCheckable(false);
        chip.setChipBackgroundColor(ColorStateList.valueOf(ColorUtils.compositeColors(theme.accentSoftColor(), theme.surfaceColor())));
        chip.setChipStrokeColor(ColorStateList.valueOf(theme.accentColor()));
        chip.setCloseIconVisible(true);
        chip.setCloseIconTint(ColorStateList.valueOf(theme.primaryTextColor()));
        chip.setCloseIconContentDescription(t("Filter entfernen") + ": " + label);
        chip.setOnCloseIconClickListener(v -> remove.run());
        return chip;
    }

    public TextView listIcon(String text, String contentDescription) {
        TextView view = new TextView(activity);
        view.setText(text);
        view.setContentDescription(contentDescription);
        view.setMinimumWidth(buttonHeight());
        view.setMinimumHeight(buttonHeight());
        view.setTextSize(sp(textActionSp()));
        view.setTextColor(theme.mutedTextColor());
        view.setGravity(Gravity.CENTER);
        view.setClickable(true);
        view.setFocusable(true);
        return view;
    }

    public ImageView expandIcon() {
        ImageView view = new ImageView(activity);
        view.setImageResource(R.drawable.ic_expand_more_24);
        view.setColorFilter(theme.mutedTextColor());
        view.setScaleType(ImageView.ScaleType.CENTER);
        view.setMinimumHeight(rowHeight());
        view.setClickable(true);
        view.setFocusable(true);
        return view;
    }

    public void describeExpansion(View toggle, String label, boolean expanded) {
        toggle.setContentDescription(t(expanded ? "Feld einklappen" : "Feld ausklappen") + ": " + label);
        ViewCompat.setStateDescription(toggle, t(expanded ? "Ausgeklappt" : "Eingeklappt"));
    }

    public void animateCollapse(View content, boolean collapsed) {
        if (!content.isLaidOut()) {
            content.setVisibility(collapsed ? View.GONE : View.VISIBLE);
            content.setAlpha(1f);
            content.setTranslationY(0f);
            return;
        }
        if (collapsed) {
            content.animate()
                    .alpha(0f)
                    .translationY(-spaceXs())
                    .setDuration(150)
                    .withEndAction(() -> content.setVisibility(View.GONE))
                    .start();
        } else {
            content.setVisibility(View.VISIBLE);
            content.setAlpha(0f);
            content.setTranslationY(-spaceXs());
            content.animate().alpha(1f).translationY(0f).setDuration(150).start();
        }
    }

    public androidx.appcompat.app.AlertDialog showCardDialog(View content) {
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setView(content)
                .show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        return dialog;
    }

    private androidx.appcompat.app.AlertDialog showScrollableCardDialog(View content) {
        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.addView(content);
        return showCardDialog(scroll);
    }

    public void showActionMenu(String title, ActionItem... items) {
        LinearLayout card = contentCard();
        card.setPadding(spaceXl(), spaceL(), spaceXl(), spaceL());
        if (title != null && !title.isEmpty()) {
            addDialogTitle(card, title);
        }
        final androidx.appcompat.app.AlertDialog[] dialog = new androidx.appcompat.app.AlertDialog[1];
        for (int i = 0; i < items.length; i++) {
            ActionItem item = items[i];
            Button button = item.danger ? dangerButton(item.label) : secondaryButton(item.label);
            button.setOnClickListener(v -> {
                dialog[0].dismiss();
                item.action.run();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = i == items.length - 1 ? 0 : spaceS();
            card.addView(button, lp);
        }
        dialog[0] = showScrollableCardDialog(card);
    }

    public ActionItem action(String label, Runnable action) {
        return new ActionItem(t(label), action, false);
    }

    public ActionItem deleteAction(String label, Runnable action) {
        return new ActionItem(t(label), action, true);
    }

    public static final class ActionItem {
        final String label;
        final Runnable action;
        final boolean danger;

        private ActionItem(String label, Runnable action, boolean danger) {
            this.label = label;
            this.action = action;
            this.danger = danger;
        }
    }

    public void addDialogTitle(LinearLayout card, String text) {
        TextView title = tv(t(text), textScreenTitleSp());
        title.setPadding(0, 0, 0, spaceM());
        card.addView(title);
    }

    public void addDialogMessage(LinearLayout card, String text) {
        TextView message = new TextView(activity);
        message.setText(text);
        message.setTextSize(sp(textBodySp()));
        message.setTextColor(theme.secondaryTextColor());
        message.setPadding(0, 0, 0, px(SPACE_DIALOG_Y_DP));
        card.addView(message);
    }

    public void addSectionHeader(LinearLayout container, String titleText, String subtitleText) {
        TextView title = tv(t(titleText), textSectionTitleSp());
        title.setPadding(0, 0, 0, spaceXs());
        container.addView(title);

        if (subtitleText != null && !subtitleText.isEmpty()) {
            TextView subtitle = new TextView(activity);
            subtitle.setText(t(subtitleText));
            subtitle.setTextSize(sp(textBodySp()));
            subtitle.setTextColor(theme.secondaryTextColor());
            subtitle.setPadding(0, 0, 0, spaceM());
            container.addView(subtitle);
        }
    }

    public void confirmDelete(String title, String message, Runnable onDelete, Runnable onDismiss) {
        LinearLayout card = contentCard();
        card.setPadding(spaceXl(), px(SPACE_DIALOG_Y_DP), spaceXl(), spaceL());
        addDialogTitle(card, title);
        addDialogMessage(card, message);

        LinearLayout buttons = new LinearLayout(activity);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        Button cancel = secondaryButton(t("Abbrechen"));
        Button delete = dangerButton(t("Löschen"));
        buttons.addView(cancel, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams deleteLp = new LinearLayout.LayoutParams(0, -2, 1);
        deleteLp.leftMargin = spaceS();
        buttons.addView(delete, deleteLp);
        card.addView(buttons);

        final androidx.appcompat.app.AlertDialog[] dialog = new androidx.appcompat.app.AlertDialog[1];
        dialog[0] = showScrollableCardDialog(card);
        dialog[0].setOnDismissListener(d -> {
            if (onDismiss != null) {
                onDismiss.run();
            }
        });
        cancel.setOnClickListener(v -> dialog[0].dismiss());
        delete.setOnClickListener(v -> {
            dialog[0].dismiss();
            onDelete.run();
        });
    }

    public GradientDrawable makeRoundedCard(int fillColor, int strokeColor) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fillColor);
        drawable.setCornerRadius(px(CORNER_RADIUS_DP));
        drawable.setStroke(strokeWidth(), strokeColor);
        return drawable;
    }

    public GradientDrawable dragSelectedCard() {
        GradientDrawable drawable = makeRoundedCard(theme.accentSoftColor(), theme.accentColor());
        drawable.setStroke(focusedStrokeWidth(), theme.accentColor());
        return drawable;
    }

    public Drawable squareRipple(int fillColor, int rippleColor) {
        return new RippleDrawable(
                ColorStateList.valueOf(rippleColor),
                new ColorDrawable(fillColor),
                new ColorDrawable(Color.WHITE));
    }

    public int spaceXs() {
        return px(SPACE_XS_DP);
    }

    public int spaceS() {
        return px(SPACE_S_DP);
    }

    public int spaceSm() {
        return px(SPACE_SM_DP);
    }

    public int spaceM() {
        return px(SPACE_M_DP);
    }

    public int spaceMl() {
        return px(SPACE_ML_DP);
    }

    public int spaceL() {
        return px(SPACE_L_DP);
    }

    public int spaceXl() {
        return px(SPACE_XL_DP);
    }

    public int checkRowHeight() {
        return px(CHECK_ROW_HEIGHT_DP);
    }

    public int buttonHeight() {
        return px(BUTTON_HEIGHT_DP);
    }

    public int sessionFieldHeight() {
        return px(48 + 8 * theme.fieldSizeIndex());
    }

    public int sessionTextMaxLines() {
        return theme.fieldSizeIndex() == 0 ? 3 : theme.fieldSizeIndex() == 2 ? 10 : 6;
    }

    public int cornerRadius() {
        return px(CORNER_RADIUS_DP);
    }

    public int strokeWidth() {
        return px(1);
    }

    public int focusedStrokeWidth() {
        return px(2);
    }

    public int rowHeight() {
        return px(ROW_HEIGHT_DP);
    }

    private int dragHandleWidth() {
        return px(DRAG_HANDLE_WIDTH_DP);
    }

    private int listActionWidth() {
        return px(LIST_ACTION_WIDTH_DP);
    }

    public int floatingActionClearance() {
        return buttonHeight() + 2 * spaceXl() + spaceL();
    }

    public int px(int dp) {
        return Math.round(dp * activity.getResources().getDisplayMetrics().density);
    }

    // Nominal SP roles: text()/tv() scale them; direct setTextSize() callers apply sp() once.
    public float textBodySp() {
        return 14;
    }

    public float textTitleSp() {
        return 16;
    }

    public float textInputSp() {
        return 16;
    }

    public float textSessionInputSp() {
        return 18;
    }

    public float textSectionTitleSp() {
        return 18;
    }

    public float textScreenTitleSp() {
        return 20;
    }

    public float textFilterTitleSp() {
        return 22;
    }

    public float textOverviewTitleSp() {
        return 24;
    }

    public float textActionSp() {
        return 24;
    }

    public float sp(float value) {
        return value * theme.fontScale();
    }
}
