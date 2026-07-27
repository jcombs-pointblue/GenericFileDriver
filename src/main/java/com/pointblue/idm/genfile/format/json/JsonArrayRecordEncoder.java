/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile.format.json;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pointblue.idm.genfile.model.FieldValue;
import com.pointblue.idm.genfile.model.Record;
import com.pointblue.idm.genfile.model.Schema;
import com.pointblue.idm.genfile.spi.RecordEncoder;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** Writes a JSON array of objects; closes with trailing ]. */
public final class JsonArrayRecordEncoder implements RecordEncoder {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private Path path;
    private OutputStream out;
    private JsonGenerator gen;
    private Schema schema;
    private boolean first = true;

    @Override
    public void open(Path path, Schema schema) throws IOException {
        this.path = path;
        this.schema = schema;
        this.first = true;
        Files.createDirectories(path.getParent());
        this.out = Files.newOutputStream(path);
        this.gen = MAPPER.getFactory().createGenerator(out);
        gen.writeStartArray();
    }

    @Override
    public void write(Record record) throws IOException {
        Map<String, Object> obj = new LinkedHashMap<>();
        for (String name : schema.fields()) {
            FieldValue v = record.get(name).orElse(FieldValue.empty());
            if (v.isNull()) {
                obj.put(name, null);
            } else if (v.isBinary()) {
                obj.put(name, v.asBinary());
            } else {
                obj.put(name, v.asText());
            }
        }
        MAPPER.writeValue(gen, obj);
        first = false;
    }

    @Override
    public Path finish() throws IOException {
        close();
        return path;
    }

    @Override
    public void close() throws IOException {
        if (gen != null) {
            gen.writeEndArray();
            gen.flush();
            gen.close();
            gen = null;
        }
        if (out != null) {
            out.close();
            out = null;
        }
    }
}
