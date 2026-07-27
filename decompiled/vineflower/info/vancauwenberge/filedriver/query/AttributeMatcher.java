package info.vancauwenberge.filedriver.query;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.XDSSearchAttrElement;
import com.novell.nds.dirxml.driver.xds.XDSValueElement;
import java.util.List;
import java.util.Map;

public class AttributeMatcher extends QueryMatcher {
   private List<XDSSearchAttrElement> attributesToSearch;
   private Trace trace;

   protected AttributeMatcher(Trace trace, List<XDSSearchAttrElement> attributesToSearch) {
      this.attributesToSearch = attributesToSearch;
      this.trace = trace;
   }

   @Override
   public boolean matchesRecord(Map<String, String> record) {
      for (XDSSearchAttrElement anAttribute : this.attributesToSearch) {
         String value = record.get(anAttribute.getAttrName());
         if (value == null) {
            return false;
         }

         List<XDSValueElement> searchValues = anAttribute.extractValueElements();
         if (searchValues.size() > 0) {
            XDSValueElement theSearchValue = searchValues.get(0);
            if (!value.equals(theSearchValue.extractText())) {
               return false;
            }
         }
      }

      this.trace.trace("Record matched based on attributes");
      return true;
   }
}
