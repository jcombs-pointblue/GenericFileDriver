package info.vancauwenberge.filedriver.api;

import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.WriteableDocument;
import com.novell.nds.dirxml.driver.xds.XDSCommandDocument;
import com.novell.nds.dirxml.driver.xds.XDSResultDocument;
import info.vancauwenberge.filedriver.util.EcmascriptBuilder;
import java.util.Map;

public interface IDriver {
   ISubscriberShim getSubscriber();

   XDSResultDocument newResultDoc();

   Map<? extends String, ? extends Parameter> getDriverParams();

   void appendSourceInfo(WriteableDocument var1);

   String getDriverInstanceName();

   Object getSchema();

   XDSCommandDocument newCommandDoc();

   String getAssociationField(Map<String, String> var1);

   String getSourceField(Map<String, String> var1);

   EcmascriptBuilder getEcmaBuilder();
}
