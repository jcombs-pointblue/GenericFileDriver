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
import com.pointblue.idm.genfile.spi.RecordEncoder;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

public final class CsvRecordEncoder implements RecordEncoder {
    private final char separator;
    private final boolean writeHeader;
    private final Charset charset;

    private Path path;
    private BufferedWriter writer;
    private Schema schema;

    public CsvRecordEncoder(char separator, boolean writeHeader, Charset charset) {
        this.separator = separator;
        this.writeHeader = writeHeader;
        this.charset = charset;
    }

    @Override
    public void open(Path path, Schema schema) throws IOException {
        this.path = path;
        this.schema = schema;
        Files.createDirectories(path.getParent());
        this.writer = new BufferedWriter(new OutputStreamWriter(Files.newOutputStream(path), charset));
        if (writeHeader) {
            writeRow(schema.fields());
        }
    }

    @Override
    public void write(Record record) throws IOException {
        List<String> cols = new ArrayList<>(schema.fields().size());
        for (String name : schema.fields()) {
            FieldValue v = record.get(name).orElse(FieldValue.empty());
            if (v.isNull()) {
                cols.add("");
            } else if (v.isBinary()) {
                cols.add(Base64.getEncoder().encodeToString(v.asBinary()));
            } else {
                cols.add(v.asText() == null ? "" : v.asText());
            }
        }
        writeRow(cols);
    }

    private void writeRow(List<String> cols) throws IOException {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cols.size(); i++) {
            if (i > 0) {
                sb.append(separator);
            }
            sb.append(escapeField(cols.get(i)));
        }
        writer.write(sb.toString());
        writer.newLine();
    }

    String escapeField(String value) {
        if (value == null) {
            return "";
        }
        boolean need = false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == separator || c == '"' || c == '\n' || c == '\r') {
                need = true;
                break;
            }
        }
        if (!need) {
            return value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    @Override
    public Path finish() throws IOException {
        close();
        return path;
    }

    @Override
    public void close() throws IOException {
        if (writer != null) {
            writer.flush();
            writer.close();
            writer = null;
        }
    }
}
