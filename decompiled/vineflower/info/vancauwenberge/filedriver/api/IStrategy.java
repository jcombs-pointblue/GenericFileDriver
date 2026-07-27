package info.vancauwenberge.filedriver.api;

import com.novell.nds.dirxml.driver.xds.Parameter;
import java.util.Map;

public interface IStrategy {
   Map<String, Parameter> getParameterDefinitions();
}
