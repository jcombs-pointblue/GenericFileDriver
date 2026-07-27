/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.pointblue.idm.genfile.publisher;

import com.novell.nds.dirxml.driver.PublicationShim;
import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.XmlCommandProcessor;
import com.novell.nds.dirxml.driver.XmlDocument;
import com.novell.nds.dirxml.driver.xds.StatusLevel;
import com.novell.nds.dirxml.driver.xds.XDSHeartbeatDocument;
import com.pointblue.idm.genfile.BuildInfo;
import com.pointblue.idm.genfile.association.TemplateAssociationResolver;
import com.pointblue.idm.genfile.config.DriverConfig;
import com.pointblue.idm.genfile.config.PublisherFormat;
import com.pointblue.idm.genfile.format.csv.CsvRecordDecoder;
import com.pointblue.idm.genfile.format.image.ImageRecordDecoder;
import com.pointblue.idm.genfile.format.json.JsonArrayRecordDecoder;
import com.pointblue.idm.genfile.format.json.JsonlRecordDecoder;
import com.pointblue.idm.genfile.model.Record;
import com.pointblue.idm.genfile.model.Schema;
import com.pointblue.idm.genfile.spi.AssociationResolver;
import com.pointblue.idm.genfile.spi.ClaimStrategy;
import com.pointblue.idm.genfile.spi.ClaimedFile;
import com.pointblue.idm.genfile.spi.FileDiscoverer;
import com.pointblue.idm.genfile.spi.RecordDecoder;
import com.pointblue.idm.genfile.util.StatusDocs;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Publisher channel: discover → stabilize → copy-claim → decode → XDS → archive/quarantine.
 */
public final class PublisherChannel implements PublicationShim {
    private final Trace trace;
    private final DriverConfig config;
    private PublisherSettings settings;
    private volatile boolean shutdown;

    public PublisherChannel(DriverConfig config) {
        this.config = config;
        this.trace = new Trace(BuildInfo.TRACE_DRIVER + "\\" + BuildInfo.TRACE_PUBLISHER);
    }

    @Override
    public XmlDocument init(XmlDocument initXML) {
        try {
            settings = PublisherSettings.fromRaw(
                    config.rawParameters(),
                    config.publisherFormat(),
                    config.objectClass(),
                    config.schemaFields(),
                    config.associationTemplate(),
                    config.sourceDnTemplate());
            if (settings.format() != PublisherFormat.DISABLED) {
                Files.createDirectories(settings.sourceDir());
                Files.createDirectories(settings.workDir());
                if (settings.archiveDir() != null) {
                    Files.createDirectories(settings.archiveDir());
                }
                if (settings.quarantineDir() != null) {
                    Files.createDirectories(settings.quarantineDir());
                }
            }
            trace.trace("publisher init format=" + settings.format()
                    + " source=" + settings.sourceDir()
                    + " work=" + settings.workDir(), 1);
            return StatusDocs.success("Publisher initialized");
        } catch (Exception e) {
            return StatusDocs.fatal("Publisher init failed: " + e.getMessage(), e, initXML);
        }
    }

    @Override
    public XmlDocument start(XmlCommandProcessor processor) {
        if (settings == null || settings.format() == PublisherFormat.DISABLED) {
            trace.trace("publisher start skipped (disabled)", 1);
            return StatusDocs.success("Publisher disabled");
        }
        FileDiscoverer discoverer = new GlobFileDiscoverer(settings.filePattern(), settings.patternIsRegex());
        SizeMtimeStabilityChecker stability = new SizeMtimeStabilityChecker(settings.stabilityPolls());
        ClaimStrategy claimStrategy = new CopyClaimStrategy(
                settings.workDir(), settings.archiveDir(), settings.quarantineDir(), trace);
        AssociationResolver associations =
                new TemplateAssociationResolver(settings.associationTemplate(), settings.sourceDnTemplate());
        CommandFactory commands = new CommandFactory(
                settings.objectClass(),
                settings.commandMode(),
                settings.commandField(),
                settings.deletePattern(),
                settings.sensitiveAttributes(),
                associations,
                trace);
        MetaDataEnricher meta = new MetaDataEnricher(settings.metaData());
        Schema schema = new Schema(settings.schemaFields());

        long pollMs = settings.pollSeconds() * 1000L;
        long heartbeatMs = settings.heartbeatMinutes() <= 0 ? 0L : settings.heartbeatMinutes() * 60_000L;
        long lastPoll = 0L;
        long lastBeat = System.currentTimeMillis();

        trace.trace("publisher loop start", 1);
        while (!shutdown) {
            long now = System.currentTimeMillis();
            try {
                if (now - lastPoll >= pollMs) {
                    lastPoll = now;
                    pollOnce(processor, discoverer, stability, claimStrategy, commands, meta, schema);
                }
                if (heartbeatMs > 0 && now - lastBeat >= heartbeatMs) {
                    lastBeat = now;
                    sendHeartbeat(processor);
                }
                long sleep = Math.min(pollMs, 1000L);
                if (heartbeatMs > 0) {
                    sleep = Math.min(sleep, Math.max(200L, heartbeatMs - (now - lastBeat)));
                }
                sleep = Math.min(sleep, settings.stabilityIntervalMs());
                Thread.sleep(Math.max(100L, sleep));
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                trace.trace("publisher loop error: " + e.getMessage(), 0);
            }
        }
        trace.trace("publisher loop stop", 1);
        return StatusDocs.success("Publisher stopped");
    }

    private void pollOnce(
            XmlCommandProcessor processor,
            FileDiscoverer discoverer,
            SizeMtimeStabilityChecker stability,
            ClaimStrategy claimStrategy,
            CommandFactory commands,
            MetaDataEnricher meta,
            Schema schema)
            throws Exception {
        List<Path> candidates = discoverer.discover(settings.sourceDir());
        if (candidates.isEmpty()) {
            return;
        }
        for (Path source : candidates) {
            if (shutdown) {
                return;
            }
            if (!stability.isStable(source)) {
                trace.trace("not stable yet: " + source.getFileName(), 3);
                continue;
            }
            ClaimedFile claimed = null;
            try {
                claimed = claimStrategy.claim(source);
                processClaimed(processor, claimed, commands, meta, schema);
                claimStrategy.onSuccess(claimed);
                stability.forget(source);
            } catch (Exception e) {
                trace.trace("file failed: " + source + " — " + e.getMessage(), 0);
                if (claimed != null) {
                    try {
                        claimStrategy.onFailure(claimed, e);
                    } catch (Exception qe) {
                        trace.trace("quarantine failed: " + qe.getMessage(), 0);
                    }
                }
                stability.forget(source);
            }
        }
    }

    private void processClaimed(
            XmlCommandProcessor processor,
            ClaimedFile claimed,
            CommandFactory commands,
            MetaDataEnricher meta,
            Schema schema)
            throws Exception {
        try (RecordDecoder decoder = createDecoder()) {
            decoder.open(claimed.workCopy(), schema);
            int recordNumber = 0;
            Record current = decoder.read();
            while (current != null) {
                if (shutdown) {
                    throw new IllegalStateException("Publisher shutdown during file processing");
                }
                Record next = decoder.read();
                boolean last = next == null;
                recordNumber++;
                Record enriched = meta.enrich(current, claimed.source(), claimed.workCopy(), recordNumber, last);
                submitWithRetry(processor, commands, enriched, claimed.source());
                current = next;
            }
            if (recordNumber == 0) {
                trace.trace("no records in " + claimed.workCopy().getFileName(), 2);
            }
        }
    }

    private void submitWithRetry(
            XmlCommandProcessor processor, CommandFactory commands, Record record, Path source)
            throws Exception {
        int attempt = 0;
        while (true) {
            attempt++;
            StatusLevel level = commands.submit(processor, record, source);
            if (level == null || level.equals(StatusLevel.SUCCESS) || level.equals(StatusLevel.WARNING)) {
                return;
            }
            if (level.equals(StatusLevel.RETRY) && attempt <= settings.maxRetries()) {
                trace.trace("RETRY attempt " + attempt + "/" + settings.maxRetries(), 1);
                Thread.sleep(settings.retryBackoffMs());
                continue;
            }
            String fileHint = source == null ? "?" : source.getFileName().toString();
            throw new IllegalStateException(
                    "Publisher record rejected after " + attempt + " attempt(s): status=" + level
                            + " file=" + fileHint
                            + " (maxRetries=" + settings.maxRetries() + ")");
        }
    }

    private RecordDecoder createDecoder() {
        switch (settings.format()) {
            case CSV:
                return new CsvRecordDecoder(
                        settings.csvSeparator(),
                        settings.csvHasHeader(),
                        true,
                        settings.csvSkipEmptyLines(),
                        settings.charset());
            case JSONL:
                return new JsonlRecordDecoder(settings.charset(), true);
            case JSON_ARRAY:
                return new JsonArrayRecordDecoder();
            case IMAGE:
                return new ImageRecordDecoder(settings.imageSettings());
            default:
                throw new IllegalStateException("Unsupported publisher format: " + settings.format());
        }
    }

    private void sendHeartbeat(XmlCommandProcessor processor) {
        try {
            XDSHeartbeatDocument beat = new XDSHeartbeatDocument();
            processor.execute(beat.toXML(), null);
            trace.trace("heartbeat sent", 3);
        } catch (Exception e) {
            trace.trace("heartbeat failed: " + e.getMessage(), 1);
        }
    }

    public void requestShutdown() {
        shutdown = true;
    }

    /** Package-visible for tests. */
    PublisherSettings settings() {
        return settings;
    }

    /** Package-visible for tests: inject settings without XDS init document. */
    void configureForTest(PublisherSettings settings) {
        this.settings = Objects.requireNonNull(settings);
    }

    /**
     * Package-visible for tests: one discover → claim → process cycle (no sleep/heartbeat loop).
     */
    void processOnceForTest(XmlCommandProcessor processor) throws Exception {
        if (settings == null || settings.format() == PublisherFormat.DISABLED) {
            return;
        }
        FileDiscoverer discoverer = new GlobFileDiscoverer(settings.filePattern(), settings.patternIsRegex());
        SizeMtimeStabilityChecker stability = new SizeMtimeStabilityChecker(settings.stabilityPolls());
        ClaimStrategy claimStrategy = new CopyClaimStrategy(
                settings.workDir(), settings.archiveDir(), settings.quarantineDir(), trace);
        AssociationResolver associations =
                new TemplateAssociationResolver(settings.associationTemplate(), settings.sourceDnTemplate());
        CommandFactory commands = new CommandFactory(
                settings.objectClass(),
                settings.commandMode(),
                settings.commandField(),
                settings.deletePattern(),
                settings.sensitiveAttributes(),
                associations,
                trace);
        MetaDataEnricher meta = new MetaDataEnricher(settings.metaData());
        Schema schema = new Schema(settings.schemaFields());
        pollOnce(processor, discoverer, stability, claimStrategy, commands, meta, schema);
    }
}
