package com.pointblue.idm.genfile.format.csv;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.pointblue.idm.genfile.model.Record;
import com.pointblue.idm.genfile.model.Schema;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class CsvRecordDecoderTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void parsesQuotedAndPlain() throws Exception {
        Path f = tmp.newFile("t.csv").toPath();
        Files.write(f, Arrays.asList("cn,sn,mail", "alice,\"O\"\"Brien\",a@ex.com", "bob,Smith,b@ex.com"));
        Schema schema = new Schema(Arrays.asList("cn", "sn", "mail"));
        try (CsvRecordDecoder dec = new CsvRecordDecoder(',', true, true, true, StandardCharsets.UTF_8)) {
            dec.open(f, schema);
            Record r1 = dec.read();
            assertEquals("alice", r1.getText("cn").get());
            assertEquals("O\"Brien", r1.getText("sn").get());
            Record r2 = dec.read();
            assertEquals("bob", r2.getText("cn").get());
            assertNull(dec.read());
        }
    }

    @Test
    public void parseLineUnit() {
        CsvRecordDecoder dec = new CsvRecordDecoder(',', true, true, true, StandardCharsets.UTF_8);
        List<String> fields = dec.parseLine("a,\"b,c\",d");
        assertEquals(Arrays.asList("a", "b,c", "d"), fields);
    }
}
