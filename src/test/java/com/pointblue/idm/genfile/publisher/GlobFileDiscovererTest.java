package com.pointblue.idm.genfile.publisher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class GlobFileDiscovererTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void missingDirectoryReturnsEmpty() throws Exception {
        Path missing = tmp.getRoot().toPath().resolve("nope");
        List<Path> found = new GlobFileDiscoverer("*.csv", false).discover(missing);
        assertTrue(found.isEmpty());
    }

    @Test
    public void globAndRegexMatchFileNames() throws Exception {
        Path dir = tmp.newFolder("in").toPath();
        Files.write(dir.resolve("a.csv"), "1".getBytes());
        Files.write(dir.resolve("b.txt"), "2".getBytes());
        Files.write(dir.resolve("c.CSV"), "3".getBytes());

        List<Path> csv = new GlobFileDiscoverer("*.csv", false).discover(dir);
        assertEquals(1, csv.size());
        assertEquals("a.csv", csv.get(0).getFileName().toString());

        List<Path> re = new GlobFileDiscoverer(".*\\.csv", true).discover(dir);
        assertEquals(1, re.size());
    }

    @Test
    public void ignoresSubdirectories() throws Exception {
        Path dir = tmp.newFolder("in").toPath();
        Files.createDirectory(dir.resolve("subdir"));
        Files.write(dir.resolve("ok.csv"), "1".getBytes());
        assertEquals(1, new GlobFileDiscoverer("*", false).discover(dir).size());
    }
}
