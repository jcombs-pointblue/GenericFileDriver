/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Ordered application schema field names (single object class for v2.0). */
public final class Schema {
    private final List<String> fields;

    public Schema(List<String> fields) {
        this.fields = Collections.unmodifiableList(new ArrayList<>(Objects.requireNonNull(fields)));
    }

    public List<String> fields() {
        return fields;
    }

    public int size() {
        return fields.size();
    }
}
