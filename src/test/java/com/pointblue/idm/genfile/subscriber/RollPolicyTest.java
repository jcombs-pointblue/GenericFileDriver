package com.pointblue.idm.genfile.subscriber;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RollPolicyTest {
    @Test
    public void rollsAtMaxRecords() {
        RollPolicy p = new RollPolicy(2, 0, 0);
        assertTrue(p.shouldRollBeforeWrite());
        p.onFileOpened();
        assertFalse(p.shouldRollBeforeWrite());
        p.onRecordWritten();
        assertFalse(p.shouldRollBeforeWrite());
        p.onRecordWritten();
        assertTrue(p.shouldRollBeforeWrite());
    }
}
