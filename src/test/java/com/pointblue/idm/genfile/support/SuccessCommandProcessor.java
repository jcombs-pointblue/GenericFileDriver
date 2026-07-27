package com.pointblue.idm.genfile.support;

import com.novell.nds.dirxml.driver.XmlCommandProcessor;
import com.novell.nds.dirxml.driver.XmlDocument;
import com.novell.nds.dirxml.driver.XmlQueryProcessor;
import com.novell.nds.dirxml.driver.xds.StatusLevel;
import com.novell.nds.dirxml.driver.xds.StatusType;
import com.novell.nds.dirxml.driver.xds.XDSCommandResultDocument;
import com.novell.nds.dirxml.driver.xds.XDSQueryResultDocument;
import com.novell.nds.dirxml.driver.xds.util.StatusAttributes;
import com.novell.nds.dirxml.driver.xds.util.XDSUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntFunction;

/** Test double for {@link XmlCommandProcessor}: records docs and returns configurable status. */
public final class SuccessCommandProcessor implements XmlCommandProcessor {
    private final List<XmlDocument> received = new ArrayList<>();
    private final AtomicInteger calls = new AtomicInteger();
    private IntFunction<StatusLevel> statusForCall = n -> StatusLevel.SUCCESS;

    public void setStatusForCall(IntFunction<StatusLevel> statusForCall) {
        this.statusForCall = statusForCall == null ? n -> StatusLevel.SUCCESS : statusForCall;
    }

    public List<XmlDocument> received() {
        return received;
    }

    public int callCount() {
        return calls.get();
    }

    @Override
    public XmlDocument execute(XmlDocument document, XmlQueryProcessor queryProcessor) {
        received.add(document);
        int n = calls.incrementAndGet();
        StatusLevel level = statusForCall.apply(n);
        if (level == null) {
            level = StatusLevel.SUCCESS;
        }
        // Query results use a query-result document when looking up associations (dynamic mode).
        String xml = document == null ? "" : document.getDocumentString();
        if (xml != null && xml.contains("<query")) {
            XDSQueryResultDocument result = new XDSQueryResultDocument();
            StatusAttributes attrs = StatusAttributes.factory(level, StatusType.DRIVER_GENERAL, null);
            XDSUtil.appendStatus(result, attrs, "query-ok");
            return result.toXML();
        }
        XDSCommandResultDocument result = new XDSCommandResultDocument();
        StatusAttributes attrs = StatusAttributes.factory(level, StatusType.DRIVER_GENERAL, null);
        XDSUtil.appendStatus(result, attrs, level.toString());
        return result.toXML();
    }
}
