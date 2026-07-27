package info.vancauwenberge.filedriver.shim;

import com.novell.nds.dirxml.driver.PublicationShim;
import com.novell.nds.dirxml.driver.XmlCommandProcessor;
import com.novell.nds.dirxml.driver.XmlDocument;
import com.novell.nds.dirxml.driver.XmlQueryProcessor;
import com.novell.nds.dirxml.driver.xds.DataType;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.RangeConstraint;
import com.novell.nds.dirxml.driver.xds.RequiredConstraint;
import com.novell.nds.dirxml.driver.xds.StatusLevel;
import com.novell.nds.dirxml.driver.xds.StatusType;
import com.novell.nds.dirxml.driver.xds.XDSClassDefElement;
import com.novell.nds.dirxml.driver.xds.XDSInitDocument;
import com.novell.nds.dirxml.driver.xds.XDSParameterException;
import com.novell.nds.dirxml.driver.xds.XDSParseException;
import com.novell.nds.dirxml.driver.xds.XDSResultDocument;
import com.novell.nds.dirxml.driver.xds.util.StatusAttributes;
import com.novell.nds.dirxml.driver.xds.util.XDSUtil;
import info.vancauwenberge.filedriver.filepublisher.FileDriverPublicationShimImpl;
import info.vancauwenberge.filedriver.filepublisher.IPublisherImplStrategy;
import info.vancauwenberge.filedriver.shim.driver.GenericFileDriverShim;
import info.vancauwenberge.filedriver.util.Util;
import java.util.HashMap;
import java.util.Map;

public class FileDriverPublicationShim extends ChannelShim implements PublicationShim, XmlQueryProcessor {
   public static final String DEFAULT_PUB_HEARTBEAT_INTERVAL = "0";
   private static final String PUB_IMPL_CLASS = "pub_impl_class";
   private static final String DEFAULT_IMPL_CLASS = FileDriverPublicationShimImpl.class.getName();
   private static final String TRACE_SUFFIX = "PT";
   private IPublisherImplStrategy publicationShimImpl;

   public FileDriverPublicationShim(GenericFileDriverShim someDriver) {
      super(someDriver, "PT");
   }

   public XmlDocument query(XmlDocument arg0) {
      return this.publicationShimImpl.query(arg0);
   }

   public XmlDocument init(XmlDocument initXML) {
      this.trace.trace("init", 1);
      XDSResultDocument result = this.newResultDoc();

      try {
         XDSInitDocument init = new XDSInitDocument(initXML);
         Map<String, Parameter> pubParams = this.getParameterDefs();
         init.parameters(pubParams);
         String implClass = pubParams.get("pub_impl_class").toString();
         this.trace.trace("Creating publisher of class:" + implClass);
         this.publicationShimImpl = (IPublisherImplStrategy)Class.forName(implClass).getDeclaredConstructor().newInstance();
         return this.publicationShimImpl.init(this.trace, this.getParameterDefs(), this.driver, initXML);
      } catch (ClassCastException e) {
         Util.printStackTrace(this.trace, e);
         StatusAttributes attrs = StatusAttributes.factory(StatusLevel.FATAL, StatusType.DRIVER_STATUS, null);
         XDSUtil.appendStatus(
            result,
            attrs,
            "One or more strategies specified in the publisher channel are not implementing the correct interface.",
            e,
            XDSUtil.appendStackTrace(e),
            initXML
         );
      } catch (Exception e) {
         Util.printStackTrace(this.trace, e);
         StatusAttributes attrs = StatusAttributes.factory(StatusLevel.FATAL, StatusType.DRIVER_STATUS, null);
         XDSUtil.appendStatus(result, attrs, null, e, XDSUtil.appendStackTrace(e), initXML);
      }

      return result.toXML();
   }

   public XmlDocument start(XmlCommandProcessor arg0) {
      this.driver.onStart(arg0);
      return this.publicationShimImpl.start(arg0);
   }

   public void extendSchema(XDSClassDefElement userClassDef, XmlDocument initXML) throws XDSParseException, XDSParameterException {
      if (this.publicationShimImpl == null) {
         this.init(initXML);
      }

      if (this.publicationShimImpl != null) {
         this.publicationShimImpl.extendSchema(userClassDef, initXML);
      }
   }

   @Override
   public void shutdown(XDSResultDocument result) {
      if (this.publicationShimImpl != null) {
         this.publicationShimImpl.shutdown(result);
      }
   }

   @Override
   protected Map<String, Parameter> getParameterDefs() {
      HashMap<String, Parameter> map = new HashMap<>();
      Parameter param = new Parameter("pub_heartbeatInterval", "0", DataType.INT);
      param.add(RangeConstraint.NON_NEGATIVE);
      map.put("pub_heartbeatInterval", param);
      param = new Parameter("pub_impl_class", DEFAULT_IMPL_CLASS, DataType.STRING);
      param.add(RequiredConstraint.REQUIRED);
      map.put(param.tagName(), param);
      return map;
   }
}
