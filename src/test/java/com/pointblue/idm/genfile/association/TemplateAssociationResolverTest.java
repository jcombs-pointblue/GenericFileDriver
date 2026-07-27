package com.pointblue.idm.genfile.association;

import static org.junit.Assert.assertEquals;

import com.pointblue.idm.genfile.model.Record;
import java.nio.file.Paths;
import org.junit.Test;

public class TemplateAssociationResolverTest {
    @Test
    public void resolvesFieldAndFileName() {
        TemplateAssociationResolver r =
                new TemplateAssociationResolver("${cn}", "${fileNameSansExt}");
        Record rec = Record.builder().putText("cn", "alice").build();
        assertEquals("alice", r.association(rec, Paths.get("/tmp/alice.jpg")).get());
        assertEquals("alice", r.sourceDn(rec, Paths.get("/tmp/alice.jpg")).get());
    }
}
