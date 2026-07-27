package info.vancauwenberge.filedriver.api;

import com.novell.nds.dirxml.driver.xds.XDSStatusElement;
import info.vancauwenberge.filedriver.exception.WriteException;
import java.io.File;
import java.util.EnumMap;
import java.util.Map;

public interface IPublisherLoggerStrategy extends IPublisherStrategy {
   void openFile(File var1, String[] var2, EnumMap<IPublisherLoggerStrategy.LogField, String> var3) throws WriteException;

   void logCommand(int var1, Map<String, String> var2, XDSStatusElement var3) throws WriteException;

   File close() throws WriteException;

   enum LogField {
      RECORDNUMBER,
      LOGSTATUS,
      LOGMESSAGE,
      LOGEVENTID;
   }
}
