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
import com.novell.nds.dirxml.driver.xds.CommandElement;
import com.novell.nds.dirxml.driver.xds.NonXDSElement;
import com.novell.nds.dirxml.driver.xds.StatusLevel;
import com.novell.nds.dirxml.driver.xds.StatusType;
import com.novell.nds.dirxml.driver.xds.XDSAddAssociationElement;
import com.novell.nds.dirxml.driver.xds.XDSAddElement;
import com.novell.nds.dirxml.driver.xds.XDSCommandDocument;
import com.novell.nds.dirxml.driver.xds.XDSCommandResultDocument;
import com.novell.nds.dirxml.driver.xds.XDSElement;
import com.novell.nds.dirxml.driver.xds.XDSInstanceElement;
import com.novell.nds.dirxml.driver.xds.XDSModifyElement;
import com.novell.nds.dirxml.driver.xds.XDSQueryElement;
import com.novell.nds.dirxml.driver.xds.util.StatusAttributes;
import com.novell.nds.dirxml.driver.xds.util.XDSUtil;
import com.pointblue.idm.genfile.BuildInfo;
import com.pointblue.idm.genfile.association.TemplateAssociationResolver;
import com.pointblue.idm.genfile.config.DriverConfig;
import com.pointblue.idm.genfile.config.SubscriberFormat;
import com.pointblue.idm.genfile.model.Record;
import com.pointblue.idm.genfile.spi.AssociationResolver;
import com.pointblue.idm.genfile.util.StatusDocs;
import java.nio.file.Files;
import java.util.List;
import java.util.Set;

/**
 * Subscriber channel: add/modify/instance → query-back → encode to rolled files.
 */
public final class SubscriberChannel implements SubscriptionShim {
    private final Trace trace;
    private final DriverConfig config;
    private SubscriberSettings settings;
    private OutputFileSession session;
    private AssociationResolver associations;
    private final Object idleMonitor = new Object();
    private Thread idleThread;
    private volatile boolean shutdown;

    public SubscriberChannel(DriverConfig config) {
        this.config = config;
        this.trace = new Trace(BuildInfo.TRACE_DRIVER + "\\" + BuildInfo.TRACE_SUBSCRIBER);
    }

    @Override
    public XmlDocument init(XmlDocument initXML) {
        try {
            settings = SubscriberSettings.fromRaw(
                    config.rawParameters(),
                    config.subscriberFormat(),
                    config.objectClass(),
                    config.schemaFields(),
                    config.associationTemplate());
            if (settings.format() != SubscriberFormat.DISABLED) {
                Files.createDirectories(settings.workDir());
                Files.createDirectories(settings.destDir());
                if (settings.localCopyDir() != null) {
                    Files.createDirectories(settings.localCopyDir());
                }
                session = new OutputFileSession(settings, trace);
                associations = new TemplateAssociationResolver(settings.associationTemplate(), "");
                startIdleMonitor();
            }
            trace.trace("subscriber init format=" + settings.format()
                    + " dest=" + settings.destDir(), 1);
            return StatusDocs.success("Subscriber initialized");
        } catch (Exception e) {
            return StatusDocs.fatal("Subscriber init failed: " + e.getMessage(), e, initXML);
        }
    }

    @Override
    public XmlDocument execute(XmlDocument commandXML, XmlQueryProcessor queryProcessor) {
        if (settings == null || settings.format() == SubscriberFormat.DISABLED) {
            return StatusDocs.error("Subscriber channel is disabled", null, commandXML);
        }
        XDSCommandResultDocument result = new XDSCommandResultDocument();
        try {
            XDSCommandDocument commands = new XDSCommandDocument(commandXML);
            if (commands.containsIdentityQuery()) {
                appendDriverIdentity(result);
                StatusAttributes attrs =
                        StatusAttributes.factory(StatusLevel.SUCCESS, StatusType.DRIVER_GENERAL, null);
                XDSUtil.appendStatus(result, attrs, "identity");
                return result.toXML();
            }
            List children = commands.childElements();
            if (children != null) {
                for (Object o : children) {
                    if (!(o instanceof CommandElement)) {
                        continue;
                    }
                    CommandElement cmd = (CommandElement) o;
                    if (!isTargetClass(cmd)) {
                        continue;
                    }
                    if (cmd instanceof XDSAddElement) {
                        handleAdd((XDSAddElement) cmd, result);
                    } else if (cmd instanceof XDSModifyElement) {
                        handleModify((XDSModifyElement) cmd, result, queryProcessor);
                    } else if (cmd instanceof XDSQueryElement) {
                        handleQuery((XDSQueryElement) cmd, result);
                    } else if (cmd instanceof NonXDSElement
                            && "instance".equalsIgnoreCase(((XDSElement) cmd).tagName())) {
                        handleInstanceCommand((NonXDSElement) cmd, result);
                    } else if (cmd instanceof XDSInstanceElement) {
                        handleInstance((XDSInstanceElement) cmd, result);
                    }
                }
            }
            StatusAttributes attrs =
                    StatusAttributes.factory(StatusLevel.SUCCESS, StatusType.DRIVER_GENERAL, null);
            XDSUtil.appendStatus(result, attrs, "ok");
            return result.toXML();
        } catch (Exception e) {
            trace.trace("subscriber execute error: " + e.getMessage(), 0);
            return StatusDocs.error("Subscriber execute failed: " + e.getMessage(), e, commandXML);
        }
    }

    private boolean isTargetClass(CommandElement cmd) {
        String cn = cmd.getClassName();
        return cn == null || cn.isEmpty() || settings.objectClass().equals(cn)
                || "__driver_identification_class__".equals(cn);
    }

    private void handleAdd(XDSAddElement add, XDSCommandResultDocument result) throws Exception {
        Record record = XdsRecordMapper.fromAdd(add);
        session.write(record);
        associations.association(record, null).ifPresent(ass -> {
            XDSAddAssociationElement ae = result.appendAddAssociationElement();
            ae.appendText(ass);
            if (add.getSrcDN() != null) {
                ae.setDestDN(add.getSrcDN());
            }
            if (add.getEventID() != null) {
                ae.setEventID(add.getEventID());
            }
        });
    }

    private void handleModify(XDSModifyElement mod, XDSCommandResultDocument result, XmlQueryProcessor qp)
            throws Exception {
        Record partial = XdsRecordMapper.fromModify(mod);
        Set<String> present = XdsRecordMapper.presentModifyAttrNames(mod);
        Record missing = QueryBack.fetchMissing(
                qp, settings.objectClass(), mod.getSrcDN(), present, settings.schemaFields());
        Record.Builder merged = Record.builder();
        XdsRecordMapper.merge(merged, missing);
        XdsRecordMapper.merge(merged, partial);
        session.write(merged.build());
    }

    private void handleInstance(XDSInstanceElement inst, XDSCommandResultDocument result) throws Exception {
        Record record = XdsRecordMapper.fromInstance(inst);
        session.write(record);
    }

    private void handleInstanceCommand(NonXDSElement el, XDSCommandResultDocument result) throws Exception {
        // Best-effort: if engine typed it as NonXDSElement, try child attr extraction via XDSInstanceElement cast path
        // Many engines still deliver instance as typed element; this branch is a fallback no-op write of empty schema keys.
        Record.Builder b = Record.builder();
        for (String field : settings.schemaFields()) {
            b.putText(field, "");
        }
        session.write(b.build());
        if (trace != null) {
            trace.trace("instance NonXDSElement received; wrote empty schema placeholder", 2);
        }
    }

    private void handleQuery(XDSQueryElement query, XDSCommandResultDocument result) {
        String ass = query.extractAssociationText();
        if (ass == null || ass.isEmpty()) {
            return;
        }
        // Empty instance supports merge/sync filter rules (v1 behavior).
        XDSInstanceElement inst = result.appendInstanceElement();
        if (query.getEventID() != null) {
            inst.setEventID(query.getEventID());
        }
        if (query.getClassName() != null) {
            inst.setClassName(query.getClassName());
        } else {
            inst.setClassName(settings.objectClass());
        }
        inst.appendAssociationElement(ass);
    }

    private void appendDriverIdentity(XDSCommandResultDocument result) {
        String xml = "<instance class-name=\"__driver_identification_class__\">"
                + "<attr attr-name=\"driver-id\"><value type=\"string\">"
                + BuildInfo.DRIVER_ID
                + "</value></attr>"
                + "<attr attr-name=\"driver-version\"><value type=\"string\">2.0</value></attr>"
                + "<attr attr-name=\"min-activation-version\"><value type=\"string\">"
                + BuildInfo.MIN_ACTIVATION_VERSION
                + "</value></attr></instance>";
        try {
            XDSUtil.appendXML(result.domIOElement(), xml);
        } catch (Exception e) {
            if (trace != null) {
                trace.trace("identity append failed: " + e.getMessage(), 1);
            }
        }
    }

    private void startIdleMonitor() {
        if (settings.idleSeconds() <= 0) {
            return;
        }
        idleThread = new Thread(() -> {
            while (!shutdown) {
                try {
                    Thread.sleep(Math.min(1000L, settings.idleSeconds() * 1000L));
                    if (session != null) {
                        session.closeIfIdleOrAged();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                } catch (Exception e) {
                    if (trace != null) {
                        trace.trace("idle close error: " + e.getMessage(), 1);
                    }
                }
            }
        }, "genfile2-sub-idle");
        idleThread.setDaemon(true);
        idleThread.start();
    }

    public void requestShutdown() {
        shutdown = true;
        if (idleThread != null) {
            idleThread.interrupt();
        }
        if (session != null) {
            try {
                session.shutdown();
            } catch (Exception e) {
                if (trace != null) {
                    trace.trace("subscriber shutdown error: " + e.getMessage(), 0);
                }
            }
        }
    }
}
