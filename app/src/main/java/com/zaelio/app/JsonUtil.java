package com.zaelio.app;

import android.content.ContentValues;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class JsonUtil {
    static final int MAX_ROW_TEXT_BYTES = 1024 * 1024;

    static void validateRowText(ContentValues values) {
        // Leave headroom for columns/row metadata in API-23's typical 2-MiB CursorWindow.
        long bytes = 0;
        for (Map.Entry<String, Object> entry : values.valueSet()) {
            if (entry.getValue() instanceof String) {
                bytes += ((String) entry.getValue()).getBytes(StandardCharsets.UTF_8).length;
                if (bytes > MAX_ROW_TEXT_BYTES) {
                    throw new IllegalArgumentException("Textdaten pro Eintrag sind größer als 1 MiB");
                }
            }
        }
    }

    static Map<String, Object> toMap(String json) {
        try {
            Map<String, Object> out = new LinkedHashMap<>();
            if (json == null || json.trim().isEmpty()) {
                return out;
            }

            JSONObject object = new JSONObject(json);
            Iterator<String> keys = object.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                out.put(key, object.isNull(key) ? null : object.get(key));
            }
            return out;
        } catch (JSONException e) {
            throw new IllegalArgumentException(e);
        }
    }

    static String stringify(Map<String, Object> values) {
        try {
            JSONObject object = new JSONObject();
            for (Map.Entry<String, Object> entry : values.entrySet()) {
                object.put(entry.getKey(), entry.getValue() == null ? JSONObject.NULL : entry.getValue());
            }
            return object.toString();
        } catch (JSONException e) {
            throw new IllegalArgumentException(e);
        }
    }

    static String trackerToJson(Tracker tracker) {
        try {
            JSONObject root = new JSONObject();
            root.put("name", tracker.name);
            root.put("description", tracker.description == null ? "" : tracker.description);

            JSONArray fields = new JSONArray();
            for (FieldDefinition field : tracker.fields) {
                fields.put(fieldToJson(field));
            }
            root.put("fields", fields);
            return root.toString(2);
        } catch (JSONException e) {
            throw new IllegalArgumentException(e);
        }
    }

    static JSONObject fieldToJson(FieldDefinition field) throws JSONException {
        JSONObject fieldJson = new JSONObject();
        fieldJson.put("id", field.id);
        fieldJson.put("key", field.key);
        fieldJson.put("label", field.label);
        fieldJson.put("type", field.type);
        fieldJson.put("order", field.order);
        fieldJson.put("defaultValue", field.defaultValue == null ? JSONObject.NULL : field.defaultValue);
        fieldJson.put("increment", field.increment);
        fieldJson.put("decimals", field.decimals);
        fieldJson.put("required", field.required);
        fieldJson.put("prefillFromPrevious", field.prefillFromPrevious);
        return fieldJson;
    }

    static void validateTracker(JSONObject tracker) throws JSONException {
        if (!(tracker.get("name") instanceof String)) {
            throw new JSONException("Tracker name must be text");
        }
        validateTimestamps(tracker);
        JSONArray fields = tracker.getJSONArray("fields");
        Set<String> keys = new HashSet<>();
        for (int i = 0; i < fields.length(); i++) {
            JSONObject field = fields.getJSONObject(i);
            validateField(field);
            if (!keys.add(field.getString("key"))) {
                throw new JSONException("Duplicate field key: " + field.getString("key"));
            }
        }
    }

    static void validateField(JSONObject field) throws JSONException {
        if (!(field.get("key") instanceof String) || field.getString("key").trim().isEmpty()) {
            throw new JSONException("Field key must be non-empty text");
        }
        String type = field.optString("type", "string");
        if (!"string".equals(type) && !"int".equals(type) && !"float".equals(type) && !"duration".equals(type)) {
            throw new JSONException("Unsupported field type: " + type);
        }
        if (field.has("increment")) {
            double increment;
            try {
                increment = FormatUtil.parseDouble(String.valueOf(field.get("increment")));
            } catch (IllegalArgumentException e) {
                throw new JSONException("Invalid increment");
            }
            if (Double.isNaN(increment) || Double.isInfinite(increment) || increment <= 0
                    || ("int".equals(type) && increment != Math.rint(increment))) {
                throw new JSONException("Invalid increment");
            }
        }
        if (field.has("decimals")) {
            long decimals = integer(field, "decimals");
            if (decimals < 0 || decimals > 10) throw new JSONException("Decimals must be between 0 and 10");
        }
        if (field.has("order")) {
            long order = integer(field, "order");
            if (order < Integer.MIN_VALUE || order > Integer.MAX_VALUE) throw new JSONException("Invalid field order");
        }
        for (String flag : new String[]{"required", "prefillFromPrevious"}) {
            if (field.has(flag) && !(field.get(flag) instanceof Boolean)) {
                throw new JSONException("Invalid boolean: " + flag);
            }
        }
        if (field.has("defaultValue") && !field.isNull("defaultValue")) {
            validateValue(field.get("defaultValue"), type);
        }
    }

    static void validateTimestamps(JSONObject object) throws JSONException {
        for (String key : new String[]{"createdAt", "updatedAt"}) {
            if (object.has(key) && integer(object, key) < 0) {
                throw new JSONException("Invalid timestamp: " + key);
            }
        }
    }

    static long integer(JSONObject object, String key) throws JSONException {
        Object value = object.get(key);
        if (!(value instanceof Integer) && !(value instanceof Long)) {
            throw new JSONException("Expected integer: " + key);
        }
        return ((Number) value).longValue();
    }

    static void validateValue(Object value, String type) throws JSONException {
        if (value == JSONObject.NULL || "".equals(value)) return;
        try {
            if ("string".equals(type)) {
                if (!(value instanceof String)) throw new IllegalArgumentException();
            } else {
                FormatUtil.parseValue(String.valueOf(value), type);
            }
        } catch (IllegalArgumentException e) {
            throw new JSONException("Invalid value for " + type + ": " + value);
        }
    }

    static ContentValues fieldValuesFromJson(JSONObject field, long trackerId, int fallbackOrder) throws JSONException {
        validateField(field);
        ContentValues values = new ContentValues();
        values.put("trackerId", trackerId);
        values.put("fieldKey", field.getString("key"));
        values.put("label", field.optString("label", field.getString("key")));
        values.put("type", field.optString("type", "string"));
        values.put("sortOrder", field.optInt("order", fallbackOrder));
        if (field.has("defaultValue") && !field.isNull("defaultValue")) {
            values.put("defaultValue", String.valueOf(field.get("defaultValue")));
        } else {
            values.putNull("defaultValue");
        }
        values.put("incrementValue", field.has("increment") ? FormatUtil.parseDouble(String.valueOf(field.get("increment"))) : 1);
        values.put("decimals", field.optInt("decimals", 1));
        values.put("required", field.optBoolean("required", false) ? 1 : 0);
        values.put("prefillFromPrevious", field.optBoolean("prefillFromPrevious", false) ? 1 : 0);
        validateRowText(values);
        return values;
    }
}

