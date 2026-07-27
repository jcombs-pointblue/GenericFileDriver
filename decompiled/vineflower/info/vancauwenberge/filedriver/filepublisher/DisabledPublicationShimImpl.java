package info.vancauwenberge.filedriver.filepublisher;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.XmlCommandProcessor;
import com.novell.nds.dirxml.driver.XmlDocument;
import com.novell.nds.dirxml.driver.XmlQueryProcessor;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.StatusLevel;
import com.novell.nds.dirxml.driver.xds.StatusType;
import com.novell.nds.dirxml.driver.xds.XDSClassDefElement;
import com.novell.nds.dirxml.driver.xds.XDSHeartbeatDocument;
import com.novell.nds.dirxml.driver.xds.XDSInitDocument;
import com.novell.nds.dirxml.driver.xds.XDSParameterException;
import com.novell.nds.dirxml.driver.xds.XDSParseException;
import com.novell.nds.dirxml.driver.xds.XDSQueryResultDocument;
import com.novell.nds.dirxml.driver.xds.XDSResultDocument;
import com.novell.nds.dirxml.driver.xds.XDSStatusElement;
import com.novell.nds.dirxml.driver.xds.util.StatusAttributes;
import com.novell.nds.dirxml.driver.xds.util.XDSUtil;
import info.vancauwenberge.filedriver.api.IDriver;
import info.vancauwenberge.filedriver.util.Util;
import java.util.HashMap;
import java.util.Map;

public class DisabledPublicationShimImpl implements IPublisherImplStrategy, XmlQueryProcessor {
   private long heartbeatInterval = 0L;
   private boolean doHeartbeat;
   private boolean shutdown = false;
   private final Object semaphore = new Object();
   private IDriver driver;
   private Trace trace;

   @Override
   public XmlDocument init(Trace trace, Map<String, Parameter> commonArgs, IDriver driver, XmlDocument initXML) throws Exception {
      this.driver = driver;
      this.trace = trace;
      trace.trace("init", 1);
      XDSResultDocument result = driver.newResultDoc();

      try {
         HashMap<String, Parameter> allParams = new HashMap<>();
         XDSInitDocument init = new XDSInitDocument(initXML);
         Map<String, Parameter> pubParams = commonArgs;
         init.parameters(pubParams);
         System.out.println(pubParams);
         pubParams.putAll(driver.getDriverParams());
         Parameter param = pubParams.get("pub_heartbeatInterval");
         this.heartbeatInterval = XDSUtil.toMillis(param.toInteger() * 60);
         this.doHeartbeat = this.heartbeatInterval > 0L;
         StatusAttributes attrs = StatusAttributes.factory(StatusLevel.SUCCESS, StatusType.DRIVER_STATUS, null);
         XDSStatusElement status = XDSUtil.appendStatus(result, attrs, null);
         allParams.putAll(pubParams);
         status.parametersAppend(allParams);
      } catch (Exception e) {
         Util.printStackTrace(trace, e);
         StatusAttributes attrs = StatusAttributes.factory(StatusLevel.FATAL, StatusType.DRIVER_STATUS, null);
         XDSUtil.appendStatus(result, attrs, null, e, XDSUtil.appendStackTrace(e), initXML);
      }

      return result.toXML();
   }

   @Override
   public void shutdown(XDSResultDocument reasonXML) {
      this.trace.trace("shutdown", 3);
      this.shutdown = true;
      synchronized (this.semaphore) {
         this.semaphore.notifyAll();
      }
   }

   @Override
   public XmlDocument start(XmlCommandProcessor processor) {
      this.trace.trace("start", 3);
      XDSResultDocument result = this.driver.newResultDoc();
      XmlDocument heartbeat = this.createHeartbeatDoc();
      StatusAttributes shutdownAttrs = StatusAttributes.factory(StatusLevel.SUCCESS, StatusType.DRIVER_STATUS, null);

      try {
         while (!this.shutdown) {
            try {
               if (this.doHeartbeat) {
                  this.trace.trace("sending heartbeat", 2);
                  processor.execute(heartbeat, this);
                  this.trace.trace("Sleeping for " + this.heartbeatInterval / 1000L + " seconds", 2);
                  if (!this.shutdown) {
                     synchronized (this.semaphore) {
                        this.semaphore.wait(this.heartbeatInterval);
                     }
                  }
               } else {
                  synchronized (this.semaphore) {
                     this.semaphore.wait();
                  }
               }
            } catch (InterruptedException ie) {
               Util.printStackTrace(this.trace, ie);
            }
         }

         XDSUtil.appendStatus(result, shutdownAttrs, null);
      } catch (Exception e) {
         Util.printStackTrace(this.trace, e);
         shutdownAttrs.setLevel(StatusLevel.FATAL);
         XDSUtil.appendStatus(result, shutdownAttrs, null, e, true, null);
      } finally {
         this.trace.trace("stopping...", 2);
      }

      return result.toXML();
   }

   private XmlDocument createHeartbeatDoc() {
      XDSHeartbeatDocument heartbeatXDS = new XDSHeartbeatDocument();
      this.driver.appendSourceInfo(heartbeatXDS);
      return heartbeatXDS.toXML();
   }

   @Override
   public XmlDocument query(XmlDocument arg0) {
      this.trace.trace("query", 1);
      XDSQueryResultDocument result = new XDSQueryResultDocument();
      this.driver.appendSourceInfo(result);
      StatusAttributes attrs = StatusAttributes.factory(StatusLevel.ERROR, StatusType.DRIVER_GENERAL, null);
      XDSUtil.appendStatus(result, attrs, "Query not implemented");
      return result.toXML();
   }

   @Override
   public void extendSchema(XDSClassDefElement userClassDef, XmlDocument initXML) throws XDSParseException, XDSParameterException {
   }
}
