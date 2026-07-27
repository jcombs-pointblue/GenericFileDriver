/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile.spi;

import java.nio.file.Path;
import java.util.Objects;

/** A source file copied into the work area for processing. */
public final class ClaimedFile {
    private final Path source;
    private final Path workCopy;

    public ClaimedFile(Path source, Path workCopy) {
        this.source = Objects.requireNonNull(source);
        this.workCopy = Objects.requireNonNull(workCopy);
    }

    public Path source() {
        return source;
    }

    public Path workCopy() {
        return workCopy;
    }
}
