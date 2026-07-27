/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile.subscriber;

import com.pointblue.idm.genfile.config.SubscriberFormat;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class SubscriberSettings {
    private final SubscriberFormat format;
    private final Path workDir;
    private final Path destDir;
    private final Path localCopyDir;
    private final int maxRecords;
    private final int maxAgeSeconds;
    private final int idleSeconds;
    private final String fileNamePattern;
    private final Charset charset;
    private final char csvSeparator;
    private final boolean csvWriteHeader;
    private final String objectClass;
    private final List<String> schemaFields;
    private final String associationTemplate;
    private final List<String> postProcessCommand;
    private final long postProcessTimeoutSeconds;

    private SubscriberSettings(Builder b) {
        this.format = b.format;
        this.workDir = b.workDir;
        this.destDir = b.destDir;
        this.localCopyDir = b.localCopyDir;
        this.maxRecords = b.maxRecords;
        this.maxAgeSeconds = b.maxAgeSeconds;
        this.idleSeconds = b.idleSeconds;
        this.fileNamePattern = b.fileNamePattern;
        this.charset = b.charset;
        this.csvSeparator = b.csvSeparator;
        this.csvWriteHeader = b.csvWriteHeader;
        this.objectClass = b.objectClass;
        this.schemaFields = java.util.Collections.unmodifiableList(new ArrayList<>(b.schemaFields));
        this.associationTemplate = b.associationTemplate;
        this.postProcessCommand = java.util.Collections.unmodifiableList(new ArrayList<>(b.postProcessCommand));
        this.postProcessTimeoutSeconds = b.postProcessTimeoutSeconds;
    }

    public SubscriberFormat format() { return format; }
    public Path workDir() { return workDir; }
    public Path destDir() { return destDir; }
    public Path localCopyDir() { return localCopyDir; }
    public int maxRecords() { return maxRecords; }
    public int maxAgeSeconds() { return maxAgeSeconds; }
    public int idleSeconds() { return idleSeconds; }
    public String fileNamePattern() { return fileNamePattern; }
    public Charset charset() { return charset; }
    public char csvSeparator() { return csvSeparator; }
    public boolean csvWriteHeader() { return csvWriteHeader; }
    public String objectClass() { return objectClass; }
    public List<String> schemaFields() { return schemaFields; }
    public String associationTemplate() { return associationTemplate; }
    public List<String> postProcessCommand() { return postProcessCommand; }
    public long postProcessTimeoutSeconds() { return postProcessTimeoutSeconds; }

    public static SubscriberSettings fromRaw(
            Map<String, String> raw,
            SubscriberFormat format,
            String objectClass,
            List<String> schemaFields,
            String associationTemplate) {
        Builder b = new Builder();
        b.format = format;
        b.objectClass = objectClass;
        b.schemaFields = schemaFields;
        b.associationTemplate = associationTemplate == null ? "" : associationTemplate;
        b.workDir = Paths.get(str(raw, "sub.workDir", "/var/tmp/genfile2/sub-work"));
        b.destDir = Paths.get(str(raw, "sub.destDir", "/var/tmp/genfile2/out"));
        String lc = str(raw, "sub.localCopyDir", "");
        b.localCopyDir = lc.isEmpty() ? null : Paths.get(lc);
        b.maxRecords = Math.max(0, intVal(raw, "sub.roll.maxRecords", 100));
        b.maxAgeSeconds = Math.max(0, intVal(raw, "sub.roll.maxAgeSeconds", 0));
        b.idleSeconds = Math.max(0, intVal(raw, "sub.roll.idleSeconds", 0));
        b.fileNamePattern = str(raw, "sub.fileNamePattern", "out-${timestamp}.csv");
        b.charset = charset(str(raw, "sub.encoding", "UTF-8"));
        String sep = str(raw, "csv.separator", ",");
        if ("{tab}".equalsIgnoreCase(sep)) {
            b.csvSeparator = '\t';
        } else if (sep.isEmpty()) {
            b.csvSeparator = ',';
        } else {
            b.csvSeparator = sep.charAt(0);
        }
        b.csvWriteHeader = bool(raw, "csv.writeHeader", true);
        b.postProcessCommand = ExternalPostProcessor.parseCommandLine(str(raw, "sub.postProcess", ""));
        b.postProcessTimeoutSeconds = Math.max(1L, longVal(raw, "sub.postProcessTimeoutSeconds", 60L));
        return b.build();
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

    private static boolean bool(Map<String, String> raw, String key, boolean def) {
        String v = raw.get(key);
        if (v == null || v.trim().isEmpty()) {
            return def;
        }
        return Boolean.parseBoolean(v.trim()) || "yes".equalsIgnoreCase(v.trim()) || "1".equals(v.trim());
    }

    private static Charset charset(String name) {
        try {
            return Charset.forName(name);
        } catch (Exception e) {
            return StandardCharsets.UTF_8;
        }
    }

    private static final class Builder {
        SubscriberFormat format;
        Path workDir;
        Path destDir;
        Path localCopyDir;
        int maxRecords = 100;
        int maxAgeSeconds;
        int idleSeconds;
        String fileNamePattern = "out-${timestamp}.csv";
        Charset charset = StandardCharsets.UTF_8;
        char csvSeparator = ',';
        boolean csvWriteHeader = true;
        String objectClass = "User";
        List<String> schemaFields = new ArrayList<>();
        String associationTemplate = "";
        List<String> postProcessCommand = new ArrayList<>();
        long postProcessTimeoutSeconds = 60L;

        SubscriberSettings build() {
            Objects.requireNonNull(format);
            Objects.requireNonNull(workDir);
            Objects.requireNonNull(destDir);
            return new SubscriberSettings(this);
        }
    }
}
