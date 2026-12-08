package com.pulseguard.config;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Typed access to a .properties file.
 * A value written as {@code env:NAME} is read from the environment variable NAME,
 * so secrets (bot tokens, webhooks) do not have to live in the file.
 */
public final class Config {

    private final Properties props;

    public Config(Properties props) {
        this.props = props;
    }

    public static Config load(Path file) throws IOException {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            p.load(r);
        }
        return new Config(p);
    }

    public static Config of(Map<String, String> values) {
        Properties p = new Properties();
        p.putAll(values);
        return new Config(p);
    }

    public String get(String key, String defaultValue) {
        String v = props.getProperty(key);
        if (v == null || v.isBlank()) {
            return defaultValue;
        }
        v = v.trim();
        if (v.startsWith("env:")) {
            String fromEnv = System.getenv(v.substring(4).trim());
            return (fromEnv == null || fromEnv.isBlank()) ? defaultValue : fromEnv.trim();
        }
        return v;
    }

    /** Returns the value, or null when missing/blank. */
    public String get(String key) {
        return get(key, null);
    }

    public int getInt(String key, int defaultValue) {
        String v = get(key);
        if (v == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(v);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + key + "' must be a whole number, got: " + v);
        }
    }

    public double getDouble(String key, double defaultValue) {
        String v = get(key);
        if (v == null) {
            return defaultValue;
        }
        try {
            return Double.parseDouble(v);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + key + "' must be a number, got: " + v);
        }
    }

    public boolean getBoolean(String key, boolean defaultValue) {
        String v = get(key);
        return v == null ? defaultValue : Boolean.parseBoolean(v);
    }

    /** Comma separated list, trimmed, empty items dropped. */
    public List<String> getList(String key, String defaultCsv) {
        String v = get(key, defaultCsv);
        List<String> out = new ArrayList<>();
        if (v == null) {
            return out;
        }
        for (String item : v.split(",")) {
            String t = item.trim();
            if (!t.isEmpty()) {
                out.add(t);
            }
        }
        return out;
    }

    /**
     * Parses {@code name@target,name2@target2} into an ordered map.
     * An item without '@' uses the whole text as both name and target.
     */
    public Map<String, String> getNamed(String key) {
        Map<String, String> out = new LinkedHashMap<>();
        for (String item : getList(key, null)) {
            int at = item.indexOf('@');
            if (at > 0 && at < item.length() - 1) {
                out.put(item.substring(0, at).trim(), item.substring(at + 1).trim());
            } else {
                out.put(item, item);
            }
        }
        return out;
    }
}
