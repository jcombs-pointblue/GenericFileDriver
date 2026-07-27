/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile.config;

import java.util.Locale;
import java.util.Optional;

/** Allowlisted subscriber output formats for v2.0. */
public enum SubscriberFormat {
    CSV("csv"),
    JSONL("jsonl"),
    JSON_ARRAY("json-array"),
    DISABLED("disabled");

    private final String alias;

    SubscriberFormat(String alias) {
        this.alias = alias;
    }

    public String alias() {
        return alias;
    }

    public static Optional<SubscriberFormat> fromAlias(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return Optional.empty();
        }
        String key = raw.trim().toLowerCase(Locale.ROOT);
        for (SubscriberFormat f : values()) {
            if (f.alias.equals(key) || f.name().equalsIgnoreCase(key)) {
                return Optional.of(f);
            }
        }
        return Optional.empty();
    }
}
