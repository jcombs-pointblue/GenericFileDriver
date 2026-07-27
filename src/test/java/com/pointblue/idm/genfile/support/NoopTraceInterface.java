package com.pointblue.idm.genfile.support;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.TraceInterface;
import com.novell.nds.dirxml.driver.XmlDocument;

/** Headless TraceInterface so unit tests can construct {@link Trace} without the engine. */
public final class NoopTraceInterface implements TraceInterface {
    private static volatile boolean registered;

    /** Idempotent registration for the highest priority impl slot. */
    public static synchronized void register() {
        if (registered) {
            return;
        }
        Trace.registerImpl(NoopTraceInterface.class, 0.0d);
        registered = true;
    }

    public NoopTraceInterface() {
    }

    @Override
    public void trace(int level, String message) {
        // no-op
    }

    @Override
    public void trace(int indent, int level, String message) {
        // no-op
    }

    @Override
    public void trace(int level, XmlDocument document) {
        // no-op
    }

    @Override
    public int getLevel() {
        return 0;
    }
}
