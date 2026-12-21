package com.zaelio.app;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.text.InputType;
import android.widget.Filter;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.zaelio.app.theme.ThemeStore;
import com.zaelio.app.ui.AppUi;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import org.json.JSONArray;
import org.json.JSONObject;

public final class TrackerFlowUi {
    private final Activity activity;
    private final TrackingDatabase db;
    private final ThemeStore theme;
    private final AppUi ui;
    private final Handler handler;
    private final Runnable backToSessions;
    private final Runnable backToTrackers;
    private final Consumer<Runnable> setBackAction;
    private final Map<String, Long> timers = new HashMap<>();
    private final FieldInputUi fieldInputUi;
    private LinearLayout root;
    private Runnable pendingSessionSave;
    private Runnable activeSessionFlush;
    private Runnable activeEditorFlush;
    private Runnable pendingEditorSave;
    private boolean editorDirty;
    private final List<Runnable> pendingEditorRemovals = new ArrayList<>();
    private String screen = "";
    private long screenId = -1;

    public TrackerFlowUi(Activity activity, TrackingDatabase db, ThemeStore theme, AppUi ui,
                         Handler handler, Runnable backToSessions, Runnable backToTrackers,
                         Consumer<Runnable> setBackAction) {
        this.activity = activity;
        this.db = db;
        this.theme = theme;
        this.ui = ui;
        this.handler = handler;
        this.backToSessions = backToSessions;
        this.backToTrackers = backToTrackers;
        this.setBackAction = setBackAction;
        this.fieldInputUi = new FieldInputUi(activity, theme, ui, handler, timers);
    }

    public void clearTimers() {
        fieldInputUi.clearTimers();
    }

    public boolean flushSession() {
        if (activeSessionFlush == null) {
            return true;
        }
        try {
            fieldInputUi.updateTimers();
            activeSessionFlush.run();
            return true;
        } catch (Exception e) {
            Toast.makeText(activity, ui.t("Speichern fehlgeschlagen: ") + ui.t(e.getMessage()), Toast.LENGTH_LONG).show();
            return false;
        }
    }

    public boolean flushChanges() {
        return flushEditor() && flushSession();
    }

    private boolean flushEditor() {
        for (Runnable removal : new ArrayList<>(pendingEditorRemovals)) {
            if (pendingEditorRemovals.remove(removal)) removal.run();
        }
        if (pendingEditorSave != null) {
            handler.removeCallbacks(pendingEditorSave);
            pendingEditorSave = null;
        }
        try {
            if (editorDirty && activeEditorFlush != null) activeEditorFlush.run();
            return true;
        } catch (Exception e) {
            Toast.makeText(activity, ui.t("Speichern fehlgeschlagen: ") + ui.t(e.getMessage()), Toast.LENGTH_LONG).show();
            return false;
        }
    }

    public boolean hasOpenScreen() {
        return !screen.isEmpty();
    }

    public void saveState(Bundle state) {
        flushEditor();
        state.putString("flowScreen", screen);
        state.putLong("flowId", screenId);
    }

    public boolean restoreState(Bundle state) {
        if (state == null) return false;
        switch (state.getString("flowScreen", "")) {
            case "choose": chooseTracker(); return true;
            case "session": openSession(state.getLong("flowId")); return true;
            case "editor":
                long id = state.getLong("flowId", -1);
                if (id == -1) createTracker(); else editTracker(id);
                return true;
            default: return false;
        }
    }

    public void closeScreen() {
        if (pendingEditorSave != null) handler.removeCallbacks(pendingEditorSave);
        pendingEditorSave = null;
        activeEditorFlush = null;
        editorDirty = false;
        pendingEditorRemovals.clear();
        screen = "";
        screenId = -1;
        if (pendingSessionSave != null) {
            handler.removeCallbacks(pendingSessionSave);
            pendingSessionSave = null;
        }
        activeSessionFlush = null;
        clearTimers();
    }

    public void chooseTracker() {
        readScreen("choose", -1, this::showTrackerSelection, this::chooseTracker, backToSessions);
    }

    public void editTracker(long id) {
        readScreen("editor", id, () -> showTrackerEditor(id), () -> editTracker(id), backToTrackers);
    }

    public void openSession(long id) {
        readScreen("session", id, () -> showSession(id), () -> openSession(id), backToSessions);
    }

    private void readScreen(String target, long id, Runnable render, Runnable retry, Runnable back) {
        try {
            render.run();
        } catch (android.database.sqlite.SQLiteBlobTooBigException e) {
            closeScreen();
            screen = target;
            screenId = id;
            setBackAction.accept(back);
            base();
            LinearLayout body = ui.screenBody(root, "session".equals(target) ? "Session"
                    : "choose".equals(target) ? "Tracker auswählen" : "Tracker bearbeiten", back);
            body.addView(ui.readErrorCard(retry));
        }
    }

    private void showTrackerSelection() {
        if (!flushChanges()) return;
        closeScreen();
        screen = "choose";
        List<Tracker> trackers = db.trackers();
        setBackAction.accept(backToSessions);
        base();
        root.addView(ui.appBar(ui.t("Tracker auswählen"), false, null));

        ScrollView scrollView = new ScrollView(activity);
        scrollView.setFillViewport(true);

        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(ui.spaceL(), ui.spaceM(), ui.spaceL(), ui.spaceL());
        scrollView.addView(box);

        TextView intro = ui.bodyText(ui.t("Wähle einen Tracker für die neue Session."));
        intro.setPadding(ui.spaceXs(), ui.spaceXs(), ui.spaceXs(), ui.spaceM());
        box.addView(intro);

        if (trackers.isEmpty()) {
            Button create = ui.primaryButton("Neuen Tracker anlegen");
            create.setOnClickListener(v -> createTracker());
            box.addView(create, new LinearLayout.LayoutParams(-1, -2));
        } else {
            for (Tracker tracker : trackers) {
                View item = selectionRow(tracker.name == null || tracker.name.trim().isEmpty() ? ui.t("Unbenannter Tracker") : tracker.name);
                item.setOnClickListener(v -> {
                    long sessionId = db.createSession(tracker.id);
                    if (sessionId == -1) {
                        Toast.makeText(activity, ui.t("Session konnte nicht angelegt werden"), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    openSession(sessionId);
                });
                LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);
                rowLp.bottomMargin = ui.spaceSm();
                box.addView(item, rowLp);
            }
        }

        root.addView(scrollView, new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(ui.backFooter(backToSessions));
    }

    private View selectionRow(String title) {
        TextView open = ui.listIcon("›", ui.t("Neue Session") + ": " + title);
        LinearLayout row = ui.listRow(null, ui.twoLineText(ui.titleText(title), null), open);
        open.setOnClickListener(v -> row.performClick());
        row.setContentDescription(ui.t("Neue Session") + ": " + title);
        row.setPadding(ui.spaceL(), ui.spaceMl(), ui.spaceL(), ui.spaceMl());
        row.setBackground(ui.makeRoundedCard(theme.surfaceAltColor(), theme.borderColor()));
        return row;
    }

    public void createTracker() {
        openTrackerEditor(-1, templateTracker(), true);
    }

    private void showTrackerEditor(long id) {
        if (!flushChanges()) return;
        Tracker tracker = db.readTracker(id);
        if (tracker == null) {
            Toast.makeText(activity, ui.t("Tracker nicht gefunden"), Toast.LENGTH_SHORT).show();
            backToTrackers.run();
            return;
        }
        openTrackerEditor(id, tracker, false);
    }

    private void showSession(long sessionId) {
        if (!flushChanges()) return;
        closeScreen();
        Session session = db.session(sessionId);
        if (session == null) {
            Toast.makeText(activity, ui.t("Session nicht gefunden"), Toast.LENGTH_SHORT).show();
            backToSessions.run();
            return;
        }

        Tracker tracker = db.readTracker(session.trackerId);
        if (tracker == null || tracker.fields.isEmpty()) {
            Toast.makeText(activity, ui.t("Tracker enthält keine Felder"), Toast.LENGTH_SHORT).show();
            backToSessions.run();
            return;
        }

        showFields(session, tracker);
    }

    private void openTrackerEditor(long id, Tracker tracker, boolean isNew) {
        if (!flushChanges()) return;
        closeScreen();
        if (!isNew && db.readTracker(id) == null) {
            Toast.makeText(activity, ui.t("Tracker nicht gefunden"), Toast.LENGTH_SHORT).show();
            backToTrackers.run();
            return;
        }

        screen = "editor";
        screenId = id;
        base();
        root.addView(ui.appBar(ui.t(isNew ? "Neuer Tracker" : "Tracker bearbeiten"), !isNew, v -> showTrackerMenu(id)));

        ScrollView scrollView = new ScrollView(activity);
        scrollView.setFillViewport(true);
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(ui.spaceL(), ui.spaceL(), ui.spaceL(), ui.spaceL());
        scrollView.addView(body);

        TrackerEditorForm form = buildTrackerEditorForm(tracker);
        LinearLayout formCard = ui.compactCard();
        ui.addSectionHeader(formCard, "Grunddaten", null);

        formCard.addView(outlinedInput("Tracker-Name", form.nameInput));
        TextInputLayout descriptionInput = outlinedInput("Beschreibung", form.descriptionInput);
        ((LinearLayout.LayoutParams) descriptionInput.getLayoutParams()).bottomMargin = ui.spaceXs();
        formCard.addView(descriptionInput);
        body.addView(formCard);

        LinearLayout fieldsHeader = new LinearLayout(activity);
        fieldsHeader.setOrientation(LinearLayout.HORIZONTAL);
        fieldsHeader.setGravity(Gravity.CENTER_VERTICAL);
        fieldsHeader.setPadding(ui.spaceM(), ui.spaceS(), ui.spaceS(), ui.spaceS());
        fieldsHeader.setBackground(ui.makeRoundedCard(theme.surfaceAltColor(), theme.borderColor()));

        TextView fieldsTitle = ui.titleText(ui.t("Felder"));
        fieldsHeader.addView(fieldsTitle);

        TextView fieldsCount = new TextView(activity);
        fieldsCount.setTextSize(ui.sp(12));
        fieldsCount.setTextColor(theme.accentTextColor());
        fieldsCount.setGravity(Gravity.CENTER);
        fieldsCount.setPadding(ui.spaceS(), ui.focusedStrokeWidth(), ui.spaceS(), ui.focusedStrokeWidth());
        fieldsCount.setBackground(ui.makeRoundedCard(theme.accentSoftColor(), theme.accentSoftColor()));
        LinearLayout.LayoutParams fieldCountLp = new LinearLayout.LayoutParams(-2, -2);
        fieldCountLp.leftMargin = ui.spaceS();
        fieldsHeader.addView(fieldsCount, fieldCountLp);
        fieldsHeader.addView(new View(activity), new LinearLayout.LayoutParams(0, 1, 1));

        Button addField = ui.primaryButton("Feld hinzufügen");
        fieldsHeader.addView(addField, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams fieldsHeaderLp = new LinearLayout.LayoutParams(-1, -2);
        fieldsHeaderLp.topMargin = ui.spaceM();
        fieldsHeaderLp.bottomMargin = ui.spaceM();
        body.addView(fieldsHeader, fieldsHeaderLp);

        LinearLayout fieldsContainer = new LinearLayout(activity);
        fieldsContainer.setOrientation(LinearLayout.VERTICAL);
        body.addView(fieldsContainer, new LinearLayout.LayoutParams(-1, -2));

        Runnable updateFieldsHeader = () -> fieldsCount.setText(String.valueOf(form.fields.size()));

        final long[] trackerIdRef = new long[]{id};
        Runnable persist = () -> {
            try {
                String json = trackerEditorToJson(form);
                if (trackerIdRef[0] == -1) {
                    trackerIdRef[0] = TrackerJsonRepository.saveTracker(db, -1, json, true);
                    if (trackerIdRef[0] == -1) {
                        throw new IllegalStateException(ui.t("Tracker konnte nicht gespeichert werden"));
                    }
                } else {
                    TrackerJsonRepository.updateTracker(db, trackerIdRef[0], json);
                }
                screenId = trackerIdRef[0];
                List<FieldDefinition> savedFields = db.readTracker(trackerIdRef[0]).fields;
                int savedIndex = 0;
                for (FieldEditorViews fieldViews : form.fields) {
                    if (!fieldViews.labelInput.getText().toString().trim().isEmpty()) {
                        fieldViews.fieldId = savedFields.get(savedIndex++).id;
                    }
                }
                editorDirty = false;
            } catch (Exception e) {
                throw new IllegalStateException(e.getMessage(), e);
            }
        };
        activeEditorFlush = persist;
        Runnable scheduleSave = () -> {
            if (activeEditorFlush != persist) return;
            updateFieldsHeader.run();
            editorDirty = true;
            if (pendingEditorSave != null) handler.removeCallbacks(pendingEditorSave);
            pendingEditorSave = () -> {
                pendingEditorSave = null;
                flushEditor();
            };
            handler.postDelayed(pendingEditorSave, 700);
        };

        for (FieldDefinition field : tracker.fields) {
            addFieldEditor(scrollView, fieldsContainer, form.fields, field, scheduleSave);
        }
        updateFieldsHeader.run();

        addField.setOnClickListener(v -> {
            FieldEditorViews added = addFieldEditor(scrollView, fieldsContainer, form.fields, null, scheduleSave);
            scrollIntoView(scrollView, added.row);
            scheduleSave.run();
        });

        Runnable editorBack = () -> {
            if (flushEditor()) {
                closeScreen();
                backToTrackers.run();
            }
        };
        setBackAction.accept(editorBack);
        root.addView(scrollView, new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(ui.backFooter(editorBack));
        attachTrackerAutosave(form, scheduleSave);
    }

    private void showFields(Session session, Tracker tracker) {
        screen = "session";
        screenId = session.id;
        base();
        Map<String, View> inputs = new HashMap<>();
        root.addView(ui.appBar(tracker.name == null || tracker.name.trim().isEmpty() ? ui.t("Session") : tracker.name,
                true, v -> showSessionMenu(session)));
        ScrollView scrollView = new ScrollView(activity);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(ui.spaceL(), ui.spaceL(), ui.spaceL(), ui.spaceL());
        scrollView.addView(box);

        Map<String, Object> values = initialValues(session, tracker.fields);
        Map<Long, FieldDefinition> dirtyFields = new LinkedHashMap<>();
        activeSessionFlush = () -> {
            if (pendingSessionSave != null) {
                handler.removeCallbacks(pendingSessionSave);
                pendingSessionSave = null;
            }
            Map<Long, FieldRecord> stored = db.records(session.id);
            List<FieldDefinition> fieldsToSave = new ArrayList<>();
            for (FieldDefinition field : tracker.fields) {
                if (!stored.containsKey(field.id) || dirtyFields.containsKey(field.id) || timers.containsKey(field.key)) {
                    fieldsToSave.add(field);
                }
            }
            if (!fieldsToSave.isEmpty()) saveSessionFields(session, fieldsToSave, inputs);
            dirtyFields.clear();
        };
        Runnable saveDirtyFields = () -> {
            try {
                saveSessionFields(session, new ArrayList<>(dirtyFields.values()), inputs);
                dirtyFields.clear();
            } catch (Exception e) {
                Toast.makeText(activity, ui.t("Speichern fehlgeschlagen: ") + ui.t(e.getMessage()), Toast.LENGTH_LONG).show();
            }
        };
        for (FieldDefinition field : tracker.fields) {
            Runnable scheduleSave = () -> {
                dirtyFields.put(field.id, field);
                if (pendingSessionSave != null) {
                    handler.removeCallbacks(pendingSessionSave);
                }
                pendingSessionSave = () -> {
                    pendingSessionSave = null;
                    saveDirtyFields.run();
                };
                handler.postDelayed(pendingSessionSave, 700);
            };
            fieldInputUi.fieldControl(box, field, values, inputs, theme.sessionFieldsCollapsed(), scheduleSave);
        }

        Runnable back = () -> {
            if (flushSession()) {
                closeScreen();
                backToSessions.run();
            }
        };
        setBackAction.accept(back);
        root.addView(scrollView, new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(ui.backFooter(back));
    }

    private Map<String, Object> initialValues(Session session, List<FieldDefinition> fieldDefinitions) {
        Map<Long, FieldRecord> records = db.records(session.id);
        List<FieldDefinition> missingPrefills = new ArrayList<>();
        for (FieldDefinition field : fieldDefinitions) {
            if (field.prefillFromPrevious && !records.containsKey(field.id)) missingPrefills.add(field);
        }
        Map<Long, Object> previous = db.previousValues(session.trackerId, missingPrefills);
        Map<String, Object> values = new LinkedHashMap<>();
        for (FieldDefinition field : fieldDefinitions) {
            if (records.containsKey(field.id)) {
                values.putAll(JsonUtil.toMap(records.get(field.id).valuesJson));
                continue;
            }

            Object value = TrackingDatabase.NO_PREVIOUS;
            if (field.prefillFromPrevious) {
                value = previous.containsKey(field.id) ? previous.get(field.id) : TrackingDatabase.NO_PREVIOUS;
            }
            if (!field.prefillFromPrevious || value == TrackingDatabase.NO_PREVIOUS) {
                try {
                    value = FormatUtil.parseValue(field.defaultValue, field.type);
                } catch (IllegalArgumentException e) {
                    value = field.defaultValue;
                }
            }
            values.put(field.key, value);
        }
        return values;
    }

    private Map<String, Object> readInputs(List<FieldDefinition> fieldDefinitions, Map<String, View> inputs) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (FieldDefinition field : fieldDefinitions) {
            View view = inputs.get(field.key);
            if (view instanceof TextView && view.getTag() instanceof Long) {
                values.put(field.key, (Long) view.getTag());
            } else if (view instanceof EditText) {
                String value = ((EditText) view).getText().toString();
                try {
                    values.put(field.key, FormatUtil.parseValue(value, field.type));
                    ui.setInputError((EditText) view, null);
                } catch (IllegalArgumentException e) {
                    ui.setInputError((EditText) view, "Ungültige Zahl");
                    throw new IllegalArgumentException(ui.t("Ungültige Zahl") + ": " + field.label, e);
                }
            }
        }
        return values;
    }

    private Tracker templateTracker() {
        Tracker tracker = new Tracker();
        tracker.name = "";
        tracker.description = "";
        return tracker;
    }

    private TrackerEditorForm buildTrackerEditorForm(Tracker tracker) {
        TrackerEditorForm form = new TrackerEditorForm();
        form.nameInput = ui.textInput(ui.t("Tracker-Name"), tracker.name == null ? "" : tracker.name,
                InputType.TYPE_CLASS_TEXT);
        form.descriptionInput = ui.textInput(ui.t("Beschreibung"), tracker.description == null ? "" : tracker.description,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        form.descriptionInput.setMinLines(2);
        form.descriptionInput.setGravity(Gravity.TOP);
        return form;
    }

    private void attachTrackerAutosave(TrackerEditorForm form, Runnable scheduleSave) {
        ui.onTextChanged(form.nameInput, scheduleSave);
        ui.onTextChanged(form.descriptionInput, scheduleSave);
    }

    private FieldEditorViews addFieldEditor(ScrollView scrollView, LinearLayout container, List<FieldEditorViews> fieldEditors, FieldDefinition field, Runnable scheduleSave) {
        FieldEditorViews views = new FieldEditorViews();
        views.fieldId = field == null ? 0 : field.id;

        View reorder = ui.listIcon("⠿", ui.t("Verschieben"));
        TextView menu = ui.listIcon("⋮", ui.t("Aktionen"));
        ImageView expand = ui.expandIcon();
        views.reorder = reorder;
        views.menu = menu;
        views.expand = expand;

        views.labelInput = ui.textInput(ui.t("Feldname"), field == null ? "" : field.label, InputType.TYPE_CLASS_TEXT);
        views.defaultValueInput = ui.textInput(ui.t("Standardwert"), field == null ? "" : String.valueOf(field.defaultValue == null ? "" : field.defaultValue), InputType.TYPE_CLASS_TEXT);
        views.incrementInput = ui.textInput(ui.t("Schrittweite"), field == null ? "1" : String.valueOf(field.increment), InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        ui.allowDecimalSeparators(views.incrementInput);
        views.decimalsInput = ui.textInput(ui.t("Nachkommastellen"), field == null ? "1" : String.valueOf(field.decimals), InputType.TYPE_CLASS_NUMBER);

        TextInputLayout typeLayout = new TextInputLayout(activity);
        typeLayout.setHint(ui.t("Typ"));
        typeLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        typeLayout.setBoxBackgroundColor(theme.surfaceColor());
        typeLayout.setBoxStrokeColor(theme.accentTextColor());
        typeLayout.setBoxStrokeColorStateList(ui.inputBorderStateList());
        typeLayout.setBoxStrokeWidth(ui.strokeWidth());
        typeLayout.setBoxStrokeWidthFocused(ui.focusedStrokeWidth());
        typeLayout.setDefaultHintTextColor(ui.inputHintStateList());
        typeLayout.setHintTextColor(ui.inputHintStateList());
        typeLayout.setBoxCornerRadii(ui.cornerRadius(), ui.cornerRadius(), ui.cornerRadius(), ui.cornerRadius());
        typeLayout.setEndIconMode(TextInputLayout.END_ICON_DROPDOWN_MENU);
        LinearLayout.LayoutParams typeLp = new LinearLayout.LayoutParams(-1, -2);
        typeLp.bottomMargin = ui.spaceXs();
        typeLayout.setLayoutParams(typeLp);

        MaterialAutoCompleteTextView typeInput = new MaterialAutoCompleteTextView(activity);
        String[] typeLabels = {ui.t("Text"), ui.t("Ganzzahl"), ui.t("Dezimalzahl"), ui.t("Timer")};
        ArrayAdapter<String> typeAdapter = new ArrayAdapter<String>(activity, android.R.layout.simple_dropdown_item_1line, typeLabels) {
            private final Filter filter = new Filter() {
                @Override
                protected FilterResults performFiltering(CharSequence constraint) {
                    FilterResults results = new FilterResults();
                    results.values = typeLabels;
                    results.count = typeLabels.length;
                    return results;
                }

                @Override
                protected void publishResults(CharSequence constraint, FilterResults results) {
                    notifyDataSetChanged();
                }
            };

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView view = (TextView) super.getView(position, convertView, parent);
                view.setTextSize(ui.sp(ui.textInputSp()));
                return view;
            }

            @Override
            public Filter getFilter() {
                return filter;
            }
        };
        typeInput.setAdapter(typeAdapter);
        typeInput.setThreshold(0);
        typeInput.setOnClickListener(v -> typeInput.showDropDown());
        typeInput.setText(typeLabels[typeIndex(field == null ? null : field.type)], false);
        typeInput.setInputType(0);
        typeInput.setTextColor(theme.primaryTextColor());
        typeInput.setTextSize(ui.sp(ui.textInputSp()));
        typeInput.setHintTextColor(ui.inputHintStateList());
        typeInput.setBackgroundTintList(ui.inputBorderStateList());
        tintCursor(typeInput);
        typeInput.setPadding(ui.spaceM(), 0, ui.spaceM(), 0);
        typeInput.setMinHeight(ui.rowHeight());
        typeLayout.addView(typeInput, new LinearLayout.LayoutParams(-1, -2));
        views.typeInput = typeInput;

        MaterialCheckBox required = new MaterialCheckBox(activity);
        required.setText(ui.t("Pflichtfeld"));
        required.setChecked(field != null && field.required);
        styleCheckBox(required);
        views.requiredCheck = required;

        MaterialCheckBox prefill = new MaterialCheckBox(activity);
        prefill.setText(ui.t("Vorherigen Wert übernehmen"));
        prefill.setChecked(field != null && field.prefillFromPrevious);
        styleCheckBox(prefill);
        views.prefillCheck = prefill;

        LinearLayout numericRow = new LinearLayout(activity);
        numericRow.setOrientation(LinearLayout.HORIZONTAL);
        numericRow.setWeightSum(2);
        TextInputLayout incrementWrap = outlinedInput("Schrittweite", views.incrementInput);
        TextInputLayout decimalsWrap = outlinedInput("Nachkommastellen", views.decimalsInput);
        LinearLayout.LayoutParams incrementLp = new LinearLayout.LayoutParams(0, -2, 1);
        incrementLp.rightMargin = ui.spaceS();
        numericRow.addView(incrementWrap, incrementLp);
        numericRow.addView(decimalsWrap, new LinearLayout.LayoutParams(0, -2, 1));
        views.incrementWrap = incrementWrap;
        views.decimalsWrap = decimalsWrap;

        LinearLayout editor = new LinearLayout(activity);
        editor.setOrientation(LinearLayout.VERTICAL);
        editor.setPadding(0, ui.spaceM(), 0, 0);
        editor.addView(outlinedInput("Standardwert", views.defaultValueInput));
        editor.addView(typeLayout);
        editor.addView(required);
        editor.addView(prefill);
        editor.addView(numericRow);
        views.editor = editor;

        LinearLayout row = ui.compactCard();
        views.summaryTitle = ui.titleText("");
        views.summaryMeta = ui.metaText("");
        LinearLayout summaryText = ui.twoLineText(views.summaryTitle, views.summaryMeta);
        views.summaryText = summaryText;
        views.summaryInput = outlinedInput("Feldname", views.labelInput);
        FrameLayout summarySlot = new FrameLayout(activity);
        summarySlot.addView(summaryText, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_VERTICAL));
        summarySlot.addView(views.summaryInput, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_VERTICAL));
        LinearLayout summaryRow = ui.listRow(reorder, summarySlot, menu, expand);
        row.addView(summaryRow);
        row.addView(editor);

        Runnable fieldChanged = () -> {
            updateFieldSummary(views);
            scheduleSave.run();
        };
        ui.onTextChanged(views.labelInput, fieldChanged);
        ui.onTextChanged(views.defaultValueInput, fieldChanged);
        ui.onTextChanged(views.incrementInput, fieldChanged);
        ui.onTextChanged(views.decimalsInput, fieldChanged);
        required.setOnCheckedChangeListener((buttonView, isChecked) -> fieldChanged.run());
        prefill.setOnCheckedChangeListener((buttonView, isChecked) -> fieldChanged.run());
        updateFieldEditorControls(views, selectedType(typeInput));
        updateFieldSummary(views);
        typeInput.setOnItemClickListener((parent, view, position, id) -> {
            updateFieldEditorControls(views, selectedType(typeInput));
            fieldChanged.run();
        });

        Runnable duplicateAction = () -> {
            try {
                int insertAt = fieldEditors.indexOf(views) + 1;
                FieldEditorViews added = addFieldEditor(scrollView, container, fieldEditors, fieldFromViews(views), scheduleSave);
                container.removeView(added.row);
                container.addView(added.row, insertAt);
                fieldEditors.remove(added);
                fieldEditors.add(insertAt, added);
                updateChildBottomMargins(container);
                scrollIntoView(scrollView, added.row);
                scheduleSave.run();
            } catch (IllegalArgumentException e) {
                Toast.makeText(activity, ui.t("Ungültige Zahl"), Toast.LENGTH_LONG).show();
            }
        };
        Runnable removeNow = () -> {
            container.removeView(row);
            fieldEditors.remove(views);
            updateChildBottomMargins(container);
            scheduleSave.run();
        };
        Runnable removeAction = () -> confirmDeleteField(views, null, () -> DeleteGestureHelper.animateDelete(ui, row), removeNow);
        menu.setOnClickListener(v -> showFieldMenu(duplicateAction, removeAction));
        View.OnClickListener toggle = v -> toggleFieldEditor(views, expand);
        expand.setOnClickListener(toggle);
        summaryRow.setOnClickListener(toggle);
        summaryText.setMinimumHeight(ui.buttonHeight());
        summaryText.setOnClickListener(toggle);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);
        rowLp.bottomMargin = ui.spaceM();
        container.addView(row, rowLp);
        updateChildBottomMargins(container);
        views.row = row;
        fieldEditors.add(views);
        attachFieldReorder(reorder, container, fieldEditors, views, scheduleSave);
        BiConsumer<Runnable, Runnable> deleteGesture = (restore, animateDelete) -> confirmDeleteField(views, restore, animateDelete, removeNow);
        DeleteGestureHelper.attachToTree(activity, theme, ui, summaryRow, row, deleteGesture, reorder, menu, expand, views.summaryInput);
        setFieldExpanded(views, expand, field == null);
        return views;
    }

    private void confirmDeleteField(FieldEditorViews views, Runnable restore, Runnable animateDelete, Runnable removeNow) {
        String label = views.labelInput.getText().toString().trim();
        DeleteGestureHelper.runDelete(activity, ui, "Feld löschen",
                (label.isEmpty() ? ui.t("Dieses Feld") : label) + ui.t(" wirklich löschen?"),
                restore, () -> {
                    pendingEditorRemovals.add(removeNow);
                    animateDelete.run();
                }, () -> {
                    if (pendingEditorRemovals.remove(removeNow)) removeNow.run();
                });
    }

    private void showFieldMenu(Runnable duplicateAction, Runnable removeAction) {
        ui.showActionMenu("Feld", ui.action("Kopieren", duplicateAction), ui.deleteAction("Löschen", removeAction));
    }

    private void toggleFieldEditor(FieldEditorViews views, ImageView expand) {
        setFieldExpanded(views, expand, views.editor.getVisibility() != View.VISIBLE);
    }

    private void setFieldExpanded(FieldEditorViews views, ImageView expand, boolean expanded) {
        views.summaryText.setVisibility(expanded ? View.GONE : View.VISIBLE);
        views.summaryInput.setVisibility(expanded ? View.VISIBLE : View.GONE);
        ui.animateCollapse(views.editor, !expanded);
        ui.describeExpansion(expand, views.summaryTitle.getText().toString(), expanded);
        ui.describeExpansion(views.summaryText, views.summaryTitle.getText().toString(), expanded);
        expand.animate().rotation(expanded ? 180f : 0f).setDuration(150).start();
    }

    private void updateFieldSummary(FieldEditorViews views) {
        String label = views.labelInput.getText().toString().trim();
        if (label.isEmpty()) {
            label = ui.t("Neues Feld");
        }
        views.summaryTitle.setText(label);
        views.menu.setContentDescription(ui.t("Aktionen") + ": " + label);
        views.reorder.setContentDescription(ui.t("Verschieben") + ": " + label);
        ui.describeExpansion(views.expand, label, views.editor.getVisibility() == View.VISIBLE);
        ui.describeExpansion(views.summaryText, label, views.editor.getVisibility() == View.VISIBLE);
        String type = selectedType(views.typeInput);
        String typeLabel = "string".equals(type) ? "Text" : "int".equals(type) ? "Ganzzahl" : "float".equals(type) ? "Dezimalzahl" : "Timer";
        views.summaryMeta.setText(ui.t(typeLabel));
    }

    private FieldDefinition fieldFromViews(FieldEditorViews views) {
        FieldDefinition field = new FieldDefinition();
        field.label = views.labelInput.getText().toString();
        field.defaultValue = views.defaultValueInput.getText().toString();
        field.increment = editorIncrement(views);
        field.decimals = editorDecimals(views.decimalsInput);
        field.type = selectedType(views.typeInput);
        field.required = views.requiredCheck.isChecked();
        field.prefillFromPrevious = views.prefillCheck.isChecked();
        return field;
    }

    private void scrollIntoView(ScrollView scrollView, View target) {
        if (target == null) {
            return;
        }
        target.post(() -> {
            Rect rect = new Rect();
            target.getDrawingRect(rect);
            scrollView.offsetDescendantRectToMyCoords(target, rect);
            scrollView.smoothScrollTo(0, Math.max(0, rect.top - ui.spaceM()));
        });
    }

    private void attachFieldReorder(View handle, LinearLayout container, List<FieldEditorViews> editors, FieldEditorViews views, Runnable onChange) {
        ReorderHelper.attach(ui, handle, container, views.row, onChange, direction -> {
            updateChildBottomMargins(container);
            int from = editors.indexOf(views);
            Collections.swap(editors, from, from + direction);
        });
    }

    private void updateChildBottomMargins(LinearLayout container) {
        for (int i = 0; i < container.getChildCount(); i++) {
            View child = container.getChildAt(i);
            if (child.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) child.getLayoutParams();
                lp.bottomMargin = i == container.getChildCount() - 1 ? ui.spaceXs() : ui.spaceM();
                child.setLayoutParams(lp);
            }
        }
    }

    private void styleCheckBox(MaterialCheckBox checkBox) {
        checkBox.setUseMaterialThemeColors(false);
        checkBox.setTextColor(theme.primaryTextColor());
        checkBox.setTextSize(ui.sp(ui.textBodySp()));
        checkBox.setButtonTintList(checkBoxStateList());
        checkBox.setMinHeight(ui.checkRowHeight());
        checkBox.setMinimumHeight(ui.checkRowHeight());
        checkBox.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        checkBox.setLayoutParams(lp);
    }

    private ColorStateList checkBoxStateList() {
        int accent = theme.accentTextColor();
        int normal = theme.darkMode() ? theme.secondaryTextColor() : theme.borderColor();
        return new ColorStateList(
                new int[][]{
                        new int[]{android.R.attr.state_checked},
                        new int[]{android.R.attr.state_hovered},
                        new int[]{android.R.attr.state_focused},
                        new int[]{android.R.attr.state_enabled},
                        new int[]{}
                },
                new int[]{accent, accent, accent, normal, normal});
    }

    private void tintCursor(EditText input) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            GradientDrawable cursor = new GradientDrawable();
            cursor.setColor(theme.accentTextColor());
            cursor.setSize(ui.focusedStrokeWidth(), ui.rowHeight() / 2);
            input.setTextCursorDrawable(cursor);
        }
    }

    private TextInputLayout outlinedInput(String label, EditText input) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = ui.spaceM();
        input.setHintTextColor(ui.inputHintStateList());
        tintCursor(input);
        boolean multiline = input.getMinLines() > 1;
        input.setPadding(ui.spaceM(), multiline ? ui.spaceM() : 0, ui.spaceM(), multiline ? ui.spaceM() : 0);
        TextInputLayout layout = ui.outlinedInput(ui.t(label), input);
        layout.setLayoutParams(lp);
        return layout;
    }

    private String trackerEditorToJson(TrackerEditorForm form) throws Exception {
        JSONObject root = new JSONObject();
        root.put("name", form.nameInput.getText().toString().trim());
        root.put("description", form.descriptionInput.getText().toString().trim());

        JSONArray fields = new JSONArray();
        List<String> usedFieldKeys = new ArrayList<>();
        int fieldOrder = 0;
        for (FieldEditorViews fieldViews : form.fields) {
            String fieldLabel = fieldViews.labelInput.getText().toString().trim();
            if (fieldLabel.isEmpty()) {
                if (fieldViews.fieldId > 0) {
                    throw new IllegalStateException(ui.t("Bestehende Felder brauchen einen Namen."));
                }
                continue;
            }
            String fieldKey = uniqueFieldKey(fieldLabel, usedFieldKeys);

            JSONObject field = new JSONObject();
            field.put("id", fieldViews.fieldId);
            field.put("key", fieldKey);
            field.put("label", fieldLabel);
            field.put("type", selectedType(fieldViews.typeInput));
            field.put("order", fieldOrder++);

            String defaultValue = fieldViews.defaultValueInput.getText().toString().trim();
            field.put("defaultValue", defaultValue.isEmpty() ? JSONObject.NULL : defaultValue);
            field.put("increment", editorIncrement(fieldViews));
            field.put("decimals", editorDecimals(fieldViews.decimalsInput));
            field.put("required", fieldViews.requiredCheck.isChecked());
            field.put("prefillFromPrevious", fieldViews.prefillCheck.isChecked());
            fields.put(field);
        }

        root.put("fields", fields);
        return root.toString(2);
    }

    private double editorIncrement(FieldEditorViews views) {
        try {
            double value = FormatUtil.parseDouble(views.incrementInput.getText().toString());
            if (value <= 0 || ("int".equals(selectedType(views.typeInput)) && value != Math.rint(value))) {
                throw new NumberFormatException();
            }
            ui.setInputError(views.incrementInput, null);
            return value;
        } catch (IllegalArgumentException e) {
            ui.setInputError(views.incrementInput, "Ungültige Zahl");
            throw new IllegalArgumentException(ui.t("Ungültige Zahl"), e);
        }
    }

    private int editorDecimals(EditText input) {
        try {
            int value = Integer.parseInt(input.getText().toString().trim());
            if (value < 0 || value > 10) throw new NumberFormatException();
            ui.setInputError(input, null);
            return value;
        } catch (IllegalArgumentException e) {
            ui.setInputError(input, "Ungültige Zahl");
            throw new IllegalArgumentException(ui.t("Ungültige Zahl"), e);
        }
    }

    private String uniqueFieldKey(String label, List<String> usedKeys) {
        String base = label.toLowerCase(Locale.US)
                .replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        if (base.isEmpty()) {
            base = "field";
        }

        String candidate = base;
        int suffix = 2;
        while (usedKeys.contains(candidate)) {
            candidate = base + "_" + suffix++;
        }
        usedKeys.add(candidate);
        return candidate;
    }

    private int typeIndex(String type) {
        if ("int".equals(type)) {
            return 1;
        }
        if ("float".equals(type)) {
            return 2;
        }
        if ("duration".equals(type)) {
            return 3;
        }
        return 0;
    }

    private String selectedType(MaterialAutoCompleteTextView input) {
        String value = String.valueOf(input.getText());
        if (ui.t("Ganzzahl").equals(value)) {
            return "int";
        }
        if (ui.t("Dezimalzahl").equals(value)) {
            return "float";
        }
        if (ui.t("Timer").equals(value)) {
            return "duration";
        }
        return "string";
    }

    private void updateFieldEditorControls(FieldEditorViews views, String type) {
        boolean showIncrement = "int".equals(type) || "float".equals(type);
        boolean showDecimals = "float".equals(type);

        if (views.incrementWrap != null) {
            views.incrementWrap.setVisibility(showIncrement ? View.VISIBLE : View.GONE);
        }
        if (views.decimalsWrap != null) {
            views.decimalsWrap.setVisibility(showDecimals ? View.VISIBLE : View.GONE);
        }
    }

    private void saveSessionFields(Session session, List<FieldDefinition> fieldDefinitions, Map<String, View> inputs) {
        Map<String, Object> values = readInputs(fieldDefinitions, inputs);
        Map<Long, Map<String, Object>> valuesByFieldId = new LinkedHashMap<>();
        for (FieldDefinition field : fieldDefinitions) {
            Map<String, Object> fieldValue = new LinkedHashMap<>();
            fieldValue.put(field.key, values.get(field.key));
            valuesByFieldId.put(field.id, fieldValue);
        }
        db.saveRecords(session, valuesByFieldId);
    }

    private void showTrackerMenu(long trackerId) {
        if (trackerId != -1) {
            ui.showActionMenu("Tracker",
                    ui.action("Tracker duplizieren", () -> duplicateTracker(trackerId)),
                    ui.deleteAction("Tracker löschen", () -> deleteTracker(trackerId)));
        }
    }

    private void showSessionMenu(Session session) {
        ui.showActionMenu("Session", ui.deleteAction("Session löschen", () -> deleteSession(session.id)));
    }

    private void duplicateTracker(long trackerId) {
        if (!flushChanges()) return;
        try {
            if (TrackerJsonRepository.duplicateTracker(db, trackerId, ui.t("Unbenannter Tracker"), ui.t("Kopie")) == -1) {
                Toast.makeText(activity, ui.t("Tracker nicht gefunden"), Toast.LENGTH_SHORT).show();
                return;
            }
            backToTrackers.run();
        } catch (Exception e) {
            Toast.makeText(activity, e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void deleteTracker(long trackerId) {
        db.deleteTracker(trackerId);
        closeScreen();
        backToTrackers.run();
    }

    private void deleteSession(long sessionId) {
        db.deleteSession(sessionId);
        closeScreen();
        backToSessions.run();
    }

    private void base() {
        root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(theme.backgroundColor());
        ui.applyWindowInsets(root);
        activity.setContentView(root);
    }

    private static final class TrackerEditorForm {
        EditText nameInput;
        EditText descriptionInput;
        final List<FieldEditorViews> fields = new ArrayList<>();
    }

    private static final class FieldEditorViews {
        long fieldId;
        LinearLayout row;
        View incrementWrap;
        View decimalsWrap;
        EditText labelInput;
        EditText defaultValueInput;
        EditText incrementInput;
        EditText decimalsInput;
        MaterialAutoCompleteTextView typeInput;
        TextView summaryTitle;
        TextView summaryMeta;
        View summaryText;
        View summaryInput;
        View reorder;
        TextView menu;
        ImageView expand;
        LinearLayout editor;
        MaterialCheckBox requiredCheck;
        MaterialCheckBox prefillCheck;
    }
}
