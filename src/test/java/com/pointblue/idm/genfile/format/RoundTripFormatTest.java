package com.pointblue.idm.genfile.format;

import static org.junit.Assert.assertEquals;

import com.pointblue.idm.genfile.format.csv.CsvRecordDecoder;
import com.pointblue.idm.genfile.format.csv.CsvRecordEncoder;
import com.pointblue.idm.genfile.format.json.JsonlRecordDecoder;
import com.pointblue.idm.genfile.format.json.JsonlRecordEncoder;
import com.pointblue.idm.genfile.model.Record;
import com.pointblue.idm.genfile.model.Schema;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Encode then decode preserves field text for CSV and JSONL. */
public class RoundTripFormatTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void csvRoundTrip() throws Exception {
        Schema schema = new Schema(Arrays.asList("cn", "sn", "mail"));
        Path file = tmp.newFile("rt.csv").toPath();
        List<Record> in = Arrays.asList(
                Record.builder().putText("cn", "alice").putText("sn", "S").putText("mail", "a@x").build(),
                Record.builder().putText("cn", "bob").putText("sn", "J, Jr").putText("mail", "").build());

        try (CsvRecordEncoder enc = new CsvRecordEncoder(',', true, StandardCharsets.UTF_8)) {
            enc.open(file, schema);
            for (Record r : in) {
                enc.write(r);
            }
            enc.finish();
        }

        List<Record> out = new ArrayList<>();
        try (CsvRecordDecoder dec = new CsvRecordDecoder(',', true, true, true, StandardCharsets.UTF_8)) {
            dec.open(file, schema);
            Record r;
            while ((r = dec.read()) != null) {
                out.add(r);
            }
        }
        assertEquals(2, out.size());
        assertEquals("alice", out.get(0).getText("cn").orElse(""));
        assertEquals("J, Jr", out.get(1).getText("sn").orElse(""));
    }

    @Test
    public void jsonlRoundTrip() throws Exception {
        Schema schema = new Schema(Arrays.asList("cn", "sn"));
        Path file = tmp.newFile("rt.jsonl").toPath();
        try (JsonlRecordEncoder enc = new JsonlRecordEncoder(StandardCharsets.UTF_8)) {
            enc.open(file, schema);
            enc.write(Record.builder().putText("cn", "a").putText("sn", "b").build());
            enc.finish();
        }
        try (JsonlRecordDecoder dec = new JsonlRecordDecoder(StandardCharsets.UTF_8, true)) {
            dec.open(file, schema);
            Record r = dec.read();
            assertEquals("a", r.getText("cn").orElse(""));
            assertEquals("b", r.getText("sn").orElse(""));
        }
    }
}
