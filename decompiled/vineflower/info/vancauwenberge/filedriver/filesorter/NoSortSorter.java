package info.vancauwenberge.filedriver.filesorter;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.XDSParameterException;
import info.vancauwenberge.filedriver.api.IFileSorterStrategy;
import info.vancauwenberge.filedriver.filepublisher.IPublisher;
import java.io.File;
import java.util.HashMap;
import java.util.Map;

public class NoSortSorter implements IFileSorterStrategy {
   @Override
   public Map<String, Parameter> getParameterDefinitions() {
      return new HashMap<>(0);
   }

   @Override
   public File getFirstFile(File[] fileList) {
      return fileList[0];
   }

   @Override
   public void init(Trace trace, Map<String, Parameter> driverParams, IPublisher publisher) throws XDSParameterException {
   }
}
