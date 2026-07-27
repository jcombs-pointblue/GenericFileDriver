/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.pointblue.idm.genfile.format.image;

import com.pointblue.idm.genfile.format.image.ImageProcessor.ImageResult;
import com.pointblue.idm.genfile.model.FieldValue;
import com.pointblue.idm.genfile.model.Record;
import com.pointblue.idm.genfile.model.Schema;
import com.pointblue.idm.genfile.spi.RecordDecoder;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One image file → one record. Emits standard image fields; if a schema is provided,
 * only schema-listed fields (that exist) are kept, always including any schema name
 * that matches a standard field.
 */
public final class ImageRecordDecoder implements RecordDecoder {
    public static final String CONTENT = "content";
    public static final String CONTENT_BASE64 = "contentBase64";
    public static final String MEDIA_TYPE = "mediaType";
    public static final String WIDTH = "width";
    public static final String HEIGHT = "height";
    public static final String SOURCE_WIDTH = "sourceWidth";
    public static final String SOURCE_HEIGHT = "sourceHeight";
    public static final String SOURCE_FORMAT = "sourceFormat";
    public static final String OUTPUT_FORMAT = "outputFormat";
    public static final String FILE_NAME = "fileName";
    public static final String FILE_SIZE = "fileSize";

    private final ImageProcessor processor;
    private Path path;
    private Schema schema;
    private boolean consumed;

    public ImageRecordDecoder(ImageSettings settings) {
        this.processor = new ImageProcessor(settings);
    }

    @Override
    public void open(Path path, Schema schema) throws IOException {
        this.path = path;
        this.schema = schema;
        this.consumed = false;
    }

    @Override
    public Record read() throws IOException {
        if (consumed) {
            return null;
        }
        consumed = true;
        ImageResult result = processor.process(path);
        Map<String, FieldValue> all = new LinkedHashMap<>();
        all.put(CONTENT, FieldValue.ofBinary(result.content()));
        all.put(CONTENT_BASE64, FieldValue.ofText(Base64.getEncoder().encodeToString(result.content())));
        all.put(MEDIA_TYPE, FieldValue.ofText(result.mediaType()));
        all.put(WIDTH, FieldValue.ofText(Integer.toString(result.width())));
        all.put(HEIGHT, FieldValue.ofText(Integer.toString(result.height())));
        all.put(SOURCE_WIDTH, FieldValue.ofText(Integer.toString(result.sourceWidth())));
        all.put(SOURCE_HEIGHT, FieldValue.ofText(Integer.toString(result.sourceHeight())));
        all.put(SOURCE_FORMAT, FieldValue.ofText(result.sourceFormat()));
        all.put(OUTPUT_FORMAT, FieldValue.ofText(result.outputFormat()));
        all.put(FILE_NAME, FieldValue.ofText(path.getFileName().toString()));
        all.put(FILE_SIZE, FieldValue.ofText(Long.toString(result.sourceFileSize())));

        if (schema == null || schema.fields().isEmpty()) {
            return new Record(all);
        }
        // Prefer schema order; map common aliases (imageBytes -> content)
        Record.Builder b = Record.builder();
        for (String name : schema.fields()) {
            if (all.containsKey(name)) {
                b.put(name, all.get(name));
            } else if ("imageBytes".equals(name)) {
                b.put(name, all.get(CONTENT_BASE64));
            } else if ("imageWidth".equals(name)) {
                b.put(name, all.get(WIDTH));
            } else if ("imageHeight".equals(name)) {
                b.put(name, all.get(HEIGHT));
            } else if ("srcWidth".equals(name)) {
                b.put(name, all.get(SOURCE_WIDTH));
            } else if ("srcHeight".equals(name)) {
                b.put(name, all.get(SOURCE_HEIGHT));
            } else if ("srcFormat".equals(name)) {
                b.put(name, all.get(SOURCE_FORMAT));
            } else if ("imageFormat".equals(name)) {
                b.put(name, all.get(OUTPUT_FORMAT));
            } else {
                b.put(name, FieldValue.empty());
            }
        }
        return b.build();
    }

    @Override
    public void close() {
        path = null;
    }
}
