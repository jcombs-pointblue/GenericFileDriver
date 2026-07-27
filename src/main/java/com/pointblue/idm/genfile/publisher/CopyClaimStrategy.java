/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile.publisher;

import com.novell.nds.dirxml.driver.Trace;
import com.pointblue.idm.genfile.spi.ClaimStrategy;
import com.pointblue.idm.genfile.spi.ClaimedFile;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import com.pointblue.idm.genfile.util.PathMoves;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * Claims by copying into workDir; on success archives or deletes source;
 * on failure moves source to quarantine (if configured) and keeps work copy.
 */
public final class CopyClaimStrategy implements ClaimStrategy {
    private static final DateTimeFormatter RUN_FMT =
            DateTimeFormatter.ofPattern("yyyy.MM.dd_HH.mm.ss.SSS").withZone(ZoneOffset.UTC);

    private final Path workDir;
    private final Path archiveDir;
    private final Path quarantineDir;
    private final Trace trace;

    public CopyClaimStrategy(Path workDir, Path archiveDir, Path quarantineDir, Trace trace) {
        this.workDir = Objects.requireNonNull(workDir);
        this.archiveDir = archiveDir;
        this.quarantineDir = quarantineDir;
        this.trace = trace;
    }

    @Override
    public ClaimedFile claim(Path source) throws IOException {
        Files.createDirectories(workDir);
        Path runDir = workDir.resolve(RUN_FMT.format(Instant.now()));
        Files.createDirectories(runDir);
        Path workCopy = runDir.resolve(source.getFileName().toString());
        Files.copy(source, workCopy, StandardCopyOption.COPY_ATTRIBUTES, StandardCopyOption.REPLACE_EXISTING);
        if (trace != null) {
            trace.trace("claimed " + source + " -> " + workCopy, 2);
        }
        return new ClaimedFile(source.toAbsolutePath().normalize(), workCopy.toAbsolutePath().normalize());
    }

    @Override
    public void onSuccess(ClaimedFile claimed) throws IOException {
        Path source = claimed.source();
        if (!Files.exists(source)) {
            return;
        }
        if (archiveDir != null) {
            Files.createDirectories(archiveDir);
            Path dest = unique(archiveDir, source.getFileName().toString());
            PathMoves.moveReplace(source, dest);
            if (trace != null) {
                trace.trace("archived source to " + dest, 2);
            }
        } else {
            Files.deleteIfExists(source);
            if (trace != null) {
                trace.trace("deleted source " + source, 2);
            }
        }
    }

    @Override
    public void onFailure(ClaimedFile claimed, Exception error) throws IOException {
        Path source = claimed.source();
        if (quarantineDir != null && Files.exists(source)) {
            Files.createDirectories(quarantineDir);
            Path dest = unique(quarantineDir, source.getFileName().toString());
            PathMoves.moveReplace(source, dest);
            Path err = dest.resolveSibling(dest.getFileName().toString() + ".error.txt");
            StringWriter sw = new StringWriter();
            if (error != null) {
                error.printStackTrace(new PrintWriter(sw));
            }
            String msg = error == null
                    ? "unknown"
                    : (error.getMessage() == null ? error.getClass().getName() : error.getMessage());
            Files.write(err, ("failed: " + msg + "\n" + sw).getBytes(StandardCharsets.UTF_8));
            if (trace != null) {
                trace.trace("quarantined source to " + dest, 1);
            }
        } else if (trace != null) {
            trace.trace("failure; source left in place: " + source, 1);
        }
    }

    private static Path unique(Path dir, String name) throws IOException {
        Path dest = dir.resolve(name);
        if (!Files.exists(dest)) {
            return dest;
        }
        int i = 1;
        while (true) {
            Path candidate = dir.resolve(name + "." + i);
            if (!Files.exists(candidate)) {
                return candidate;
            }
            i++;
            if (i > 10000) {
                throw new FileAlreadyExistsException(dest.toString());
            }
        }
    }
}
