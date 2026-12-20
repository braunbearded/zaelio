package com.zaelio.app;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.os.Handler;
import android.os.SystemClock;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.zaelio.app.theme.ThemeStore;
import com.zaelio.app.ui.AppUi;
import com.google.android.material.textfield.TextInputEditText;

import java.util.HashMap;
import java.util.Map;

final class FieldInputUi {
    private final Activity activity;
    private final ThemeStore theme;
    private final AppUi ui;
    private final Handler handler;
    private final Map<String, Long> timers;
    private final Map<String, Runnable> ticks = new HashMap<>();
    private final Map<String, TextView> timerDisplays = new HashMap<>();

    FieldInputUi(Activity activity, ThemeStore theme, AppUi ui, Handler handler, Map<String, Long> timers) {
        this.activity = activity;
        this.theme = theme;
        this.ui = ui;
        this.handler = handler;
        this.timers = timers;
    }

    void fieldControl(
            LinearLayout box,
            FieldDefinition field,
            Map<String, Object> values,
            Map<String, View> inputs,
            boolean collapsed,
            Runnable onChange) {
        LinearLayout fieldBox = ui.compactCard();
        LinearLayout.LayoutParams fieldBoxLp = new LinearLayout.LayoutParams(-1, -2);
        fieldBoxLp.bottomMargin = ui.spaceM();
        box.addView(fieldBox, fieldBoxLp);

        TextView title = ui.titleText(field.label);
        ImageView expand = ui.expandIcon();
        LinearLayout header = ui.listRow(null, title, expand);
        fieldBox.addView(header);
        TextView requiredStatus = field.required ? ui.metaText("") : null;
        if (requiredStatus != null) {
            requiredStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            requiredStatus.setPadding(0, 0, ui.spaceS(), ui.spaceS());
            fieldBox.addView(requiredStatus);
        }

        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, ui.spaceS(), ui.spaceS(), 0);
        fieldBox.addView(content);
        View.OnClickListener toggle = v -> setCollapsed(content, expand, header, field.label, content.getVisibility() == View.VISIBLE);
        header.setOnClickListener(toggle);
        expand.setOnClickListener(toggle);
        setCollapsed(content, expand, header, field.label, collapsed);

        Object value = values.get(field.key);
        if ("string".equals(field.type)) {
            stringControl(content, field, value, inputs, onChange);
        } else if ("duration".equals(field.type)) {
            timerControl(content, field, value, inputs, onChange);
        } else {
            numericControl(content, field, value, inputs, onChange);
        }
        if (requiredStatus != null) {
            EditText input = (EditText) inputs.get(field.key);
            Runnable update = () -> updateRequiredStatus(field, input, requiredStatus);
            ui.onTextChanged(input, update);
            update.run();
        }
    }

    private void updateRequiredStatus(FieldDefinition field, EditText input, TextView status) {
        String label;
        try {
            boolean complete = "duration".equals(field.type) ? (Long) input.getTag() > 0
                    : "string".equals(field.type) ? !input.getText().toString().trim().isEmpty()
                    : FormatUtil.parseValue(input.getText().toString(), field.type) != null;
            label = ui.t(complete ? "Pflichtfeld: ausgefüllt" : "Pflichtfeld: Wert fehlt");
        } catch (IllegalArgumentException e) {
            label = ui.t("Pflichtfeld: ungültiger Wert");
        }
        // Timer ticks must not repeatedly announce an unchanged completion state.
        if (!label.contentEquals(status.getText())) status.setText(label);
    }

    private void stringControl(LinearLayout fieldBox, FieldDefinition field, Object value, Map<String, View> inputs, Runnable onChange) {
        EditText editText = styledEditText(value);
        editText.setSingleLine(false);
        editText.setMinLines(1);
        editText.setMaxLines(ui.sessionTextMaxLines());
        editText.setHorizontallyScrolling(false);
        editText.setGravity(Gravity.TOP | Gravity.START);
        editText.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        editText.setTextSize(ui.sp(ui.textSessionInputSp()));
        editText.setPadding(ui.spaceM(), ui.spaceM(), ui.spaceM(), ui.spaceM());
        ui.onTextChanged(editText, onChange);
        fieldBox.addView(ui.outlinedInput(field.label, editText), new LinearLayout.LayoutParams(-1, -2));
        inputs.put(field.key, editText);
    }

    private void timerControl(LinearLayout fieldBox, FieldDefinition field, Object value, Map<String, View> inputs, Runnable onChange) {
        EditText display = styledEditText(FormatUtil.formatMs(FormatUtil.toLong(value)));
        display.setTextSize(ui.sp(ui.textSessionInputSp()));
        display.setPadding(ui.spaceM(), ui.spaceM(), ui.spaceM(), ui.spaceM());
        display.setFocusable(false);
        display.setCursorVisible(false);
        display.setInputType(InputType.TYPE_NULL);
        display.setTag(FormatUtil.toLong(value));
        LinearLayout.LayoutParams displayLp = new LinearLayout.LayoutParams(-1, -2);
        displayLp.bottomMargin = ui.spaceS();
        fieldBox.addView(ui.outlinedInput(field.label, display, ui.sessionFieldHeight()), displayLp);

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        Button toggle = timers.containsKey(field.key) ? ui.dangerButton("Stop") : ui.primaryButton("Start");
        Button reset = ui.ghostButton("Reset");
        styleTimerToggle(toggle, field.label, timers.containsKey(field.key));
        reset.setContentDescription(ui.t("Timer zurücksetzen") + ": " + field.label);
        toggle.setMinHeight(ui.sessionFieldHeight());
        toggle.setMinimumHeight(ui.sessionFieldHeight());
        reset.setMinHeight(ui.sessionFieldHeight());
        reset.setMinimumHeight(ui.sessionFieldHeight());
        LinearLayout.LayoutParams toggleLp = new LinearLayout.LayoutParams(0, -2, 2f);
        toggleLp.rightMargin = ui.spaceS();
        row.addView(toggle, toggleLp);
        row.addView(reset, new LinearLayout.LayoutParams(0, -2, 1f));
        fieldBox.addView(row);

        timerDisplays.put(field.key, display);
        Runnable tick = new Runnable() {
            @Override public void run() {
                if (timers.containsKey(field.key)) {
                    updateTimer(field.key, display);
                    handler.postDelayed(this, 500);
                }
            }
        };
        ticks.put(field.key, tick);
        toggle.setOnClickListener(v -> {
            if (timers.containsKey(field.key)) {
                updateTimer(field.key, display);
                stopTimer(field.key);
                styleTimerToggle(toggle, field.label, false);
            } else {
                long current = (Long) display.getTag();
                timers.put(field.key, SystemClock.elapsedRealtime() - current);
                styleTimerToggle(toggle, field.label, true);
                tick.run();
            }
            onChange.run();
        });
        reset.setOnClickListener(v -> {
            stopTimer(field.key);
            styleTimerToggle(toggle, field.label, false);
            display.setTag(0L);
            display.setText(FormatUtil.formatMs(0));
            onChange.run();
        });

        inputs.put(field.key, display);
    }

    private void numericControl(LinearLayout fieldBox, FieldDefinition field, Object value, Map<String, View> inputs, Runnable onChange) {
        Button minus = ui.ghostButton("−");
        Button plus = ui.primaryButton("+");
        minus.setContentDescription(ui.t("Wert verringern") + ": " + field.label);
        plus.setContentDescription(ui.t("Wert erhöhen") + ": " + field.label);
        EditText editText = styledEditText(value);
        editText.setInputType("int".equals(field.type)
                ? InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED
                : InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        if ("float".equals(field.type)) {
            ui.allowDecimalSeparators(editText);
        }
        editText.setTextSize(ui.sp(ui.textSessionInputSp()));
        editText.setPadding(ui.spaceM(), ui.spaceM(), ui.spaceM(), ui.spaceM());

        View.OnClickListener adjust = v -> {
            try {
                String adjusted = FormatUtil.adjustNumber(editText.getText().toString(), field.type,
                        field.increment, v == plus, field.decimals);
                hideKeyboard(editText);
                editText.setText(adjusted);
            } catch (IllegalArgumentException | ArithmeticException e) {
                ui.setInputError(editText, "Ungültige Zahl");
            }
        };
        minus.setOnClickListener(adjust);
        plus.setOnClickListener(adjust);

        LinearLayout.LayoutParams inputLp = new LinearLayout.LayoutParams(-1, -2);
        inputLp.bottomMargin = ui.spaceS();
        fieldBox.addView(ui.outlinedInput(field.label, editText, ui.sessionFieldHeight()), inputLp);
        Runnable validate = () -> {
            try {
                FormatUtil.parseValue(editText.getText().toString(), field.type);
                ui.setInputError(editText, null);
            } catch (IllegalArgumentException e) {
                ui.setInputError(editText, "Ungültige Zahl");
            }
        };
        validate.run();
        ui.onTextChanged(editText, () -> {
            validate.run();
            onChange.run();
        });

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        minus.setTextSize(ui.sp(ui.textActionSp()));
        plus.setTextSize(ui.sp(ui.textActionSp()));
        minus.setMinHeight(ui.sessionFieldHeight());
        minus.setMinimumHeight(ui.sessionFieldHeight());
        plus.setMinHeight(ui.sessionFieldHeight());
        plus.setMinimumHeight(ui.sessionFieldHeight());
        LinearLayout.LayoutParams minusLp = new LinearLayout.LayoutParams(0, -2, 1f);
        minusLp.rightMargin = ui.spaceS();
        row.addView(minus, minusLp);
        row.addView(plus, new LinearLayout.LayoutParams(0, -2, 1f));
        fieldBox.addView(row);
        inputs.put(field.key, editText);
    }

    private EditText styledEditText(Object value) {
        EditText editText = new TextInputEditText(activity);
        editText.setText(value == null ? "" : String.valueOf(value));
        editText.setTextColor(theme.primaryTextColor());
        editText.setHintTextColor(theme.mutedTextColor());
        editText.setMinHeight(ui.buttonHeight());
        editText.setBackground(null);
        return editText;
    }


    private void setCollapsed(View content, ImageView expand, View header, String label, boolean collapsed) {
        ui.describeExpansion(header, label, !collapsed);
        ui.describeExpansion(expand, label, !collapsed);
        expand.animate().rotation(collapsed ? 0f : 180f).setDuration(150).start();
        ui.animateCollapse(content, collapsed);
    }

    private void styleTimerToggle(Button button, String label, boolean running) {
        button.setText(running ? ui.t("Stop") : ui.t("Start"));
        button.setContentDescription(button.getText() + ": " + label);
        button.setTextColor(running ? theme.dangerTextColor() : theme.onAccentColor());
        button.setBackgroundTintList(ColorStateList.valueOf(running ? theme.cautionFillColor() : theme.accentColor()));
    }

    void updateTimers() {
        for (Map.Entry<String, TextView> entry : timerDisplays.entrySet()) {
            updateTimer(entry.getKey(), entry.getValue());
        }
    }

    void clearTimers() {
        for (Runnable tick : ticks.values()) {
            handler.removeCallbacks(tick);
        }
        ticks.clear();
        timers.clear();
        timerDisplays.clear();
    }

    private void stopTimer(String key) {
        timers.remove(key);
        handler.removeCallbacks(ticks.get(key));
    }

    private void updateTimer(String key, TextView display) {
        Long startedAt = timers.get(key);
        if (startedAt != null) {
            long elapsed = SystemClock.elapsedRealtime() - startedAt;
            display.setTag(elapsed);
            display.setText(FormatUtil.formatMs(elapsed));
        }
    }

    private void hideKeyboard(View view) {
        if (!view.hasFocus()) {
            return;
        }
        InputMethodManager inputMethodManager = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (inputMethodManager != null) {
            inputMethodManager.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
        view.clearFocus();
    }

}
