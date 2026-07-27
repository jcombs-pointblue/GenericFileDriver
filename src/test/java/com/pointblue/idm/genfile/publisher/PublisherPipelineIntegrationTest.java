package com.pointblue.idm.genfile.publisher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.pointblue.idm.genfile.config.DriverConfig;
import com.pointblue.idm.genfile.config.PublisherFormat;
import com.pointblue.idm.genfile.support.NoopTraceInterface;
import com.pointblue.idm.genfile.support.SuccessCommandProcessor;
import com.novell.nds.dirxml.driver.xds.StatusLevel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * End-to-end publisher cycle with temp dirs and a mock {@link com.novell.nds.dirxml.driver.XmlCommandProcessor}.
 */
public class PublisherPipelineIntegrationTest {
    @BeforeClass
    public static void registerTrace() {
        NoopTraceInterface.register();
    }

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void csvDropArchivesAfterSuccessfulAdd() throws Exception {
        Path source = tmp.newFolder("in").toPath();
        Path work = tmp.newFolder("work").toPath();
        Path archive = tmp.newFolder("archive").toPath();
        Path quarantine = tmp.newFolder("quarantine").toPath();

        Path drop = source.resolve("users.csv");
        Files.write(drop, "cn,sn,mail\nalice,Smith,a@example.com\nbob,Jones,b@example.com\n"
                .getBytes(StandardCharsets.UTF_8));

        PublisherChannel channel = new PublisherChannel(minimalConfig());
        channel.configureForTest(settings(source, work, archive, quarantine, PublisherFormat.CSV, 1));

        SuccessCommandProcessor processor = new SuccessCommandProcessor();
        channel.processOnceForTest(processor);

        assertFalse("source should be archived", Files.exists(drop));
        assertTrue(Files.exists(archive.resolve("users.csv")));
        assertEquals(0, Files.list(quarantine).count());
        // Two data records → two ADD commands
        assertEquals(2, processor.callCount());
    }

    @Test
    public void emptyCsvIsArchivedWithZeroCommands() throws Exception {
        Path source = tmp.newFolder("in").toPath();
        Path work = tmp.newFolder("work").toPath();
        Path archive = tmp.newFolder("archive").toPath();
        Path quarantine = tmp.newFolder("quarantine").toPath();

        Path drop = source.resolve("empty.csv");
        Files.write(drop, "cn,sn,mail\n".getBytes(StandardCharsets.UTF_8));

        PublisherChannel channel = new PublisherChannel(minimalConfig());
        channel.configureForTest(settings(source, work, archive, quarantine, PublisherFormat.CSV, 1));
        SuccessCommandProcessor processor = new SuccessCommandProcessor();
        channel.processOnceForTest(processor);

        assertFalse(Files.exists(drop));
        assertTrue(Files.exists(archive.resolve("empty.csv")));
        assertEquals(0, processor.callCount());
    }

    @Test
    public void malformedJsonlQuarantinesSource() throws Exception {
        Path source = tmp.newFolder("in").toPath();
        Path work = tmp.newFolder("work").toPath();
        Path archive = tmp.newFolder("archive").toPath();
        Path quarantine = tmp.newFolder("quarantine").toPath();

        Path drop = source.resolve("bad.jsonl");
        Files.write(drop, "{not valid json\n".getBytes(StandardCharsets.UTF_8));

        PublisherChannel channel = new PublisherChannel(minimalConfig());
        channel.configureForTest(settings(source, work, archive, quarantine, PublisherFormat.JSONL, 1));
        channel.processOnceForTest(new SuccessCommandProcessor());

        assertFalse(Files.exists(drop));
        assertFalse(Files.exists(archive.resolve("bad.jsonl")));
        assertTrue(Files.exists(quarantine.resolve("bad.jsonl")));
        assertTrue(Files.exists(quarantine.resolve("bad.jsonl.error.txt")));
        String err = new String(Files.readAllBytes(quarantine.resolve("bad.jsonl.error.txt")), StandardCharsets.UTF_8);
        assertTrue(err.contains("failed:"));
    }

    @Test
    public void missingSourceDirYieldsNoWork() throws Exception {
        Path missing = tmp.getRoot().toPath().resolve("does-not-exist");
        Path work = tmp.newFolder("work").toPath();
        Path archive = tmp.newFolder("archive").toPath();
        Path quarantine = tmp.newFolder("quarantine").toPath();

        PublisherChannel channel = new PublisherChannel(minimalConfig());
        channel.configureForTest(settings(missing, work, archive, quarantine, PublisherFormat.CSV, 1));
        SuccessCommandProcessor processor = new SuccessCommandProcessor();
        channel.processOnceForTest(processor);
        assertEquals(0, processor.callCount());
    }

    @Test
    public void engineErrorStatusQuarantines() throws Exception {
        Path source = tmp.newFolder("in").toPath();
        Path work = tmp.newFolder("work").toPath();
        Path archive = tmp.newFolder("archive").toPath();
        Path quarantine = tmp.newFolder("quarantine").toPath();

        Path drop = source.resolve("one.csv");
        Files.write(drop, "cn\nonly\n".getBytes(StandardCharsets.UTF_8));

        PublisherChannel channel = new PublisherChannel(minimalConfig());
        Map<String, String> raw = baseRaw(source, work, archive, quarantine);
        raw.put("pub.maxRetries", "0");
        raw.put("pub.retryBackoffMs", "100");
        PublisherSettings ps = PublisherSettings.fromRaw(
                raw, PublisherFormat.CSV, "User", Arrays.asList("cn"), "${cn}", "");
        channel.configureForTest(ps);

        SuccessCommandProcessor processor = new SuccessCommandProcessor();
        processor.setStatusForCall(n -> StatusLevel.ERROR);
        channel.processOnceForTest(processor);

        assertFalse(Files.exists(drop));
        assertTrue(Files.exists(quarantine.resolve("one.csv")));
        assertTrue(Files.exists(quarantine.resolve("one.csv.error.txt")));
        String err = new String(Files.readAllBytes(quarantine.resolve("one.csv.error.txt")), StandardCharsets.UTF_8);
        assertTrue("error sidecar: " + err, err.toLowerCase().contains("rejected") || err.toLowerCase().contains("error"));
    }

    @Test
    public void concurrentDropsGetUniqueArchiveNames() throws Exception {
        Path source = tmp.newFolder("in").toPath();
        Path work = tmp.newFolder("work").toPath();
        Path archive = tmp.newFolder("archive").toPath();
        Path quarantine = tmp.newFolder("quarantine").toPath();

        // Pre-seed archive with same name so unique() must suffix
        Files.write(archive.resolve("dup.csv"), "old".getBytes(StandardCharsets.UTF_8));
        Path drop = source.resolve("dup.csv");
        Files.write(drop, "cn\nnew\n".getBytes(StandardCharsets.UTF_8));

        PublisherChannel channel = new PublisherChannel(minimalConfig());
        channel.configureForTest(settings(source, work, archive, quarantine, PublisherFormat.CSV, 1));
        channel.processOnceForTest(new SuccessCommandProcessor());

        assertFalse(Files.exists(drop));
        assertTrue(Files.exists(archive.resolve("dup.csv")));
        assertTrue(Files.exists(archive.resolve("dup.csv.1")));
        List<String> archived = Files.list(archive)
                .map(p -> p.getFileName().toString())
                .sorted()
                .collect(Collectors.toList());
        assertTrue(archived.contains("dup.csv.1"));
    }

    @Test
    public void jsonlDropProcessesRecords() throws Exception {
        Path source = tmp.newFolder("in").toPath();
        Path work = tmp.newFolder("work").toPath();
        Path archive = tmp.newFolder("archive").toPath();
        Path quarantine = tmp.newFolder("quarantine").toPath();

        Path drop = source.resolve("users.jsonl");
        Files.write(drop, ("{\"cn\":\"alice\",\"sn\":\"S\"}\n{\"cn\":\"bob\",\"sn\":\"J\"}\n")
                .getBytes(StandardCharsets.UTF_8));

        PublisherChannel channel = new PublisherChannel(minimalConfig());
        channel.configureForTest(settings(source, work, archive, quarantine, PublisherFormat.JSONL, 1));
        SuccessCommandProcessor processor = new SuccessCommandProcessor();
        channel.processOnceForTest(processor);

        assertFalse(Files.exists(drop));
        assertTrue(Files.exists(archive.resolve("users.jsonl")));
        assertEquals(2, processor.callCount());
    }

    private static DriverConfig minimalConfig() {
        return DriverConfig.builder()
                .objectClass("User")
                .schemaFields(Arrays.asList("cn", "sn", "mail"))
                .publisherFormat(PublisherFormat.CSV)
                .build();
    }

    private static PublisherSettings settings(
            Path source, Path work, Path archive, Path quarantine, PublisherFormat format, int stabilityPolls) {
        Map<String, String> raw = baseRaw(source, work, archive, quarantine);
        raw.put("pub.stabilityPolls", Integer.toString(stabilityPolls));
        List<String> schema = format == PublisherFormat.JSONL
                ? Arrays.asList("cn", "sn")
                : Arrays.asList("cn", "sn", "mail");
        return PublisherSettings.fromRaw(raw, format, "User", schema, "${cn}", "");
    }

    private static Map<String, String> baseRaw(Path source, Path work, Path archive, Path quarantine) {
        Map<String, String> raw = new HashMap<>();
        raw.put("pub.sourceDir", source.toString());
        raw.put("pub.workDir", work.toString());
        raw.put("pub.archiveDir", archive.toString());
        raw.put("pub.quarantineDir", quarantine.toString());
        raw.put("pub.filePattern", "*");
        raw.put("pub.stabilityPolls", "1");
        raw.put("pub.pollSeconds", "1");
        raw.put("pub.command", "add");
        raw.put("csv.hasHeader", "true");
        raw.put("association-template", "${cn}");
        return raw;
    }
}
