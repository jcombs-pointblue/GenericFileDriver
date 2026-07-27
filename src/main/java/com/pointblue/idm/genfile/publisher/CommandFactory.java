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
import com.novell.nds.dirxml.driver.XmlCommandProcessor;
import com.novell.nds.dirxml.driver.XmlDocument;
import com.novell.nds.dirxml.driver.xds.StatusLevel;
import com.novell.nds.dirxml.driver.xds.ValueType;
import com.novell.nds.dirxml.driver.xds.XDSAddAttrElement;
import com.novell.nds.dirxml.driver.xds.XDSAddElement;
import com.novell.nds.dirxml.driver.xds.XDSAddValueElement;
import com.novell.nds.dirxml.driver.xds.XDSCommandDocument;
import com.novell.nds.dirxml.driver.xds.XDSCommandResultDocument;
import com.novell.nds.dirxml.driver.xds.XDSDeleteElement;
import com.novell.nds.dirxml.driver.xds.XDSInstanceElement;
import com.novell.nds.dirxml.driver.xds.XDSModifyAttrElement;
import com.novell.nds.dirxml.driver.xds.XDSModifyElement;
import com.novell.nds.dirxml.driver.xds.XDSQueryDocument;
import com.novell.nds.dirxml.driver.xds.XDSQueryElement;
import com.novell.nds.dirxml.driver.xds.XDSQueryResultDocument;
import com.novell.nds.dirxml.driver.xds.XDSValueElement;
import com.pointblue.idm.genfile.model.FieldValue;
import com.pointblue.idm.genfile.model.Record;
import com.pointblue.idm.genfile.spi.AssociationResolver;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

/** Builds and submits publisher XDS commands for a record. */
public final class CommandFactory {
    private final String objectClass;
    private final CommandMode mode;
    private final String commandField;
    private final Pattern deletePattern;
    private final Set<String> sensitive;
    private final AssociationResolver associations;
    private final Trace trace;
    private final AtomicLong eventId = new AtomicLong(0);

    public CommandFactory(
            String objectClass,
            CommandMode mode,
            String commandField,
            Pattern deletePattern,
            Set<String> sensitive,
            AssociationResolver associations,
            Trace trace) {
        this.objectClass = objectClass;
        this.mode = mode;
        this.commandField = commandField == null ? "" : commandField;
        this.deletePattern = deletePattern;
        this.sensitive = sensitive;
        this.associations = associations;
        this.trace = trace;
    }

    public StatusLevel submit(XmlCommandProcessor processor, Record record, Path sourceFile) throws Exception {
        Optional<String> association = associations.association(record, sourceFile);
        Optional<String> srcDn = associations.sourceDn(record, sourceFile);
        CommandMode effective = resolveMode(processor, record, association);

        String destDn = null;
        if (effective == CommandMode.MODIFY && association.isPresent()) {
            destDn = lookupDestDn(processor, association.get()).orElse(null);
        }

        XDSCommandDocument command = new XDSCommandDocument();
        switch (effective) {
            case DELETE:
                appendDelete(command, association);
                break;
            case MODIFY:
                appendModify(command, record, association, destDn, srcDn);
                break;
            case ADD:
            default:
                appendAdd(command, record, association, srcDn);
                break;
        }

        int attempts = 0;
        StatusLevel level = StatusLevel.SUCCESS;
        // Caller handles multi-retry with backoff; single execute here returns level including RETRY.
        XmlDocument responseXml = processor.execute(command.toXML(), null);
        XDSCommandResultDocument response = new XDSCommandResultDocument(responseXml);
        level = response.mostSevereStatusLevel("");
        if (level == null) {
            level = StatusLevel.SUCCESS;
        }
        if (trace != null) {
            trace.trace("command " + effective + " status=" + level + " event attempts=" + attempts, 2);
        }
        return level;
    }

    private CommandMode resolveMode(XmlCommandProcessor processor, Record record, Optional<String> association)
            throws Exception {
        CommandMode m = mode;
        if (m == CommandMode.DYNAMIC_INPUT) {
            Optional<String> v = record.getText(commandField);
            if (v.isPresent() && deletePattern != null && deletePattern.matcher(v.get()).matches()) {
                return CommandMode.DELETE;
            }
            m = CommandMode.DYNAMIC;
        }
        if (m == CommandMode.DYNAMIC) {
            if (!association.isPresent()) {
                return CommandMode.ADD;
            }
            Optional<String> dest = lookupDestDn(processor, association.get());
            return dest.isPresent() ? CommandMode.MODIFY : CommandMode.ADD;
        }
        return m;
    }

    private Optional<String> lookupDestDn(XmlCommandProcessor processor, String association) throws Exception {
        XDSQueryDocument q = new XDSQueryDocument();
        XDSQueryElement qe = q.appendQueryElement();
        qe.setClassName(objectClass);
        qe.appendAssociationElement(association);
        XmlDocument resp = processor.execute(q.toXML(), null);
        XDSQueryResultDocument result = new XDSQueryResultDocument(resp);
        List instances = result.extractInstanceElements();
        if (instances != null && instances.size() == 1) {
            XDSInstanceElement inst = (XDSInstanceElement) instances.get(0);
            String dn = inst.getSrcDN();
            return dn == null || dn.isEmpty() ? Optional.empty() : Optional.of(dn);
        }
        return Optional.empty();
    }

    private void appendAdd(
            XDSCommandDocument command, Record record, Optional<String> association, Optional<String> srcDn) {
        XDSAddElement add = command.appendAddElement();
        add.setClassName(objectClass);
        add.setEventID(nextEventId());
        association.ifPresent(add::appendAssociationElement);
        srcDn.ifPresent(add::setSrcDN);
        for (Map.Entry<String, FieldValue> e : record.fields().entrySet()) {
            appendAddAttr(add, e.getKey(), e.getValue());
        }
    }

    private void appendModify(
            XDSCommandDocument command,
            Record record,
            Optional<String> association,
            String destDn,
            Optional<String> srcDn) {
        XDSModifyElement mod = command.appendModifyElement();
        mod.setClassName(objectClass);
        mod.setEventID(nextEventId());
        association.ifPresent(mod::appendAssociationElement);
        if (destDn != null && !destDn.isEmpty()) {
            mod.setDestDN(destDn);
        }
        srcDn.ifPresent(mod::setSrcDN);
        for (Map.Entry<String, FieldValue> e : record.fields().entrySet()) {
            appendModifyAttr(mod, e.getKey(), e.getValue());
        }
    }

    private void appendDelete(XDSCommandDocument command, Optional<String> association) {
        XDSDeleteElement del = command.appendDeleteElement();
        del.setClassName(objectClass);
        del.setEventID(nextEventId());
        association.ifPresent(del::appendAssociationElement);
    }

    private void appendAddAttr(XDSAddElement add, String name, FieldValue value) {
        if (value == null || value.isNull()) {
            return;
        }
        XDSAddAttrElement attr = add.appendAddAttrElement();
        attr.setAttrName(name);
        XDSValueElement ve = appendValue(attr, value);
        markSensitive(ve, name);
    }

    private void appendModifyAttr(XDSModifyElement mod, String name, FieldValue value) {
        if (value == null || value.isNull()) {
            return;
        }
        XDSModifyAttrElement attr = mod.appendModifyAttrElement();
        attr.setAttrName(name);
        attr.appendRemoveAllValuesElement();
        XDSAddValueElement addVal = attr.appendAddValueElement();
        XDSValueElement ve;
        if (value.isBinary()) {
            ve = addVal.appendValueElement();
            ve.setType(ValueType.OCTET);
            ve.appendBytes(value.asBinary());
        } else {
            ve = addVal.appendValueElement(value.asText() == null ? "" : value.asText());
        }
        markSensitive(ve, name);
    }

    private XDSValueElement appendValue(XDSAddAttrElement attr, FieldValue value) {
        if (value.isBinary()) {
            XDSValueElement ve = attr.appendValueElement();
            ve.setType(ValueType.OCTET);
            ve.appendBytes(value.asBinary());
            return ve;
        }
        String text = value.asText() == null ? "" : value.asText();
        // If caller stored base64 in text for binary attrs, keep as string; policies map as needed.
        return attr.appendValueElement(text);
    }

    private void markSensitive(XDSValueElement ve, String name) {
        if (ve != null && sensitive != null && sensitive.contains(name)) {
            ve.attributeValueSet("is-sensitive", "true");
        }
    }

    private String nextEventId() {
        return "genfile2-pub-" + eventId.incrementAndGet();
    }
}
