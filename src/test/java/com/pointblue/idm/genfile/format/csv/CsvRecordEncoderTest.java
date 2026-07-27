package com.pointblue.idm.genfile.format.csv;

import static org.junit.Assert.assertTrue;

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

public class CsvRecordEncoderTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void writesHeaderAndQuotedFields() throws Exception {
        Path f = tmp.newFile("out.csv").toPath();
        Schema schema = new Schema(Arrays.asList("cn", "sn"));
        try (CsvRecordEncoder enc = new CsvRecordEncoder(',', true, StandardCharsets.UTF_8)) {
            enc.open(f, schema);
            enc.write(Record.builder().putText("cn", "alice").putText("sn", "O\"Brien").build());
            enc.finish();
        }
        List<String> lines = Files.readAllLines(f);
        assertTrue(lines.get(0).contains("cn"));
        assertTrue(lines.get(1).contains("alice"));
        assertTrue(lines.get(1).contains("\"O\"\"Brien\""));
    }
}
