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
import java.nio.file.Path;
import java.util.Optional;

public interface AssociationResolver {
    Optional<String> association(Record record, Path sourceFile);

    Optional<String> sourceDn(Record record, Path sourceFile);
}
