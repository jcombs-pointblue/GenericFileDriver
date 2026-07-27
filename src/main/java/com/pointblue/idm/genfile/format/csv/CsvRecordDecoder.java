/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile.format.csv;

import com.pointblue.idm.genfile.model.FieldValue;
import com.pointblue.idm.genfile.model.Record;
import com.pointblue.idm.genfile.model.Schema;
import com.pointblue.idm.genfile.spi.RecordDecoder;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Streaming CSV decoder with quote support (RFC 4180-ish). */
public final class CsvRecordDecoder implements RecordDecoder {
    private final char separator;
    private final boolean hasHeader;
    private final boolean useHeaderNames;
    private final boolean skipEmptyLines;
    private final Charset charset;

    private BufferedReader reader;
    private String[] fieldNames;
    private Schema schema;

    public CsvRecordDecoder(char separator, boolean hasHeader, boolean useHeaderNames, boolean skipEmptyLines, Charset charset) {
        this.separator = separator;
        this.hasHeader = hasHeader;
        this.useHeaderNames = useHeaderNames;
        this.skipEmptyLines = skipEmptyLines;
        this.charset = charset;
    }

    @Override
    public void open(Path path, Schema schema) throws IOException {
        this.schema = schema;
        this.reader = new BufferedReader(new InputStreamReader(Files.newInputStream(path), charset));
        if (hasHeader) {
            String headerLine = readNonEmptyLine();
            if (headerLine == null) {
                fieldNames = schema.fields().toArray(new String[0]);
                return;
            }
            List<String> header = parseLine(headerLine);
            if (useHeaderNames) {
                fieldNames = header.toArray(new String[0]);
            } else {
                fieldNames = schema.fields().toArray(new String[0]);
            }
        } else {
            fieldNames = schema.fields().toArray(new String[0]);
        }
    }

    @Override
    public Record read() throws IOException {
        String line = readNonEmptyLine();
        if (line == null) {
            return null;
        }
        List<String> values = parseLine(line);
        Record.Builder b = Record.builder();
        for (int i = 0; i < fieldNames.length; i++) {
            String name = fieldNames[i];
            String val = i < values.size() ? values.get(i) : "";
            b.put(name, FieldValue.ofText(val));
        }
        // extra columns ignored; missing columns empty
        return b.build();
    }

    private String readNonEmptyLine() throws IOException {
        String line;
        while ((line = reader.readLine()) != null) {
            if (skipEmptyLines && line.trim().isEmpty()) {
                continue;
            }
            return line;
        }
        return null;
    }

    /** Package-visible for tests. */
    List<String> parseLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        cur.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    cur.append(c);
                }
            } else {
                if (c == '"') {
                    inQuotes = true;
                } else if (c == separator) {
                    fields.add(cur.toString());
                    cur.setLength(0);
                } else {
                    cur.append(c);
                }
            }
        }
        fields.add(cur.toString());
        return fields;
    }

    @Override
    public void close() throws IOException {
        if (reader != null) {
            reader.close();
            reader = null;
        }
    }
}
