package com.pointblue.idm.genfile.config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PublisherFormatTest {
    @Test
    public void parsesAliases() {
        assertEquals(PublisherFormat.CSV, PublisherFormat.fromAlias("csv").get());
        assertEquals(PublisherFormat.JSONL, PublisherFormat.fromAlias("JSONL").get());
        assertEquals(PublisherFormat.JSON_ARRAY, PublisherFormat.fromAlias("json-array").get());
        assertEquals(PublisherFormat.IMAGE, PublisherFormat.fromAlias("image").get());
        assertEquals(PublisherFormat.DISABLED, PublisherFormat.fromAlias("disabled").get());
    }

    @Test
    public void rejectsUnknown() {
        assertFalse(PublisherFormat.fromAlias("xls").isPresent());
        assertFalse(PublisherFormat.fromAlias("xml").isPresent());
        assertTrue(PublisherFormat.fromAlias("").isEmpty());
    }
}
