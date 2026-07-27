/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile.spi;

import com.pointblue.idm.genfile.model.Record;
import com.pointblue.idm.genfile.model.Schema;
import java.io.Closeable;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Iterator;

public interface RecordDecoder extends Closeable {
    void open(Path path, Schema schema) throws IOException;

    /** Returns null when no more records. */
    Record read() throws IOException;

    @Override
    void close() throws IOException;
}
