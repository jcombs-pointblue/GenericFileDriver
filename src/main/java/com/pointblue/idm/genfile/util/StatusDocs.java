/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile.util;

import com.novell.nds.dirxml.driver.XmlDocument;
import com.novell.nds.dirxml.driver.xds.StatusLevel;
import com.novell.nds.dirxml.driver.xds.StatusType;
import com.novell.nds.dirxml.driver.xds.XDSResultDocument;
import com.novell.nds.dirxml.driver.xds.util.StatusAttributes;
import com.novell.nds.dirxml.driver.xds.util.XDSUtil;

/** Helpers for XDS status responses. */
public final class StatusDocs {
    private StatusDocs() {
    }

    public static XmlDocument success(String description) {
        XDSResultDocument result = new XDSResultDocument();
        StatusAttributes attrs = StatusAttributes.factory(StatusLevel.SUCCESS, StatusType.DRIVER_STATUS, null);
        XDSUtil.appendStatus(result, attrs, description);
        return result.toXML();
    }

    public static XmlDocument fatal(String description, Exception error, XmlDocument document) {
        XDSResultDocument result = new XDSResultDocument();
        StatusAttributes attrs = StatusAttributes.factory(StatusLevel.FATAL, StatusType.DRIVER_STATUS, null);
        XDSUtil.appendStatus(result, attrs, description, error, error != null, document);
        return result.toXML();
    }

    public static XmlDocument error(String description, Exception error, XmlDocument document) {
        XDSResultDocument result = new XDSResultDocument();
        StatusAttributes attrs = StatusAttributes.factory(StatusLevel.ERROR, StatusType.DRIVER_GENERAL, null);
        XDSUtil.appendStatus(result, attrs, description, error, error != null, document);
        return result.toXML();
    }
}
