package info.vancauwenberge.filedriver.api;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.Parameter;
import java.util.Map;

public interface ISubscriberStrategy extends IStrategy {
   void init(Trace var1, Map<String, Parameter> var2, IDriver var3) throws Exception;
}
