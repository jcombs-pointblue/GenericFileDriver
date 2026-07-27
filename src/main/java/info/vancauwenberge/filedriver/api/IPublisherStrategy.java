package info.vancauwenberge.filedriver.api;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.Parameter;
import info.vancauwenberge.filedriver.filepublisher.IPublisher;
import java.util.Map;

public interface IPublisherStrategy extends IStrategy {
   void init(Trace var1, Map<String, Parameter> var2, IPublisher var3) throws Exception;
}
