/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile.naming;

import com.pointblue.idm.genfile.model.Record;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Patterns: ${timestamp}, ${uuid}, ${field.xxx}
 */
public final class FileNameGenerator {
    private static final Pattern TOKEN = Pattern.compile("\\$\\{([^}]+)\\}");
    private static final DateTimeFormatter TS =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS").withZone(ZoneOffset.UTC);

    private final String pattern;

    public FileNameGenerator(String pattern) {
        this.pattern = pattern == null || pattern.isEmpty() ? "out-${timestamp}.csv" : pattern;
    }

    public String generate(Record record) {
        Matcher m = TOKEN.matcher(pattern);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String key = m.group(1).trim();
            String rep;
            if ("timestamp".equals(key)) {
                rep = TS.format(Instant.now());
            } else if ("uuid".equals(key)) {
                rep = UUID.randomUUID().toString().replace("-", "");
            } else if (key.startsWith("field.")) {
                String field = key.substring("field.".length());
                rep = record == null ? "" : record.getText(field).orElse("");
            } else {
                rep = record == null ? "" : record.getText(key).orElse("");
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(rep == null ? "" : rep));
        }
        m.appendTail(sb);
        return sb.toString();
    }
}
