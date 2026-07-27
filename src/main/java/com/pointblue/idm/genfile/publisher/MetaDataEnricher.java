/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile.publisher;

import com.pointblue.idm.genfile.model.FieldValue;
import com.pointblue.idm.genfile.model.Record;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Adds configured metadata fields onto each record. */
public final class MetaDataEnricher {
    private final List<String> fields;

    public MetaDataEnricher(List<String> fields) {
        this.fields = fields;
    }

    public Record enrich(Record base, Path sourceFile, Path workFile, int recordNumber, boolean isLast) {
        if (fields == null || fields.isEmpty()) {
            return base;
        }
        Map<String, FieldValue> map = new LinkedHashMap<>(base.fields());
        for (String raw : fields) {
            String key = raw.trim();
            if (key.isEmpty()) {
                continue;
            }
            String lk = key.toLowerCase(Locale.ROOT);
            switch (lk) {
                case "recordnumber":
                    map.put(key, FieldValue.ofText(Integer.toString(recordNumber)));
                    break;
                case "islastrecord":
                    map.put(key, FieldValue.ofText(Boolean.toString(isLast)));
                    break;
                case "filename":
                    map.put(key, FieldValue.ofText(sourceFile.getFileName().toString()));
                    break;
                case "filepath":
                    map.put(key, FieldValue.ofText(sourceFile.toString()));
                    break;
                case "filesize":
                    try {
                        long size = Files.size(workFile != null ? workFile : sourceFile);
                        map.put(key, FieldValue.ofText(Long.toString(size)));
                    } catch (Exception e) {
                        map.put(key, FieldValue.ofText("0"));
                    }
                    break;
                default:
                    // ignore unknown meta keys
                    break;
            }
        }
        return new Record(map);
    }
}
