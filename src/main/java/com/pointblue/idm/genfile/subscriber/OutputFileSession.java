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
import com.pointblue.idm.genfile.config.SubscriberFormat;
import com.pointblue.idm.genfile.format.csv.CsvRecordEncoder;
import com.pointblue.idm.genfile.format.json.JsonArrayRecordEncoder;
import com.pointblue.idm.genfile.format.json.JsonlRecordEncoder;
import com.pointblue.idm.genfile.model.Record;
import com.pointblue.idm.genfile.model.Schema;
import com.pointblue.idm.genfile.naming.FileNameGenerator;
import com.pointblue.idm.genfile.spi.RecordEncoder;
import com.pointblue.idm.genfile.util.PathMoves;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Manages the current open output file, rolling, dest/local copy, and optional post-process. */
public final class OutputFileSession {
    private final SubscriberSettings settings;
    private final Schema schema;
    private final FileNameGenerator names;
    private final RollPolicy roll;
    private final Trace trace;
    private final ExternalPostProcessor postProcessor;

    private RecordEncoder encoder;
    private Path workPath;
    private final Object lock = new Object();

    public OutputFileSession(SubscriberSettings settings, Trace trace) {
        this.settings = settings;
        this.schema = new Schema(settings.schemaFields());
        this.names = new FileNameGenerator(settings.fileNamePattern());
        this.roll = new RollPolicy(settings.maxRecords(), settings.maxAgeSeconds(), settings.idleSeconds());
        this.trace = trace;
        this.postProcessor = new ExternalPostProcessor(
                settings.postProcessCommand(), settings.postProcessTimeoutSeconds(), trace);
    }

    public void write(Record record) throws IOException {
        synchronized (lock) {
            if (roll.shouldRollBeforeWrite()) {
                closeCurrent();
                openNew(record);
            }
            encoder.write(record);
            roll.onRecordWritten();
            // Close immediately after hitting max records (close after Nth write)
            if (settings.maxRecords() > 0 && roll.recordCount() >= settings.maxRecords()) {
                closeCurrent();
            }
        }
    }

    public void closeIfIdleOrAged() throws IOException {
        synchronized (lock) {
            if (roll.shouldCloseForIdle() || roll.shouldCloseForAge()) {
                if (trace != null) {
                    trace.trace("closing output file for idle/age policy", 2);
                }
                closeCurrent();
            }
        }
    }

    public void shutdown() throws IOException {
        synchronized (lock) {
            closeCurrent();
        }
    }

    private void openNew(Record record) throws IOException {
        Files.createDirectories(settings.workDir());
        String name = names.generate(record);
        workPath = settings.workDir().resolve(name);
        encoder = createEncoder();
        encoder.open(workPath, schema);
        roll.onFileOpened();
        if (trace != null) {
            trace.trace("opened output " + workPath, 2);
        }
    }

    private void closeCurrent() throws IOException {
        if (encoder == null) {
            return;
        }
        Path finished = encoder.finish();
        encoder = null;
        roll.onFileClosed();
        Path dest = settings.destDir().resolve(finished.getFileName().toString());
        Files.createDirectories(settings.destDir());
        PathMoves.moveReplace(finished, dest);
        if (settings.localCopyDir() != null) {
            Files.createDirectories(settings.localCopyDir());
            Path copy = settings.localCopyDir().resolve(dest.getFileName().toString());
            Files.copy(dest, copy, StandardCopyOption.REPLACE_EXISTING);
        }
        if (postProcessor.enabled()) {
            postProcessor.afterClose(dest);
        }
        if (trace != null) {
            trace.trace("closed output -> " + dest, 2);
        }
        workPath = null;
    }

    private RecordEncoder createEncoder() {
        switch (settings.format()) {
            case CSV:
                return new CsvRecordEncoder(settings.csvSeparator(), settings.csvWriteHeader(), settings.charset());
            case JSONL:
                return new JsonlRecordEncoder(settings.charset());
            case JSON_ARRAY:
                return new JsonArrayRecordEncoder();
            default:
                throw new IllegalStateException("Unsupported subscriber format: " + settings.format());
        }
    }
}
