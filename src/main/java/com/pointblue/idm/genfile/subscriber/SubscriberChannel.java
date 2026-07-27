/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile.subscriber;

import com.novell.nds.dirxml.driver.SubscriptionShim;
import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.XmlDocument;
import com.novell.nds.dirxml.driver.XmlQueryProcessor;
import com.pointblue.idm.genfile.BuildInfo;
import com.pointblue.idm.genfile.config.DriverConfig;
import com.pointblue.idm.genfile.config.SubscriberFormat;
import com.pointblue.idm.genfile.util.StatusDocs;

/**
 * Subscriber channel skeleton. Execute/roll/encode lands in PR3.
 */
public final class SubscriberChannel implements SubscriptionShim {
    private final Trace trace;
    private final DriverConfig config;

    public SubscriberChannel(DriverConfig config) {
        this.config = config;
        this.trace = new Trace(BuildInfo.TRACE_DRIVER + "\\" + BuildInfo.TRACE_SUBSCRIBER);
    }

    @Override
    public XmlDocument init(XmlDocument initXML) {
        trace.trace("subscriber init format=" + config.subscriberFormat(), 1);
        if (config.subscriberFormat() == SubscriberFormat.DISABLED) {
            trace.trace("subscriber channel disabled", 1);
        }
        return StatusDocs.success("Subscriber initialized");
    }

    @Override
    public XmlDocument execute(XmlDocument commandXML, XmlQueryProcessor queryProcessor) {
        if (config.subscriberFormat() == SubscriberFormat.DISABLED) {
            return StatusDocs.error("Subscriber channel is disabled", null, commandXML);
        }
        // PR3: dispatch add/modify/instance
        trace.trace("subscriber execute — not yet implemented (skeleton)", 1);
        return StatusDocs.error("Subscriber execute not implemented in skeleton build", null, commandXML);
    }

    public void requestShutdown() {
        // PR3: close open files
    }
}
