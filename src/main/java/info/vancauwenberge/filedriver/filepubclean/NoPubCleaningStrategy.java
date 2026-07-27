package info.vancauwenberge.filedriver.filepubclean;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.Parameter;
import info.vancauwenberge.filedriver.api.IPubFileCleanStrategy;
import info.vancauwenberge.filedriver.filepublisher.IPublisher;
import java.io.File;
import java.util.Map;

public class NoPubCleaningStrategy implements IPubFileCleanStrategy {
   @Override
   public Map<String, Parameter> getParameterDefinitions() {
      return null;
   }

   @Override
   public void init(Trace trace, Map<String, Parameter> driverParams, IPublisher publisher) throws Exception {
   }

   @Override
   public void onPreFile(File f) {
   }

   @Override
   public void onPostFile(File f) {
   }
}
