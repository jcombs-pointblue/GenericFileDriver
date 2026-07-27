package com.pointblue.idm.genfile.publisher;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.pointblue.idm.genfile.spi.ClaimedFile;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class StabilityAndClaimTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void stabilityRequiresTwoObservations() throws Exception {
        Path f = tmp.newFile("a.csv").toPath();
        Files.write(f, "x".getBytes());
        SizeMtimeStabilityChecker checker = new SizeMtimeStabilityChecker(2);
        assertFalse(checker.isStable(f));
        assertTrue(checker.isStable(f));
    }

    @Test
    public void claimCopiesAndArchivesOnSuccess() throws Exception {
        Path in = tmp.newFolder("in").toPath();
        Path work = tmp.newFolder("work").toPath();
        Path archive = tmp.newFolder("archive").toPath();
        Path source = in.resolve("data.csv");
        Files.write(source, "cn\nalice\n".getBytes());

        CopyClaimStrategy claim = new CopyClaimStrategy(work, archive, null, null);
        ClaimedFile claimed = claim.claim(source);
        assertTrue(Files.exists(claimed.workCopy()));
        assertTrue(Files.exists(source));
        claim.onSuccess(claimed);
        assertFalse(Files.exists(source));
        assertTrue(Files.exists(archive.resolve("data.csv")));
    }

    @Test
    public void claimQuarantinesOnFailure() throws Exception {
        Path in = tmp.newFolder("in").toPath();
        Path work = tmp.newFolder("work").toPath();
        Path quarantine = tmp.newFolder("quarantine").toPath();
        Path source = in.resolve("bad.csv");
        Files.write(source, "x".getBytes());

        CopyClaimStrategy claim = new CopyClaimStrategy(work, null, quarantine, null);
        ClaimedFile claimed = claim.claim(source);
        claim.onFailure(claimed, new RuntimeException("boom"));
        assertFalse(Files.exists(source));
        assertTrue(Files.exists(quarantine.resolve("bad.csv")));
        assertTrue(Files.exists(quarantine.resolve("bad.csv.error.txt")));
    }
}
