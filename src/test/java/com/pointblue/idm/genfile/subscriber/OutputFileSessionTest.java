package com.pointblue.idm.genfile.subscriber;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.pointblue.idm.genfile.config.SubscriberFormat;
import com.pointblue.idm.genfile.model.Record;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class OutputFileSessionTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void rollsAfterMaxRecords() throws Exception {
        Path work = tmp.newFolder("work").toPath();
        Path dest = tmp.newFolder("dest").toPath();
        Map<String, String> raw = new HashMap<>();
        raw.put("sub.workDir", work.toString());
        raw.put("sub.destDir", dest.toString());
        raw.put("sub.roll.maxRecords", "2");
        raw.put("sub.fileNamePattern", "batch-${uuid}.csv");
        raw.put("csv.writeHeader", "true");
        SubscriberSettings settings = SubscriberSettings.fromRaw(
                raw, SubscriberFormat.CSV, "User", Arrays.asList("cn", "sn"), "${cn}");
        OutputFileSession session = new OutputFileSession(settings, null);
        session.write(Record.builder().putText("cn", "a").putText("sn", "1").build());
        session.write(Record.builder().putText("cn", "b").putText("sn", "2").build());
        // max 2 -> closed after second write
        session.write(Record.builder().putText("cn", "c").putText("sn", "3").build());
        session.shutdown();
        List<Path> files = Files.list(dest).sorted().collect(Collectors.toList());
        assertEquals(2, files.size());
        // One file has header+2 rows (first roll); the other header+1 (remainder)
        int totalDataLines = 0;
        for (Path f : files) {
            List<String> lines = Files.readAllLines(f);
            assertTrue(lines.get(0).startsWith("cn"));
            totalDataLines += lines.size() - 1;
        }
        assertEquals(3, totalDataLines);
    }
}
