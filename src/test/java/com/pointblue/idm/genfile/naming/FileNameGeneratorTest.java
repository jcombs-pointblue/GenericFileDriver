package com.pointblue.idm.genfile.naming;

import static org.junit.Assert.assertTrue;

import com.pointblue.idm.genfile.model.Record;
import org.junit.Test;

public class FileNameGeneratorTest {
    @Test
    public void substitutesFieldAndUuid() {
        FileNameGenerator g = new FileNameGenerator("${field.cn}-${uuid}.csv");
        String name = g.generate(Record.builder().putText("cn", "alice").build());
        assertTrue(name.startsWith("alice-"));
        assertTrue(name.endsWith(".csv"));
        assertTrue(name.length() > "alice-.csv".length());
    }
}
