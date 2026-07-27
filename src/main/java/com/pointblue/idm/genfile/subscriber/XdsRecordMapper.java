/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.pointblue.idm.genfile.subscriber;

import com.novell.nds.dirxml.driver.xds.ValueType;
import com.novell.nds.dirxml.driver.xds.XDSAddAttrElement;
import com.novell.nds.dirxml.driver.xds.XDSAddElement;
import com.novell.nds.dirxml.driver.xds.XDSAddValueElement;
import com.novell.nds.dirxml.driver.xds.XDSAttrElement;
import com.novell.nds.dirxml.driver.xds.XDSElement;
import com.novell.nds.dirxml.driver.xds.XDSInstanceElement;
import com.novell.nds.dirxml.driver.xds.XDSModifyAttrElement;
import com.novell.nds.dirxml.driver.xds.XDSModifyElement;
import com.novell.nds.dirxml.driver.xds.XDSValueElement;
import com.pointblue.idm.genfile.model.FieldValue;
import com.pointblue.idm.genfile.model.Record;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Maps XDS command fragments into {@link Record}s. */
public final class XdsRecordMapper {
    private XdsRecordMapper() {
    }

    public static Record fromAdd(XDSAddElement add) {
        Record.Builder b = Record.builder();
        List attrs = add.extractAddAttrElements();
        if (attrs != null) {
            for (Object o : attrs) {
                XDSAddAttrElement attr = (XDSAddAttrElement) o;
                putValues(b, attr.getAttrName(), attr.extractValueElements());
            }
        }
        return b.build();
    }

    public static Record fromModify(XDSModifyElement mod) {
        Record.Builder b = Record.builder();
        List attrs = mod.extractModifyAttrElements();
        if (attrs != null) {
            for (Object o : attrs) {
                XDSModifyAttrElement attr = (XDSModifyAttrElement) o;
                List children = attr.childElements();
                if (children == null) {
                    continue;
                }
                for (Object c : children) {
                    if (c instanceof XDSAddValueElement) {
                        XDSAddValueElement addVal = (XDSAddValueElement) c;
                        putValues(b, attr.getAttrName(), addVal.extractValueElements());
                    }
                }
            }
        }
        return b.build();
    }

    public static Record fromInstance(XDSInstanceElement inst) {
        Record.Builder b = Record.builder();
        List attrs = inst.extractAttrElements();
        if (attrs != null) {
            for (Object o : attrs) {
                XDSAttrElement attr = (XDSAttrElement) o;
                putValues(b, attr.getAttrName(), attr.extractValueElements());
            }
        }
        return b.build();
    }

    public static Set<String> presentModifyAttrNames(XDSModifyElement mod) {
        Set<String> names = new HashSet<>();
        List attrs = mod.extractModifyAttrElements();
        if (attrs != null) {
            for (Object o : attrs) {
                XDSModifyAttrElement attr = (XDSModifyAttrElement) o;
                if (attr.getAttrName() != null) {
                    names.add(attr.getAttrName());
                }
            }
        }
        return names;
    }

    public static void merge(Record.Builder into, Record from) {
        for (String key : from.fields().keySet()) {
            into.put(key, from.fields().get(key));
        }
    }

    private static void putValues(Record.Builder b, String name, List valueElements) {
        if (name == null || valueElements == null || valueElements.isEmpty()) {
            b.put(name, FieldValue.empty());
            return;
        }
        XDSValueElement ve = (XDSValueElement) valueElements.get(0);
        try {
            if (ve.getType() != null && ve.getType().equals(ValueType.OCTET)) {
                byte[] bytes = ve.bytes();
                b.put(name, FieldValue.ofBinary(bytes));
                return;
            }
        } catch (Exception ignored) {
            // fall through to text
        }
        String text = ve.extractText();
        b.put(name, text == null ? FieldValue.empty() : FieldValue.ofText(text));
    }
}
