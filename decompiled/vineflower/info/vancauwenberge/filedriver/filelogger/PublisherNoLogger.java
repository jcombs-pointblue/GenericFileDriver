package info.vancauwenberge.filedriver.filelogger;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.XDSStatusElement;
import info.vancauwenberge.filedriver.api.IPublisherLoggerStrategy;
import info.vancauwenberge.filedriver.exception.WriteException;
import info.vancauwenberge.filedriver.filepublisher.IPublisher;
import java.io.File;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

public class PublisherNoLogger implements IPublisherLoggerStrategy {
   @Override
   public void init(Trace trace, Map<String, Parameter> driverParams, IPublisher publisher) throws Exception {
   }

   @Override
   public Map<String, Parameter> getParameterDefinitions() {
      return new HashMap<>(0);
   }

   @Override
   public File close() throws WriteException {
      return null;
   }

   @Override
   public void logCommand(int recordNumber, Map<String, String> thisRecord, XDSStatusElement xdsStatusElement) throws WriteException {
   }

   @Override
   public void openFile(File f, String[] schema, EnumMap<IPublisherLoggerStrategy.LogField, String> logFieldSchemaMap) throws WriteException {
   }
}
