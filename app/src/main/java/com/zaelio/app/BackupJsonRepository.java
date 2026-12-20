package com.zaelio.app;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class BackupJsonRepository {
    private BackupJsonRepository() {
    }

    static String exportAll(TrackingDatabase helper) throws JSONException {
        return export(helper, true, true);
    }

    static String exportTrackers(TrackingDatabase helper) throws JSONException {
        return export(helper, true, false);
    }

    static String exportSessions(TrackingDatabase helper) throws JSONException {
        return export(helper, false, true);
    }

    private static String export(TrackingDatabase helper, boolean includeTrackers, boolean includeSessions) throws JSONException {
        SQLiteDatabase db = helper.getReadableDatabase();
        db.beginTransactionNonExclusive();
        try {
            String json = exportSnapshot(helper, includeTrackers, includeSessions);
            db.setTransactionSuccessful();
            return json;
        } finally {
            db.endTransaction();
        }
    }

    private static String exportSnapshot(TrackingDatabase helper, boolean includeTrackers, boolean includeSessions) throws JSONException {
        JSONObject root = new JSONObject();
        root.put("type", "zaelio-backup");
        root.put("version", 1);

        JSONArray trackers = new JSONArray();
        if (includeTrackers) for (Tracker tracker : helper.trackers()) {
            JSONObject trackerJson = new JSONObject();
            trackerJson.put("id", tracker.id);
            trackerJson.put("name", tracker.name);
            trackerJson.put("description", tracker.description == null ? "" : tracker.description);
            trackerJson.put("createdAt", tracker.createdAt);
            trackerJson.put("updatedAt", tracker.updatedAt);

            JSONArray fields = new JSONArray();
            for (FieldDefinition field : tracker.fields) {
                fields.put(JsonUtil.fieldToJson(field));
            }
            trackerJson.put("fields", fields);
            trackers.put(trackerJson);
        }
        root.put("trackers", trackers);

        JSONArray sessions = new JSONArray();
        if (includeSessions) {
            List<Session> selected = helper.sessions();
            for (int offset = 0; offset < selected.size(); offset += TrackingDatabase.RECORD_BATCH_SIZE) {
                List<Session> batch = selected.subList(offset, Math.min(selected.size(), offset + TrackingDatabase.RECORD_BATCH_SIZE));
                Map<Long, Map<Long, FieldRecord>> batchRecords = helper.records(batch);
                for (Session session : batch) {
                    JSONObject sessionJson = new JSONObject();
                    sessionJson.put("id", session.id);
                    sessionJson.put("trackerId", session.trackerId);
                    sessionJson.put("createdAt", session.createdAt);
                    sessionJson.put("updatedAt", session.updatedAt);
                    JSONArray records = new JSONArray();
                    for (FieldRecord record : batchRecords.get(session.id).values()) {
                        JSONObject recordJson = new JSONObject();
                        recordJson.put("fieldId", record.fieldId);
                        recordJson.put("values", new JSONObject(record.valuesJson));
                        recordJson.put("createdAt", record.createdAt);
                        recordJson.put("updatedAt", record.updatedAt);
                        records.put(recordJson);
                    }
                    sessionJson.put("records", records);
                    sessions.put(sessionJson);
                }
            }
        }
        root.put("sessions", sessions);
        return root.toString(2);
    }

    static int importAll(TrackingDatabase helper, String json) throws JSONException {
        return importAll(helper, json, "Importierter Tracker");
    }

    static int importAll(TrackingDatabase helper, String json, String importedTrackerName) throws JSONException {
        return importData(helper, json, true, true, importedTrackerName);
    }

    static int importTrackers(TrackingDatabase helper, String json) throws JSONException {
        return importTrackers(helper, json, "Importierter Tracker");
    }

    static int importTrackers(TrackingDatabase helper, String json, String importedTrackerName) throws JSONException {
        return importData(helper, json, true, false, importedTrackerName);
    }

    static int importSessions(TrackingDatabase helper, String json) throws JSONException {
        return importData(helper, json, false, true, "Importierter Tracker");
    }

    private static void validateSourceIds(JSONObject root) throws JSONException {
        Set<Long> trackerIds = new HashSet<>();
        Set<Long> fieldIds = new HashSet<>();
        Set<Long> sessionIds = new HashSet<>();
        JSONArray trackers = root.getJSONArray("trackers");
        for (int i = 0; i < trackers.length(); i++) {
            JSONObject tracker = trackers.getJSONObject(i);
            uniqueId(tracker, trackerIds);
            JsonUtil.validateTracker(tracker);
            JSONArray fields = tracker.getJSONArray("fields");
            for (int j = 0; j < fields.length(); j++) uniqueId(fields.getJSONObject(j), fieldIds);
        }
        JSONArray sessions = root.getJSONArray("sessions");
        for (int i = 0; i < sessions.length(); i++) uniqueId(sessions.getJSONObject(i), sessionIds);
    }

    private static void uniqueId(JSONObject object, Set<Long> ids) throws JSONException {
        long id = JsonUtil.integer(object, "id");
        if (id <= 0 || !ids.add(id)) throw new JSONException("Invalid or duplicate source ID: " + id);
    }

    private static int importData(TrackingDatabase helper, String json, boolean includeTrackers, boolean includeSessions, String importedTrackerName) throws JSONException {
        JSONObject root = new JSONObject(json);
        boolean legacyTracker = !root.has("type") && !root.has("version")
                && root.opt("name") instanceof String && root.opt("fields") instanceof JSONArray;
        if (legacyTracker) {
            if (!includeTrackers) throw new JSONException("Single tracker JSON contains no sessions");
            JsonUtil.validateTracker(root);
        } else {
            if (!"zaelio-backup".equals(root.optString("type")) || JsonUtil.integer(root, "version") != 1) {
                throw new JSONException("Unsupported backup format or version");
            }
            validateSourceIds(root);
        }
        SQLiteDatabase db = helper.getWritableDatabase();
        Map<Long, Long> trackerIds = new HashMap<>();
        Map<Long, FieldDefinition> sourceFields = new HashMap<>();
        int imported = 0;
        long now = System.currentTimeMillis();

        if (!includeTrackers) {
            try (Cursor trackerCursor = db.rawQuery("SELECT id FROM trackers", null)) {
                while (trackerCursor.moveToNext()) {
                    long id = trackerCursor.getLong(0);
                    trackerIds.put(id, id);
                }
            }
            try (Cursor fieldCursor = db.rawQuery("SELECT id,trackerId,fieldKey,type FROM fields", null)) {
                while (fieldCursor.moveToNext()) {
                    FieldDefinition field = new FieldDefinition();
                    field.id = fieldCursor.getLong(0);
                    field.trackerId = fieldCursor.getLong(1);
                    field.key = fieldCursor.getString(2);
                    field.type = fieldCursor.getString(3);
                    sourceFields.put(field.id, field);
                }
            }
        }

        db.beginTransaction();
        try {
            JSONArray trackers = legacyTracker ? new JSONArray().put(root) : root.getJSONArray("trackers");

            if (includeTrackers) for (int i = 0; i < trackers.length(); i++) {
                JSONObject tracker = trackers.getJSONObject(i);
                ContentValues trackerValues = new ContentValues();
                trackerValues.put("name", tracker.optString("name", importedTrackerName));
                trackerValues.put("description", tracker.optString("description", ""));
                trackerValues.put("createdAt", tracker.optLong("createdAt", now));
                trackerValues.put("updatedAt", tracker.optLong("updatedAt", now));
                trackerValues.put("overviewOrder", helper.nextOverviewOrder(db, "trackers"));
                JsonUtil.validateRowText(trackerValues);
                long newTrackerId = db.insertOrThrow("trackers", null, trackerValues);
                if (tracker.has("id")) trackerIds.put(JsonUtil.integer(tracker, "id"), newTrackerId);
                imported++;

                JSONArray fields = tracker.optJSONArray("fields");
                if (fields == null) {
                    fields = new JSONArray();
                }
                for (int j = 0; j < fields.length(); j++) {
                    JSONObject field = fields.getJSONObject(j);
                    long newFieldId = db.insertOrThrow("fields", null, JsonUtil.fieldValuesFromJson(field, newTrackerId, j));
                    if (field.has("id")) {
                        FieldDefinition definition = new FieldDefinition();
                        definition.id = newFieldId;
                        definition.trackerId = newTrackerId;
                        definition.key = field.getString("key");
                        definition.type = field.optString("type", "string");
                        long sourceId = JsonUtil.integer(field, "id");
                        if (sourceFields.put(sourceId, definition) != null) {
                            throw new JSONException("Duplicate source field ID: " + sourceId);
                        }
                    }
                }
            }

            JSONArray sessions = root.optJSONArray("sessions");
            if (includeSessions && sessions != null) {
                for (int i = 0; i < sessions.length(); i++) {
                    JSONObject session = sessions.getJSONObject(i);
                    JsonUtil.validateTimestamps(session);
                    Long newTrackerId = trackerIds.get(JsonUtil.integer(session, "trackerId"));
                    if (newTrackerId == null) {
                        continue;
                    }
                    ContentValues sessionValues = new ContentValues();
                    sessionValues.put("trackerId", newTrackerId);
                    sessionValues.put("createdAt", session.optLong("createdAt", now));
                    sessionValues.put("updatedAt", session.optLong("updatedAt", now));
                    sessionValues.put("overviewOrder", helper.nextOverviewOrder(db, "sessions"));
                    long newSessionId = db.insertOrThrow("sessions", null, sessionValues);
                    if (!includeTrackers) {
                        imported++;
                    }

                    JSONArray records = session.optJSONArray("records");
                    if (records == null) {
                        continue;
                    }
                    for (int j = 0; j < records.length(); j++) {
                        JSONObject record = records.getJSONObject(j);
                        FieldDefinition field = sourceFields.get(JsonUtil.integer(record, "fieldId"));
                        if (field == null) {
                            continue;
                        }
                        if (field.trackerId != newTrackerId) {
                            throw new JSONException("Record field does not belong to the session tracker");
                        }
                        JsonUtil.validateTimestamps(record);
                        JSONObject valuesJson = record.getJSONObject("values");
                        if (valuesJson.length() > 1 || (valuesJson.length() == 1 && !valuesJson.has(field.key))) {
                            throw new JSONException("Record key does not match field: " + field.key);
                        }
                        if (valuesJson.has(field.key)) JsonUtil.validateValue(valuesJson.get(field.key), field.type);
                        ContentValues recordValues = new ContentValues();
                        recordValues.put("sessionId", newSessionId);
                        recordValues.put("trackerId", newTrackerId);
                        recordValues.put("fieldId", field.id);
                        recordValues.put("fieldKey", field.key);
                        recordValues.put("valuesJson", valuesJson.toString());
                        recordValues.put("createdAt", record.optLong("createdAt", now));
                        recordValues.put("updatedAt", record.optLong("updatedAt", now));
                        JsonUtil.validateRowText(recordValues);
                        db.insertOrThrow("field_records", null, recordValues);
                    }
                }
            }

            db.setTransactionSuccessful();
            return imported;
        } finally {
            db.endTransaction();
        }
    }
}
