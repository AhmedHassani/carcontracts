package com.ahd.backend.carcontracts.audit.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;

import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Removes secrets and binary payloads from audit log params/result before they are stored or archived.
 * <ul>
 *   <li>values of keys that look like passwords / tokens / secrets become "***"</li>
 *   <li>base64 / data-URI strings (images, files) become "[binary removed: N chars]"</li>
 *   <li>very long text is truncated</li>
 * </ul>
 */
public final class AuditSanitizer {

    public static final String MASK = "***";
    static final int MAX_TEXT_LENGTH = 20_000;
    private static final int MIN_BASE64_LENGTH = 256;

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Pattern BASE64 = Pattern.compile("^[A-Za-z0-9+/=_\\-\\r\\n]+$");

    // fallback (non-JSON text): "password":"..." , "accessToken" : "..."
    private static final Pattern SENSITIVE_PAIR = Pattern.compile(
            "(\"[A-Za-z0-9_]*(?i:password|passwd|pwd|token|secret|apikey|api_key)[A-Za-z0-9_]*\"\\s*:\\s*)\"(?:[^\"\\\\]|\\\\.)*\"");
    private static final Pattern DATA_URI = Pattern.compile("data:[a-zA-Z0-9.+/-]+;base64,[A-Za-z0-9+/=]+");
    private static final Pattern LONG_BASE64 = Pattern.compile("[A-Za-z0-9+/=]{" + MIN_BASE64_LENGTH + ",}");

    private AuditSanitizer() {
    }

    /** Sanitizes a JSON (or plain) string. Never throws. */
    public static String sanitize(String text) {
        if (text == null || text.isEmpty()) return text;
        String out;
        try {
            JsonNode node = MAPPER.readTree(text);
            if (node == null || node.isMissingNode()) {
                out = sanitizePlain(text);
            } else {
                out = MAPPER.writeValueAsString(sanitizeNode(node));
            }
        } catch (Exception notJson) {
            out = sanitizePlain(text);
        }
        return truncate(out);
    }

    public static boolean isSensitiveKey(String key) {
        if (key == null) return false;
        String k = key.toLowerCase(Locale.ROOT);
        return k.contains("password") || k.contains("passwd") || k.equals("pwd")
                || k.contains("token") || k.contains("secret")
                || k.equals("apikey") || k.equals("api_key");
    }

    static boolean looksBinary(String s) {
        if (s == null) return false;
        if (s.startsWith("data:") && s.contains(";base64,")) return true;
        return s.length() >= MIN_BASE64_LENGTH && BASE64.matcher(s).matches();
    }

    private static JsonNode sanitizeNode(JsonNode node) {
        if (node.isObject()) {
            ObjectNode obj = (ObjectNode) node;
            Iterator<Map.Entry<String, JsonNode>> it = obj.fields();
            while (it.hasNext()) {
                Map.Entry<String, JsonNode> e = it.next();
                JsonNode v = e.getValue();
                if (isSensitiveKey(e.getKey()) && v != null && !v.isNull() && (v.isValueNode())) {
                    e.setValue(TextNode.valueOf(MASK));
                } else {
                    e.setValue(sanitizeNode(v));
                }
            }
            return obj;
        }
        if (node.isArray()) {
            ArrayNode arr = (ArrayNode) node;
            for (int i = 0; i < arr.size(); i++) {
                arr.set(i, sanitizeNode(arr.get(i)));
            }
            return arr;
        }
        if (node.isTextual()) {
            String s = node.textValue();
            if (looksBinary(s)) return TextNode.valueOf(binaryPlaceholder(s));
            // JSON stored as a string inside JSON (e.g. a field holding a serialized object)
            String trimmed = s.trim();
            if ((trimmed.startsWith("{") && trimmed.endsWith("}")) || (trimmed.startsWith("[") && trimmed.endsWith("]"))) {
                try {
                    JsonNode inner = MAPPER.readTree(trimmed);
                    return TextNode.valueOf(MAPPER.writeValueAsString(sanitizeNode(inner)));
                } catch (Exception ignored) {
                    // not JSON, keep as is
                }
            }
        }
        return node;
    }

    private static String sanitizePlain(String text) {
        String s = SENSITIVE_PAIR.matcher(text).replaceAll("$1\"" + MASK + "\"");
        s = DATA_URI.matcher(s).replaceAll("[binary removed]");
        s = LONG_BASE64.matcher(s).replaceAll("[binary removed]");
        return s;
    }

    private static String binaryPlaceholder(String s) {
        return "[binary removed: " + s.length() + " chars]";
    }

    private static String truncate(String s) {
        if (s == null || s.length() <= MAX_TEXT_LENGTH) return s;
        return s.substring(0, MAX_TEXT_LENGTH) + "...[truncated " + (s.length() - MAX_TEXT_LENGTH) + " chars]";
    }
}
