/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.pointblue.idm.genfile.subscriber;

import com.novell.nds.dirxml.driver.Trace;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Optional external command after a subscriber file is closed to dest.
 *
 * <p>Configured as whitespace-separated tokens (no shell). Placeholders:
 * {@code ${filePath}}, {@code ${fileName}}.
 */
public final class ExternalPostProcessor {
    private final List<String> template;
    private final long timeoutSeconds;
    private final Trace trace;

    public ExternalPostProcessor(List<String> template, long timeoutSeconds, Trace trace) {
        this.template = template == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(template));
        this.timeoutSeconds = Math.max(1L, timeoutSeconds);
        this.trace = trace;
    }

    public boolean enabled() {
        return !template.isEmpty();
    }

    public void afterClose(Path destFile) throws IOException {
        if (!enabled() || destFile == null) {
            return;
        }
        List<String> cmd = new ArrayList<>(template.size());
        String path = destFile.toAbsolutePath().normalize().toString();
        String name = destFile.getFileName().toString();
        for (String token : template) {
            cmd.add(token
                    .replace("${filePath}", path)
                    .replace("${fileName}", name));
        }
        if (trace != null) {
            trace.trace("postProcess: " + String.join(" ", cmd), 2);
        }
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        Process process;
        try {
            process = pb.start();
        } catch (IOException e) {
            throw new IOException("postProcess failed to start: " + e.getMessage()
                    + " (command: " + String.join(" ", cmd) + ")", e);
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (InputStream in = process.getInputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) >= 0) {
                output.write(buf, 0, n);
                if (output.size() > 64_000) {
                    break;
                }
            }
        }
        boolean finished;
        try {
            finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new IOException("postProcess interrupted", e);
        }
        if (!finished) {
            process.destroyForcibly();
            throw new IOException("postProcess timed out after " + timeoutSeconds + "s: "
                    + String.join(" ", cmd));
        }
        int code = process.exitValue();
        if (code != 0) {
            String out = output.toString(StandardCharsets.UTF_8.name()).trim();
            throw new IOException("postProcess exit " + code + ": " + String.join(" ", cmd)
                    + (out.isEmpty() ? "" : " — " + out));
        }
        if (trace != null && output.size() > 0) {
            String out = output.toString(StandardCharsets.UTF_8.name()).trim();
            if (!out.isEmpty()) {
                trace.trace("postProcess output: " + out, 3);
            }
        }
    }

    /** Parse whitespace-separated tokens; empty/blank → disabled. */
    public static List<String> parseCommandLine(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return Collections.emptyList();
        }
        List<String> tokens = new ArrayList<>();
        for (String part : raw.trim().split("\\s+")) {
            if (!part.isEmpty()) {
                tokens.add(part);
            }
        }
        return tokens;
    }
}
