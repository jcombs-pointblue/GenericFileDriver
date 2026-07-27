/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile.subscriber;

/** Decides when the current output file should be closed and a new one started. */
public final class RollPolicy {
    private final int maxRecords;
    private final long maxAgeMs;
    private final long idleMs;

    private int recordCount;
    private long fileOpenedAtMs;
    private long lastWriteAtMs;
    private boolean open;

    public RollPolicy(int maxRecords, int maxAgeSeconds, int idleSeconds) {
        this.maxRecords = Math.max(0, maxRecords);
        this.maxAgeMs = Math.max(0, maxAgeSeconds) * 1000L;
        this.idleMs = Math.max(0, idleSeconds) * 1000L;
    }

    public synchronized void onFileOpened() {
        open = true;
        recordCount = 0;
        long now = System.currentTimeMillis();
        fileOpenedAtMs = now;
        lastWriteAtMs = now;
    }

    public synchronized void onRecordWritten() {
        recordCount++;
        lastWriteAtMs = System.currentTimeMillis();
    }

    public synchronized void onFileClosed() {
        open = false;
        recordCount = 0;
    }

    public synchronized boolean isOpen() {
        return open;
    }

    public synchronized int recordCount() {
        return recordCount;
    }

    /** True if a new file should be started before writing the next record. */
    public synchronized boolean shouldRollBeforeWrite() {
        if (!open) {
            return true;
        }
        if (maxRecords > 0 && recordCount >= maxRecords) {
            return true;
        }
        long now = System.currentTimeMillis();
        if (maxAgeMs > 0 && now - fileOpenedAtMs >= maxAgeMs) {
            return true;
        }
        return false;
    }

    /** True if idle timeout expired and an open file should be closed. */
    public synchronized boolean shouldCloseForIdle() {
        if (!open || idleMs <= 0 || recordCount == 0) {
            return false;
        }
        return System.currentTimeMillis() - lastWriteAtMs >= idleMs;
    }

    /** True if max age expired and an open file should be closed. */
    public synchronized boolean shouldCloseForAge() {
        if (!open || maxAgeMs <= 0 || recordCount == 0) {
            return false;
        }
        return System.currentTimeMillis() - fileOpenedAtMs >= maxAgeMs;
    }
}
