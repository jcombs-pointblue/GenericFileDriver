package info.vancauwenberge.filedriver.query;

import com.novell.nds.dirxml.driver.Trace;
import java.util.Map;

public class NullMatcher extends QueryMatcher {
   protected NullMatcher(Trace trace) {
      trace.trace("Warning: no search riteria found. Any record will match with this query");
   }

   @Override
   public boolean matchesRecord(Map<String, String> record) {
      return true;
   }
}
