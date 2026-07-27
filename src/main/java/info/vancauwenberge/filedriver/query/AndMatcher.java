package info.vancauwenberge.filedriver.query;

import com.novell.nds.dirxml.driver.Trace;
import java.util.Map;

public class AndMatcher extends QueryMatcher {
   private QueryMatcher matcher1;
   private QueryMatcher matcher2;
   private Trace trace;

   protected AndMatcher(Trace trace, QueryMatcher matcher1, QueryMatcher matcher2) {
      this.matcher1 = matcher1;
      this.matcher2 = matcher2;
      this.trace = trace;
   }

   @Override
   public boolean matchesRecord(Map<String, String> record) {
      boolean result = this.matcher1.matchesRecord(record) && this.matcher2.matchesRecord(record);
      if (result) {
         this.trace.trace("Matched on AND of 2 conditions");
      }

      return result;
   }
}
