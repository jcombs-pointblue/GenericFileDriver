/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile.model;

import java.util.Arrays;
import java.util.Objects;

/** Single field value: string, binary, or null. */
public final class FieldValue {
    private final String text;
    private final byte[] binary;

    private FieldValue(String text, byte[] binary) {
        this.text = text;
        this.binary = binary;
    }

    public static FieldValue ofText(String text) {
        return new FieldValue(text, null);
    }

    public static FieldValue ofBinary(byte[] data) {
        return new FieldValue(null, data == null ? null : Arrays.copyOf(data, data.length));
    }

    public static FieldValue empty() {
        return new FieldValue(null, null);
    }

    public boolean isBinary() {
        return binary != null;
    }

    public boolean isNull() {
        return text == null && binary == null;
    }

    public String asText() {
        return text;
    }

    public byte[] asBinary() {
        return binary == null ? null : Arrays.copyOf(binary, binary.length);
    }

    @Override
    public String toString() {
        if (binary != null) {
            return "FieldValue{binary,len=" + binary.length + "}";
        }
        return "FieldValue{text=" + text + "}";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof FieldValue)) {
            return false;
        }
        FieldValue that = (FieldValue) o;
        return Objects.equals(text, that.text) && Arrays.equals(binary, that.binary);
    }

    @Override
    public int hashCode() {
        int result = Objects.hash(text);
        result = 31 * result + Arrays.hashCode(binary);
        return result;
    }
}
