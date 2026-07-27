/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile.format.json;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.Iterator;

/** JSON Lines decoder: one JSON object per line. */
public final class JsonlRecordDecoder implements RecordDecoder {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final Charset charset;
    private final boolean skipEmptyLines;
    private BufferedReader reader;
    private Schema schema;

    public JsonlRecordDecoder(Charset charset, boolean skipEmptyLines) {
        this.charset = charset;
        this.skipEmptyLines = skipEmptyLines;
    }

    @Override
    public void open(Path path, Schema schema) throws IOException {
        this.schema = schema;
        this.reader = new BufferedReader(new InputStreamReader(Files.newInputStream(path), charset));
    }

    @Override
    public Record read() throws IOException {
        String line;
        while ((line = reader.readLine()) != null) {
            if (skipEmptyLines && line.trim().isEmpty()) {
                continue;
            }
            JsonNode node = MAPPER.readTree(line);
            return toRecord(node, schema);
        }
        return null;
    }

    static Record toRecord(JsonNode node, Schema schema) {
        Record.Builder b = Record.builder();
        if (schema != null && !schema.fields().isEmpty()) {
            for (String field : schema.fields()) {
                JsonNode v = node.get(field);
                b.put(field, nodeToValue(v));
            }
        } else if (node != null && node.isObject()) {
            Iterator<String> names = node.fieldNames();
            while (names.hasNext()) {
                String n = names.next();
                b.put(n, nodeToValue(node.get(n)));
            }
        }
        return b.build();
    }

    private static FieldValue nodeToValue(JsonNode v) {
        if (v == null || v.isNull()) {
            return FieldValue.empty();
        }
        if (v.isBinary()) {
            try {
                return FieldValue.ofBinary(v.binaryValue());
            } catch (IOException e) {
                return FieldValue.ofText(v.asText());
            }
        }
        if (v.isValueNode()) {
            return FieldValue.ofText(v.asText());
        }
        return FieldValue.ofText(v.toString());
    }

    @Override
    public void close() throws IOException {
        if (reader != null) {
            reader.close();
            reader = null;
        }
    }
}
