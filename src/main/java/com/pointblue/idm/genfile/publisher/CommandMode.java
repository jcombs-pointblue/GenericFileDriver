/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile.publisher;

import java.util.Locale;
import java.util.Optional;

public enum CommandMode {
    ADD,
    MODIFY,
    DELETE,
    DYNAMIC,
    DYNAMIC_INPUT;

    public static Optional<CommandMode> from(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return Optional.empty();
        }
        try {
            return Optional.of(valueOf(raw.trim().toUpperCase(Locale.ROOT).replace('-', '_')));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
