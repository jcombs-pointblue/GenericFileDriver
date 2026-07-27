/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile.format.json;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pointblue.idm.genfile.model.Record;
import com.pointblue.idm.genfile.model.Schema;
import com.pointblue.idm.genfile.spi.RecordDecoder;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** Streaming decoder for a top-level JSON array of objects. */
public final class JsonArrayRecordDecoder implements RecordDecoder {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private InputStream in;
    private JsonParser parser;
    private Schema schema;
    private boolean started;

    @Override
    public void open(Path path, Schema schema) throws IOException {
        this.schema = schema;
        this.in = Files.newInputStream(path);
        this.parser = MAPPER.getFactory().createParser(in);
        this.started = false;
    }

    @Override
    public Record read() throws IOException {
        if (!started) {
            JsonToken t = parser.nextToken();
            if (t != JsonToken.START_ARRAY) {
                throw new IOException("Expected JSON array at root, got " + t);
            }
            started = true;
        }
        JsonToken t = parser.nextToken();
        if (t == null || t == JsonToken.END_ARRAY) {
            return null;
        }
        JsonNode node = MAPPER.readTree(parser);
        return JsonlRecordDecoder.toRecord(node, schema);
    }

    @Override
    public void close() throws IOException {
        if (parser != null) {
            parser.close();
            parser = null;
        }
        if (in != null) {
            in.close();
            in = null;
        }
    }
}
