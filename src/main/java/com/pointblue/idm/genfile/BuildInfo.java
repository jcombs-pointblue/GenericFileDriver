/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile;

/** Build/product constants for GenFile 2. */
public final class BuildInfo {
    public static final String PRODUCT_NAME = "Generic File Driver 2";
    public static final String DRIVER_ID = "GENFILE2";
    public static final String TRACE_DRIVER = "GenFile2";
    public static final String TRACE_PUBLISHER = "PT";
    public static final String TRACE_SUBSCRIBER = "ST";
    /** Minimum DirXML activation version reported in identity query. */
    public static final String MIN_ACTIVATION_VERSION = "0";

    private BuildInfo() {
    }
}
