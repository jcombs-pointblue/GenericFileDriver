/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.pointblue.idm.genfile.subscriber;

import com.novell.nds.dirxml.driver.XmlDocument;
import com.novell.nds.dirxml.driver.XmlQueryProcessor;
import com.novell.nds.dirxml.driver.xds.QueryScope;
import com.novell.nds.dirxml.driver.xds.XDSInstanceElement;
import com.novell.nds.dirxml.driver.xds.XDSQueryDocument;
import com.novell.nds.dirxml.driver.xds.XDSQueryElement;
import com.novell.nds.dirxml.driver.xds.XDSQueryResultDocument;
import com.novell.nds.dirxml.driver.xds.XDSReadAttrElement;
import com.pointblue.idm.genfile.model.Record;
import java.util.List;
import java.util.Set;

/** Queries the vault for missing schema attributes on modify. */
public final class QueryBack {
    private QueryBack() {
    }

    public static Record fetchMissing(
            XmlQueryProcessor queryProcessor,
            String objectClass,
            String srcDn,
            Set<String> presentAttrs,
            List<String> schemaFields)
            throws Exception {
        if (queryProcessor == null || srcDn == null || srcDn.isEmpty() || schemaFields == null) {
            return Record.builder().build();
        }
        XDSQueryDocument q = new XDSQueryDocument();
        XDSQueryElement qe = q.appendQueryElement();
        qe.setClassName(objectClass);
        qe.setDestDN(srcDn);
        qe.setScope(QueryScope.ENTRY);
        boolean any = false;
        for (String field : schemaFields) {
            if (presentAttrs != null && presentAttrs.contains(field)) {
                continue;
            }
            XDSReadAttrElement ra = qe.appendReadAttrElement();
            ra.setAttrName(field);
            any = true;
        }
        if (!any) {
            return Record.builder().build();
        }
        XmlDocument resp = queryProcessor.query(q.toXML());
        XDSQueryResultDocument result = new XDSQueryResultDocument(resp);
        List instances = result.extractInstanceElements();
        if (instances == null || instances.isEmpty()) {
            return Record.builder().build();
        }
        return XdsRecordMapper.fromInstance((XDSInstanceElement) instances.get(0));
    }
}
