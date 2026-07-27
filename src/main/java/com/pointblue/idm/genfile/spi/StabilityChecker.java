/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile.spi;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Returns true when a path has been stable long enough to claim.
 * Implementations typically require size+mtime unchanged across observations.
 */
public interface StabilityChecker {
    boolean isStable(Path path) throws IOException;
}
