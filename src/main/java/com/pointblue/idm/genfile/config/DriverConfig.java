/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile.config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Strongly typed driver configuration (v2).
 * Full parameter parsing lands with publisher/subscriber PRs; skeleton holds shared fields.
 */
public final class DriverConfig {
    private final String objectClass;
    private final List<String> schemaFields;
    private final String associationTemplate;
    private final String sourceDnTemplate;
    private final PublisherFormat publisherFormat;
    private final SubscriberFormat subscriberFormat;
    private final Map<String, String> rawParameters;

    private DriverConfig(Builder b) {
        this.objectClass = b.objectClass;
        this.schemaFields = Collections.unmodifiableList(new ArrayList<>(b.schemaFields));
        this.associationTemplate = b.associationTemplate;
        this.sourceDnTemplate = b.sourceDnTemplate;
        this.publisherFormat = b.publisherFormat;
        this.subscriberFormat = b.subscriberFormat;
        this.rawParameters = Collections.unmodifiableMap(new LinkedHashMap<>(b.rawParameters));
    }

    public String objectClass() {
        return objectClass;
    }

    public List<String> schemaFields() {
        return schemaFields;
    }

    public String associationTemplate() {
        return associationTemplate;
    }

    public String sourceDnTemplate() {
        return sourceDnTemplate;
    }

    public PublisherFormat publisherFormat() {
        return publisherFormat;
    }

    public SubscriberFormat subscriberFormat() {
        return subscriberFormat;
    }

    public Map<String, String> rawParameters() {
        return rawParameters;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String objectClass = "User";
        private List<String> schemaFields = new ArrayList<>();
        private String associationTemplate = "";
        private String sourceDnTemplate = "";
        private PublisherFormat publisherFormat = PublisherFormat.DISABLED;
        private SubscriberFormat subscriberFormat = SubscriberFormat.DISABLED;
        private Map<String, String> rawParameters = new LinkedHashMap<>();

        public Builder objectClass(String objectClass) {
            this.objectClass = Objects.requireNonNull(objectClass);
            return this;
        }

        public Builder schemaFields(List<String> schemaFields) {
            this.schemaFields = new ArrayList<>(schemaFields);
            return this;
        }

        public Builder schemaCsv(String csv) {
            if (csv == null || csv.trim().isEmpty()) {
                this.schemaFields = new ArrayList<>();
            } else {
                this.schemaFields = new ArrayList<>();
                for (String part : csv.split(",")) {
                    String t = part.trim();
                    if (!t.isEmpty()) {
                        this.schemaFields.add(t);
                    }
                }
            }
            return this;
        }

        public Builder associationTemplate(String associationTemplate) {
            this.associationTemplate = associationTemplate == null ? "" : associationTemplate;
            return this;
        }

        public Builder sourceDnTemplate(String sourceDnTemplate) {
            this.sourceDnTemplate = sourceDnTemplate == null ? "" : sourceDnTemplate;
            return this;
        }

        public Builder publisherFormat(PublisherFormat publisherFormat) {
            this.publisherFormat = Objects.requireNonNull(publisherFormat);
            return this;
        }

        public Builder subscriberFormat(SubscriberFormat subscriberFormat) {
            this.subscriberFormat = Objects.requireNonNull(subscriberFormat);
            return this;
        }

        public Builder rawParameters(Map<String, String> rawParameters) {
            this.rawParameters = new LinkedHashMap<>(rawParameters);
            return this;
        }

        public DriverConfig build() {
            return new DriverConfig(this);
        }
    }

    /** Default parameter definitions exposed to the engine at init. */
    public static Map<String, com.novell.nds.dirxml.driver.xds.Parameter> defaultParameterDefs() {
        Map<String, com.novell.nds.dirxml.driver.xds.Parameter> map = new LinkedHashMap<>();
        put(map, "objectClass", "User", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "schema", "cn,givenName,sn,mail", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "association-template", "", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "source-dn-template", "", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "pub.format", "disabled", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "sub.format", "disabled", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        // Publisher (PR2)
        put(map, "pub.sourceDir", "/var/tmp/genfile2/in", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "pub.workDir", "/var/tmp/genfile2/work", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "pub.archiveDir", "", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "pub.quarantineDir", "/var/tmp/genfile2/quarantine", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "pub.filePattern", "*", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "pub.filePatternIsRegex", "false", com.novell.nds.dirxml.driver.xds.DataType.BOOLEAN);
        put(map, "pub.pollSeconds", "10", com.novell.nds.dirxml.driver.xds.DataType.INT);
        put(map, "pub.stabilityPolls", "2", com.novell.nds.dirxml.driver.xds.DataType.INT);
        put(map, "pub.stabilityIntervalMs", "1000", com.novell.nds.dirxml.driver.xds.DataType.LONG);
        put(map, "pub.command", "add", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "pub.commandField", "", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "pub.commandDeleteRegexp", "", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "pub.heartbeatMinutes", "0", com.novell.nds.dirxml.driver.xds.DataType.INT);
        put(map, "pub.maxRetries", "3", com.novell.nds.dirxml.driver.xds.DataType.INT);
        put(map, "pub.retryBackoffMs", "5000", com.novell.nds.dirxml.driver.xds.DataType.LONG);
        put(map, "pub.metaData", "fileName,recordNumber", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "pub.sensitiveAttributes", "", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "pub.encoding", "UTF-8", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "csv.separator", ",", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "csv.hasHeader", "true", com.novell.nds.dirxml.driver.xds.DataType.BOOLEAN);
        put(map, "csv.skipEmptyLines", "true", com.novell.nds.dirxml.driver.xds.DataType.BOOLEAN);
        put(map, "csv.writeHeader", "true", com.novell.nds.dirxml.driver.xds.DataType.BOOLEAN);
        // Subscriber (PR3)
        put(map, "sub.workDir", "/var/tmp/genfile2/sub-work", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "sub.destDir", "/var/tmp/genfile2/out", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "sub.localCopyDir", "", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "sub.fileNamePattern", "out-${timestamp}.csv", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "sub.encoding", "UTF-8", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "sub.roll.maxRecords", "100", com.novell.nds.dirxml.driver.xds.DataType.INT);
        put(map, "sub.roll.maxAgeSeconds", "0", com.novell.nds.dirxml.driver.xds.DataType.INT);
        put(map, "sub.roll.idleSeconds", "0", com.novell.nds.dirxml.driver.xds.DataType.INT);
        put(map, "sub.postProcess", "", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "sub.postProcessTimeoutSeconds", "60", com.novell.nds.dirxml.driver.xds.DataType.LONG);
        // Image (PR4)
        put(map, "image.maxInputBytes", "20000000", com.novell.nds.dirxml.driver.xds.DataType.LONG);
        put(map, "image.maxPixels", "40000000", com.novell.nds.dirxml.driver.xds.DataType.LONG);
        put(map, "image.resizeMode", "MAX_EDGE", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "image.maxEdge", "96", com.novell.nds.dirxml.driver.xds.DataType.INT);
        put(map, "image.width", "96", com.novell.nds.dirxml.driver.xds.DataType.INT);
        put(map, "image.height", "96", com.novell.nds.dirxml.driver.xds.DataType.INT);
        put(map, "image.outputFormat", "jpeg", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "image.maxOutputBytes", "100000", com.novell.nds.dirxml.driver.xds.DataType.LONG);
        put(map, "image.jpegQuality", "0.85", com.novell.nds.dirxml.driver.xds.DataType.STRING);
        put(map, "image.failOnDecodeError", "true", com.novell.nds.dirxml.driver.xds.DataType.BOOLEAN);
        return map;
    }

    private static void put(Map<String, com.novell.nds.dirxml.driver.xds.Parameter> map, String name, String def,
            com.novell.nds.dirxml.driver.xds.DataType type) {
        map.put(name, new com.novell.nds.dirxml.driver.xds.Parameter(name, def, type));
    }

    public static DriverConfig fromParameters(Map<String, com.novell.nds.dirxml.driver.xds.Parameter> params) {
        Builder b = builder();
        Map<String, String> raw = new LinkedHashMap<>();
        for (Map.Entry<String, com.novell.nds.dirxml.driver.xds.Parameter> e : params.entrySet()) {
            if (e.getValue() != null) {
                raw.put(e.getKey(), e.getValue().toString());
            }
        }
        b.rawParameters(raw);
        if (params.containsKey("objectClass")) {
            b.objectClass(params.get("objectClass").toString());
        }
        if (params.containsKey("schema")) {
            b.schemaCsv(params.get("schema").toString());
        }
        if (params.containsKey("association-template")) {
            b.associationTemplate(params.get("association-template").toString());
        }
        if (params.containsKey("source-dn-template")) {
            b.sourceDnTemplate(params.get("source-dn-template").toString());
        }
        if (params.containsKey("pub.format")) {
            String v = params.get("pub.format").toString();
            b.publisherFormat(PublisherFormat.fromAlias(v).orElseThrow(
                    () -> new IllegalArgumentException("Unknown pub.format: " + v + " (allowed: csv, jsonl, json-array, image, disabled)")));
        }
        if (params.containsKey("sub.format")) {
            String v = params.get("sub.format").toString();
            b.subscriberFormat(SubscriberFormat.fromAlias(v).orElseThrow(
                    () -> new IllegalArgumentException("Unknown sub.format: " + v + " (allowed: csv, jsonl, json-array, disabled)")));
        }
        return b.build();
    }
}
