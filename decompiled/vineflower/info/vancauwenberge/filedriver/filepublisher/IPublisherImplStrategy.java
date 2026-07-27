package info.vancauwenberge.filedriver.filepublisher;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.XmlCommandProcessor;
import com.novell.nds.dirxml.driver.XmlDocument;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.XDSClassDefElement;
import com.novell.nds.dirxml.driver.xds.XDSParameterException;
import com.novell.nds.dirxml.driver.xds.XDSParseException;
import com.novell.nds.dirxml.driver.xds.XDSResultDocument;
import info.vancauwenberge.filedriver.api.IDriver;
import java.util.Map;

public interface IPublisherImplStrategy {
   String PUB_HEARTBEAT_INTERVAL = "pub_heartbeatInterval";

   XmlDocument query(XmlDocument var1);

   XmlDocument start(XmlCommandProcessor var1);

   XmlDocument init(Trace var1, Map<String, Parameter> var2, IDriver var3, XmlDocument var4) throws Exception;

   void shutdown(XDSResultDocument var1);

   void extendSchema(XDSClassDefElement var1, XmlDocument var2) throws XDSParseException, XDSParameterException;
}
