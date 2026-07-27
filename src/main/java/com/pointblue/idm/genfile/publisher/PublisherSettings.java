/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile.publisher;

import com.pointblue.idm.genfile.config.PublisherFormat;
import com.pointblue.idm.genfile.format.image.ImageSettings;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/** Publisher-specific settings parsed from driver parameters. */
public final class PublisherSettings {
    private final PublisherFormat format;
    private final Path sourceDir;
    private final String filePattern;
    private final boolean patternIsRegex;
    private final Path workDir;
    private final Path archiveDir;
    private final Path quarantineDir;
    private final int pollSeconds;
    private final int stabilityPolls;
    private final long stabilityIntervalMs;
    private final CommandMode commandMode;
    private final String commandField;
    private final Pattern deletePattern;
    private final int heartbeatMinutes;
    private final int maxRetries;
    private final long retryBackoffMs;
    private final List<String> metaData;
    private final Set<String> sensitiveAttributes;
    private final Charset charset;
    private final char csvSeparator;
    private final boolean csvHasHeader;
    private final boolean csvSkipEmptyLines;
    private final String associationTemplate;
    private final String sourceDnTemplate;
    private final String objectClass;
    private final List<String> schemaFields;
    private final ImageSettings imageSettings;

    private PublisherSettings(Builder b) {
        this.format = b.format;
        this.sourceDir = b.sourceDir;
        this.filePattern = b.filePattern;
        this.patternIsRegex = b.patternIsRegex;
        this.workDir = b.workDir;
        this.archiveDir = b.archiveDir;
        this.quarantineDir = b.quarantineDir;
        this.pollSeconds = b.pollSeconds;
        this.stabilityPolls = b.stabilityPolls;
        this.stabilityIntervalMs = b.stabilityIntervalMs;
        this.commandMode = b.commandMode;
        this.commandField = b.commandField;
        this.deletePattern = b.deletePattern;
        this.heartbeatMinutes = b.heartbeatMinutes;
        this.maxRetries = b.maxRetries;
        this.retryBackoffMs = b.retryBackoffMs;
        this.metaData = Collections.unmodifiableList(new ArrayList<>(b.metaData));
        this.sensitiveAttributes = Collections.unmodifiableSet(new LinkedHashSet<>(b.sensitiveAttributes));
        this.charset = b.charset;
        this.csvSeparator = b.csvSeparator;
        this.csvHasHeader = b.csvHasHeader;
        this.csvSkipEmptyLines = b.csvSkipEmptyLines;
        this.associationTemplate = b.associationTemplate;
        this.sourceDnTemplate = b.sourceDnTemplate;
        this.objectClass = b.objectClass;
        this.schemaFields = Collections.unmodifiableList(new ArrayList<>(b.schemaFields));
        this.imageSettings = b.imageSettings;
    }

    public PublisherFormat format() { return format; }
    public Path sourceDir() { return sourceDir; }
    public String filePattern() { return filePattern; }
    public boolean patternIsRegex() { return patternIsRegex; }
    public Path workDir() { return workDir; }
    public Path archiveDir() { return archiveDir; }
    public Path quarantineDir() { return quarantineDir; }
    public int pollSeconds() { return pollSeconds; }
    public int stabilityPolls() { return stabilityPolls; }
    public long stabilityIntervalMs() { return stabilityIntervalMs; }
    public CommandMode commandMode() { return commandMode; }
    public String commandField() { return commandField; }
    public Pattern deletePattern() { return deletePattern; }
    public int heartbeatMinutes() { return heartbeatMinutes; }
    public int maxRetries() { return maxRetries; }
    public long retryBackoffMs() { return retryBackoffMs; }
    public List<String> metaData() { return metaData; }
    public Set<String> sensitiveAttributes() { return sensitiveAttributes; }
    public Charset charset() { return charset; }
    public char csvSeparator() { return csvSeparator; }
    public boolean csvHasHeader() { return csvHasHeader; }
    public boolean csvSkipEmptyLines() { return csvSkipEmptyLines; }
    public String associationTemplate() { return associationTemplate; }
    public String sourceDnTemplate() { return sourceDnTemplate; }
    public String objectClass() { return objectClass; }
    public List<String> schemaFields() { return schemaFields; }
    public ImageSettings imageSettings() { return imageSettings; }

    public static PublisherSettings fromRaw(Map<String, String> raw, PublisherFormat format,
            String objectClass, List<String> schemaFields, String associationTemplate, String sourceDnTemplate) {
        Builder b = new Builder();
        b.format = format;
        b.objectClass = objectClass;
        b.schemaFields = schemaFields;
        b.associationTemplate = associationTemplate == null ? "" : associationTemplate;
        b.sourceDnTemplate = sourceDnTemplate == null ? "" : sourceDnTemplate;
        b.imageSettings = ImageSettings.fromRaw(raw);

        b.sourceDir = path(raw, "pub.sourceDir", "/var/tmp/genfile2/in");
        b.workDir = path(raw, "pub.workDir", "/var/tmp/genfile2/work");
        String archive = str(raw, "pub.archiveDir", "");
        b.archiveDir = archive.isEmpty() ? null : Paths.get(archive);
        String quarantine = str(raw, "pub.quarantineDir", "/var/tmp/genfile2/quarantine");
        b.quarantineDir = quarantine.isEmpty() ? null : Paths.get(quarantine);
        b.filePattern = str(raw, "pub.filePattern", "*");
        b.patternIsRegex = bool(raw, "pub.filePatternIsRegex", false);
        b.pollSeconds = Math.max(1, intVal(raw, "pub.pollSeconds", 10));
        b.stabilityPolls = Math.max(1, intVal(raw, "pub.stabilityPolls", 2));
        b.stabilityIntervalMs = Math.max(100L, longVal(raw, "pub.stabilityIntervalMs", 1000L));
        b.commandMode = CommandMode.from(str(raw, "pub.command", "add")).orElse(CommandMode.ADD);
        b.commandField = str(raw, "pub.commandField", "");
        String delRe = str(raw, "pub.commandDeleteRegexp", "");
        b.deletePattern = delRe.isEmpty() ? null : Pattern.compile(delRe);
        b.heartbeatMinutes = Math.max(0, intVal(raw, "pub.heartbeatMinutes", 0));
        b.maxRetries = Math.max(0, intVal(raw, "pub.maxRetries", 3));
        b.retryBackoffMs = Math.max(100L, longVal(raw, "pub.retryBackoffMs", 5000L));
        String defaultMeta = format == PublisherFormat.IMAGE ? "fileName,fileSize" : "fileName,recordNumber";
        b.metaData = splitCsv(str(raw, "pub.metaData", defaultMeta));
        String defaultSensitive = format == PublisherFormat.IMAGE ? "content,contentBase64,imageBytes" : "";
        b.sensitiveAttributes = new LinkedHashSet<>(splitCsv(str(raw, "pub.sensitiveAttributes", defaultSensitive)));
        b.charset = charset(str(raw, "pub.encoding", "UTF-8"));
        String sep = str(raw, "csv.separator", ",");
        if ("{tab}".equalsIgnoreCase(sep)) {
            b.csvSeparator = '\t';
        } else if (sep.isEmpty()) {
            b.csvSeparator = ',';
        } else {
            b.csvSeparator = sep.charAt(0);
        }
        b.csvHasHeader = bool(raw, "csv.hasHeader", true);
        b.csvSkipEmptyLines = bool(raw, "csv.skipEmptyLines", true);
        return b.build();
    }

    private static Path path(Map<String, String> raw, String key, String def) {
        return Paths.get(str(raw, key, def));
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
        return Boolean.parseBoolean(v.trim()) || "1".equals(v.trim()) || "yes".equalsIgnoreCase(v.trim());
    }

    private static Charset charset(String name) {
        try {
            return Charset.forName(name);
        } catch (Exception e) {
            return StandardCharsets.UTF_8;
        }
    }

    private static List<String> splitCsv(String csv) {
        List<String> out = new ArrayList<>();
        if (csv == null || csv.trim().isEmpty()) {
            return out;
        }
        for (String p : csv.split(",")) {
            String t = p.trim();
            if (!t.isEmpty()) {
                out.add(t);
            }
        }
        return out;
    }

    private static final class Builder {
        PublisherFormat format;
        Path sourceDir;
        String filePattern = "*";
        boolean patternIsRegex;
        Path workDir;
        Path archiveDir;
        Path quarantineDir;
        int pollSeconds = 10;
        int stabilityPolls = 2;
        long stabilityIntervalMs = 1000L;
        CommandMode commandMode = CommandMode.ADD;
        String commandField = "";
        Pattern deletePattern;
        int heartbeatMinutes;
        int maxRetries = 3;
        long retryBackoffMs = 5000L;
        List<String> metaData = new ArrayList<>();
        Set<String> sensitiveAttributes = new LinkedHashSet<>();
        Charset charset = StandardCharsets.UTF_8;
        char csvSeparator = ',';
        boolean csvHasHeader = true;
        boolean csvSkipEmptyLines = true;
        String associationTemplate = "";
        String sourceDnTemplate = "";
        String objectClass = "User";
        List<String> schemaFields = new ArrayList<>();
        ImageSettings imageSettings = ImageSettings.fromRaw(Collections.emptyMap());

        PublisherSettings build() {
            Objects.requireNonNull(format);
            Objects.requireNonNull(sourceDir);
            Objects.requireNonNull(workDir);
            Objects.requireNonNull(imageSettings);
            return new PublisherSettings(this);
        }
    }
}
