package com.pointblue.idm.genfile.format.json;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.pointblue.idm.genfile.model.Record;
import com.pointblue.idm.genfile.model.Schema;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class JsonlRecordDecoderTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void readsObjects() throws Exception {
        Path f = tmp.newFile("t.jsonl").toPath();
        Files.write(f, Arrays.asList(
                "{\"cn\":\"alice\",\"mail\":\"a@ex.com\"}",
                "{\"cn\":\"bob\",\"mail\":\"b@ex.com\"}"));
        Schema schema = new Schema(Arrays.asList("cn", "mail"));
        try (JsonlRecordDecoder dec = new JsonlRecordDecoder(StandardCharsets.UTF_8, true)) {
            dec.open(f, schema);
            assertEquals("alice", dec.read().getText("cn").get());
            assertEquals("bob", dec.read().getText("cn").get());
            assertNull(dec.read());
        }
    }
}
