/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile.publisher;

import com.pointblue.idm.genfile.spi.StabilityChecker;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Requires {@code requiredObservations} consecutive observations of the same size+mtime.
 * Call {@link #isStable(Path)} at most once per path per poll cycle; spacing is owned by the loop.
 */
public final class SizeMtimeStabilityChecker implements StabilityChecker {
    private final int requiredObservations;
    private final Map<String, Observation> observations = new HashMap<>();

    public SizeMtimeStabilityChecker(int requiredObservations) {
        this.requiredObservations = Math.max(1, requiredObservations);
    }

    @Override
    public boolean isStable(Path path) throws IOException {
        Objects.requireNonNull(path);
        if (!Files.isRegularFile(path)) {
            observations.remove(key(path));
            return false;
        }
        BasicFileAttributes attrs = Files.readAttributes(path, BasicFileAttributes.class);
        long size = attrs.size();
        long mtime = attrs.lastModifiedTime().toMillis();
        String k = key(path);
        Observation prev = observations.get(k);
        if (prev == null || prev.size != size || prev.mtime != mtime) {
            observations.put(k, new Observation(size, mtime, 1));
            return requiredObservations <= 1;
        }
        int count = prev.count + 1;
        observations.put(k, new Observation(size, mtime, count));
        return count >= requiredObservations;
    }

    public void forget(Path path) {
        if (path != null) {
            observations.remove(key(path));
        }
    }

    private static String key(Path path) {
        return path.toAbsolutePath().normalize().toString();
    }

    private static final class Observation {
        final long size;
        final long mtime;
        final int count;

        Observation(long size, long mtime, int count) {
            this.size = size;
            this.mtime = mtime;
            this.count = count;
        }
    }
}
