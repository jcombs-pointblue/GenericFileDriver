package com.pointblue.idm.genfile.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RecordTest {
    @Test
    public void storesTextAndBinary() {
        Record r = Record.builder()
                .putText("cn", "alice")
                .putBinary("photo", new byte[] {1, 2, 3})
                .build();
        assertEquals("alice", r.getText("cn").get());
        assertTrue(r.get("photo").get().isBinary());
        assertEquals(3, r.get("photo").get().asBinary().length);
    }
}
