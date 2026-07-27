/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile;

import com.novell.nds.dirxml.driver.DriverShim;
import com.novell.nds.dirxml.driver.PublicationShim;
import com.novell.nds.dirxml.driver.SubscriptionShim;
import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.XmlDocument;
import com.novell.nds.dirxml.driver.xds.DataType;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.StatusLevel;
import com.novell.nds.dirxml.driver.xds.StatusType;
import com.novell.nds.dirxml.driver.xds.XDSAttrDefElement;
import com.novell.nds.dirxml.driver.xds.XDSClassDefElement;
import com.novell.nds.dirxml.driver.xds.XDSInitDocument;
import com.novell.nds.dirxml.driver.xds.XDSResultDocument;
import com.novell.nds.dirxml.driver.xds.XDSSchemaDefElement;
import com.novell.nds.dirxml.driver.xds.XDSSchemaResultDocument;
import com.novell.nds.dirxml.driver.xds.util.StatusAttributes;
import com.novell.nds.dirxml.driver.xds.util.XDSUtil;
import com.pointblue.idm.genfile.config.DriverConfig;
import com.pointblue.idm.genfile.publisher.PublisherChannel;
import com.pointblue.idm.genfile.subscriber.SubscriberChannel;
import com.pointblue.idm.genfile.util.StatusDocs;
import java.util.HashMap;
import java.util.Map;

/**
 * GenFile 2 driver entry point (clean break from v1 GenericFileDriverShim).
 *
 * <p>v2.0: CSV / JSON / images; copy-claim publisher; JDK 11 bytecode.
 */
public class GenFileDriverShim implements DriverShim {
    private Trace trace = new Trace(BuildInfo.TRACE_DRIVER);
    private DriverConfig config;
    private PublisherChannel publisher;
    private SubscriberChannel subscriber;
    private String driverRdn = BuildInfo.PRODUCT_NAME;

    @Override
    public XmlDocument init(XmlDocument initXML) {
        try {
            XDSInitDocument init = new XDSInitDocument(initXML);
            if (init.rdn() != null && !init.rdn().isEmpty()) {
                driverRdn = init.rdn();
            }
            trace = new Trace(driverRdn + "\\" + BuildInfo.TRACE_DRIVER);
            trace.trace("init start — " + BuildInfo.PRODUCT_NAME, 1);

            Map<String, Parameter> params = new HashMap<>(DriverConfig.defaultParameterDefs());
            init.parameters(params);
            config = DriverConfig.fromParameters(params);

            publisher = new PublisherChannel(config);
            subscriber = new SubscriberChannel(config);

            // Channel inits (parameter defs expand in later PRs)
            publisher.init(initXML);
            subscriber.init(initXML);

            XDSResultDocument result = new XDSResultDocument();
            StatusAttributes attrs = StatusAttributes.factory(StatusLevel.SUCCESS, StatusType.DRIVER_STATUS, null);
            com.novell.nds.dirxml.driver.xds.XDSStatusElement status =
                    XDSUtil.appendStatus(result, attrs, BuildInfo.PRODUCT_NAME + " initialized");
            if (status != null) {
                status.parametersAppend(params);
            }
            trace.trace("init done objectClass=" + config.objectClass()
                    + " pub=" + config.publisherFormat()
                    + " sub=" + config.subscriberFormat(), 1);
            return result.toXML();
        } catch (Exception e) {
            if (trace != null) {
                trace.trace("init failed: " + e.getMessage(), 0);
            }
            return StatusDocs.fatal("Driver init failed: " + e.getMessage(), e, initXML);
        }
    }

    @Override
    public XmlDocument shutdown(XmlDocument reasonXML) {
        trace.trace("shutdown", 1);
        if (publisher != null) {
            publisher.requestShutdown();
        }
        if (subscriber != null) {
            subscriber.requestShutdown();
        }
        return StatusDocs.success("Driver shutdown");
    }

    @Override
    public SubscriptionShim getSubscriptionShim() {
        return subscriber;
    }

    @Override
    public PublicationShim getPublicationShim() {
        return publisher;
    }

    @Override
    public XmlDocument getSchema(XmlDocument initXML) {
        try {
            if (config == null) {
                XmlDocument initResult = init(initXML);
                // If init failed, surface that document
                // Best-effort: rebuild schema from config if present
                if (config == null) {
                    return initResult;
                }
            }
            XDSSchemaResultDocument result = new XDSSchemaResultDocument();
            XDSSchemaDefElement schemaDef = result.appendSchemaDefElement();
            schemaDef.setApplicationName(BuildInfo.PRODUCT_NAME);
            schemaDef.setHierarchical(true);
            XDSClassDefElement classDef = schemaDef.appendClassDefElement();
            classDef.setClassName(config.objectClass());
            classDef.setContainer(false);
            for (String field : config.schemaFields()) {
                XDSAttrDefElement attr = classDef.appendAttrDefElement();
                attr.setAttrName(field);
                attr.setMultiValued(false);
            }
            StatusAttributes attrs = StatusAttributes.factory(StatusLevel.SUCCESS, StatusType.DRIVER_GENERAL, null);
            XDSUtil.appendStatus(result, attrs, "Schema for " + config.objectClass());
            return result.toXML();
        } catch (Exception e) {
            return StatusDocs.fatal("getSchema failed: " + e.getMessage(), e, initXML);
        }
    }

    public DriverConfig config() {
        return config;
    }
}
