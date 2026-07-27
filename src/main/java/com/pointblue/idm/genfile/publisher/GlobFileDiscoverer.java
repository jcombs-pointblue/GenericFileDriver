/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile.publisher;

import com.pointblue.idm.genfile.spi.FileDiscoverer;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Discovers regular files matching a glob or regex against the file name. */
public final class GlobFileDiscoverer implements FileDiscoverer {
    private final String pattern;
    private final boolean regex;

    public GlobFileDiscoverer(String pattern, boolean regex) {
        this.pattern = pattern == null || pattern.isEmpty() ? "*" : pattern;
        this.regex = regex;
    }

    @Override
    public List<Path> discover(Path sourceDir) throws IOException {
        Objects.requireNonNull(sourceDir, "sourceDir");
        if (!Files.isDirectory(sourceDir)) {
            // Missing or non-directory source: treat as empty drop (init creates dirs when enabled).
            return Collections.emptyList();
        }
        if (regex) {
            Pattern p = Pattern.compile(pattern);
            try (Stream<Path> stream = Files.list(sourceDir)) {
                return stream
                        .filter(Files::isRegularFile)
                        .filter(path -> p.matcher(path.getFileName().toString()).matches())
                        .sorted()
                        .collect(Collectors.toList());
            }
        }
        String glob = pattern.contains("/") || pattern.contains("\\") ? pattern : pattern;
        List<Path> out = new ArrayList<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(sourceDir, glob)) {
            for (Path p : ds) {
                if (Files.isRegularFile(p)) {
                    out.add(p);
                }
            }
        }
        Collections.sort(out);
        return out;
    }
}
