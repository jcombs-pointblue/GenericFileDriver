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

public interface RecordEncoder extends Closeable {
    void open(Path path, Schema schema) throws IOException;

    void write(Record record) throws IOException;

    /** Flush and close the file; returns the path that was written. */
    Path finish() throws IOException;
}
