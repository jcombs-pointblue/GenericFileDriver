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
import com.pointblue.idm.genfile.BuildInfo;
import com.pointblue.idm.genfile.config.DriverConfig;
import com.pointblue.idm.genfile.config.PublisherFormat;
import com.pointblue.idm.genfile.util.StatusDocs;

/**
 * Publisher channel skeleton. Poll/claim/decode loop lands in PR2.
 */
public final class PublisherChannel implements PublicationShim {
    private final Trace trace;
    private final DriverConfig config;
    private volatile boolean shutdown;

    public PublisherChannel(DriverConfig config) {
        this.config = config;
        this.trace = new Trace(BuildInfo.TRACE_DRIVER + "\\" + BuildInfo.TRACE_PUBLISHER);
    }

    @Override
    public XmlDocument init(XmlDocument initXML) {
        trace.trace("publisher init format=" + config.publisherFormat(), 1);
        if (config.publisherFormat() == PublisherFormat.DISABLED) {
            trace.trace("publisher channel disabled", 1);
        }
        return StatusDocs.success("Publisher initialized");
    }

    @Override
    public XmlDocument start(XmlCommandProcessor processor) {
        if (config.publisherFormat() == PublisherFormat.DISABLED) {
            trace.trace("publisher start skipped (disabled)", 1);
            return StatusDocs.success("Publisher disabled");
        }
        // PR2: poll loop with stability + copy-claim + decode
        trace.trace("publisher start — core loop not yet implemented (skeleton)", 1);
        while (!shutdown) {
            try {
                Thread.sleep(1000L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return StatusDocs.success("Publisher stopped");
    }

    public void requestShutdown() {
        shutdown = true;
    }
}
