/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.pointblue.idm.genfile.format.image;

import java.util.Locale;
import java.util.Map;

/** Image pipeline budgets and resize options. */
public final class ImageSettings {
    public enum ResizeMode {
        NONE,
        MAX_EDGE,
        BOX
    }

    public enum OutputFormat {
        KEEP,
        JPEG,
        PNG
    }

    private final long maxInputBytes;
    private final long maxPixels;
    private final ResizeMode resizeMode;
    private final int maxEdge;
    private final int boxWidth;
    private final int boxHeight;
    private final OutputFormat outputFormat;
    private final long maxOutputBytes;
    private final float jpegQuality;
    private final boolean failOnDecodeError;

    private ImageSettings(Builder b) {
        this.maxInputBytes = b.maxInputBytes;
        this.maxPixels = b.maxPixels;
        this.resizeMode = b.resizeMode;
        this.maxEdge = b.maxEdge;
        this.boxWidth = b.boxWidth;
        this.boxHeight = b.boxHeight;
        this.outputFormat = b.outputFormat;
        this.maxOutputBytes = b.maxOutputBytes;
        this.jpegQuality = b.jpegQuality;
        this.failOnDecodeError = b.failOnDecodeError;
    }

    public long maxInputBytes() {
        return maxInputBytes;
    }

    public long maxPixels() {
        return maxPixels;
    }

    public ResizeMode resizeMode() {
        return resizeMode;
    }

    public int maxEdge() {
        return maxEdge;
    }

    public int boxWidth() {
        return boxWidth;
    }

    public int boxHeight() {
        return boxHeight;
    }

    public OutputFormat outputFormat() {
        return outputFormat;
    }

    public long maxOutputBytes() {
        return maxOutputBytes;
    }

    public float jpegQuality() {
        return jpegQuality;
    }

    public boolean failOnDecodeError() {
        return failOnDecodeError;
    }

    public static ImageSettings fromRaw(Map<String, String> raw) {
        Builder b = new Builder();
        b.maxInputBytes = Math.max(0L, longVal(raw, "image.maxInputBytes", 20_000_000L));
        b.maxPixels = Math.max(0L, longVal(raw, "image.maxPixels", 40_000_000L));
        b.resizeMode = resizeMode(str(raw, "image.resizeMode", "MAX_EDGE"));
        b.maxEdge = Math.max(0, intVal(raw, "image.maxEdge", 96));
        b.boxWidth = Math.max(0, intVal(raw, "image.width", 96));
        b.boxHeight = Math.max(0, intVal(raw, "image.height", 96));
        b.outputFormat = outputFormat(str(raw, "image.outputFormat", "jpeg"));
        b.maxOutputBytes = Math.max(0L, longVal(raw, "image.maxOutputBytes", 100_000L));
        b.jpegQuality = Math.min(1.0f, Math.max(0.05f, floatVal(raw, "image.jpegQuality", 0.85f)));
        b.failOnDecodeError = bool(raw, "image.failOnDecodeError", true);
        return b.build();
    }

    private static ResizeMode resizeMode(String raw) {
        try {
            return ResizeMode.valueOf(raw.trim().toUpperCase(Locale.ROOT).replace('-', '_'));
        } catch (Exception e) {
            return ResizeMode.MAX_EDGE;
        }
    }

    private static OutputFormat outputFormat(String raw) {
        String k = raw.trim().toLowerCase(Locale.ROOT);
        if ("png".equals(k)) {
            return OutputFormat.PNG;
        }
        if ("keep".equals(k) || "source".equals(k)) {
            return OutputFormat.KEEP;
        }
        return OutputFormat.JPEG;
    }

    private static String str(Map<String, String> raw, String key, String def) {
        String v = raw.get(key);
        return v == null || v.trim().isEmpty() ? def : v.trim();
    }

    private static int intVal(Map<String, String> raw, String key, int def) {
        try {
            return Integer.parseInt(str(raw, key, Integer.toString(def)));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static long longVal(Map<String, String> raw, String key, long def) {
        try {
            return Long.parseLong(str(raw, key, Long.toString(def)));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static float floatVal(Map<String, String> raw, String key, float def) {
        try {
            return Float.parseFloat(str(raw, key, Float.toString(def)));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static boolean bool(Map<String, String> raw, String key, boolean def) {
        String v = raw.get(key);
        if (v == null || v.trim().isEmpty()) {
            return def;
        }
        return Boolean.parseBoolean(v.trim()) || "yes".equalsIgnoreCase(v.trim()) || "1".equals(v.trim());
    }

    private static final class Builder {
        long maxInputBytes = 20_000_000L;
        long maxPixels = 40_000_000L;
        ResizeMode resizeMode = ResizeMode.MAX_EDGE;
        int maxEdge = 96;
        int boxWidth = 96;
        int boxHeight = 96;
        OutputFormat outputFormat = OutputFormat.JPEG;
        long maxOutputBytes = 100_000L;
        float jpegQuality = 0.85f;
        boolean failOnDecodeError = true;

        ImageSettings build() {
            return new ImageSettings(this);
        }
    }
}
