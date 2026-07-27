/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** One logical application record (row or image/binary unit). */
public final class Record {
    private final Map<String, FieldValue> fields;

    public Record(Map<String, FieldValue> fields) {
        this.fields = Collections.unmodifiableMap(new LinkedHashMap<>(Objects.requireNonNull(fields)));
    }

    public static Builder builder() {
        return new Builder();
    }

    public Map<String, FieldValue> fields() {
        return fields;
    }

    public Optional<FieldValue> get(String name) {
        return Optional.ofNullable(fields.get(name));
    }

    public Optional<String> getText(String name) {
        FieldValue v = fields.get(name);
        if (v == null || v.isNull()) {
            return Optional.empty();
        }
        return Optional.ofNullable(v.asText());
    }

    public static final class Builder {
        private final Map<String, FieldValue> fields = new LinkedHashMap<>();

        public Builder put(String name, FieldValue value) {
            fields.put(name, value == null ? FieldValue.empty() : value);
            return this;
        }

        public Builder putText(String name, String text) {
            fields.put(name, text == null ? FieldValue.empty() : FieldValue.ofText(text));
            return this;
        }

        public Builder putBinary(String name, byte[] data) {
            fields.put(name, FieldValue.ofBinary(data));
            return this;
        }

        public Record build() {
            return new Record(fields);
        }
    }
}
