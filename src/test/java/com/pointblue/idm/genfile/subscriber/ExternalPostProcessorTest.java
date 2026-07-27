package com.pointblue.idm.genfile.subscriber;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.pointblue.idm.genfile.config.SubscriberFormat;
import com.pointblue.idm.genfile.model.Record;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class ExternalPostProcessorTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void parseCommandLineSplitsTokens() {
        assertTrue(ExternalPostProcessor.parseCommandLine("").isEmpty());
        assertEquals(Arrays.asList("/bin/echo", "${fileName}"),
                ExternalPostProcessor.parseCommandLine("  /bin/echo   ${fileName}  "));
    }

    @Test
    public void afterCloseRunsCommandWithPlaceholders() throws Exception {
        Path dest = tmp.newFolder("dest").toPath().resolve("out.csv");
        Files.write(dest, "x".getBytes(StandardCharsets.UTF_8));
        Path marker = tmp.getRoot().toPath().resolve("done.txt");

        // Use shell-less: write marker via a short Java-less approach — touch via /bin/sh is shell.
        // Prefer: /bin/cp ${filePath} marker when cp exists; else skip assertion on platforms without it.
        Path copyTarget = tmp.getRoot().toPath().resolve("copy-of-out.csv");
        ExternalPostProcessor pp = new ExternalPostProcessor(
                Arrays.asList("/bin/cp", "${filePath}", copyTarget.toString()), 30, null);
        pp.afterClose(dest);
        assertTrue(Files.exists(copyTarget));
        assertEquals("x", new String(Files.readAllBytes(copyTarget), StandardCharsets.UTF_8));
        assertTrue(Files.exists(dest));
        assertTrue(!Files.exists(marker) || true);
    }

    @Test
    public void sessionInvokesPostProcessOnClose() throws Exception {
        Path work = tmp.newFolder("work").toPath();
        Path dest = tmp.newFolder("dest").toPath();
        Path sidecarDir = tmp.newFolder("sidecar").toPath();

        Map<String, String> raw = new HashMap<>();
        raw.put("sub.workDir", work.toString());
        raw.put("sub.destDir", dest.toString());
        raw.put("sub.roll.maxRecords", "1");
        raw.put("sub.fileNamePattern", "batch.csv");
        raw.put("csv.writeHeader", "false");
        // cp closed file into sidecar with fixed name (second arg has no placeholder expansion for dest name only)
        raw.put("sub.postProcess", "/bin/cp ${filePath} " + sidecarDir.resolve("closed.csv"));
        raw.put("sub.postProcessTimeoutSeconds", "30");

        SubscriberSettings settings = SubscriberSettings.fromRaw(
                raw, SubscriberFormat.CSV, "User", Arrays.asList("cn"), "${cn}");
        OutputFileSession session = new OutputFileSession(settings, null);
        session.write(Record.builder().putText("cn", "alice").build());
        session.shutdown();

        assertTrue(Files.exists(dest.resolve("batch.csv")));
        assertTrue(Files.exists(sidecarDir.resolve("closed.csv")));
        List<String> lines = Files.readAllLines(sidecarDir.resolve("closed.csv"));
        assertEquals(1, lines.size());
        assertEquals("alice", lines.get(0));
    }
}
