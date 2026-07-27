package info.vancauwenberge.filedriver.query;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.XDSAssociationElement;
import com.novell.nds.dirxml.driver.xds.XDSQueryDocument;
import com.novell.nds.dirxml.driver.xds.XDSQueryElement;
import com.novell.nds.dirxml.driver.xds.XDSSearchAttrElement;
import info.vancauwenberge.filedriver.api.IDriver;
import java.util.List;
import java.util.Map;

public abstract class QueryMatcher {
   public static QueryMatcher getMatcher(Trace trace, XDSQueryDocument queryDoc, IDriver driver) {
      List<XDSQueryElement> queryList = queryDoc.extractQueryElements();
      XDSQueryElement queryElem = queryList.get(0);
      String associationValue = getAssociationValueFromQuery(queryElem);
      String destDNValue = queryElem.getDestDN();
      List<XDSSearchAttrElement> attributesToSearch = queryElem.extractSearchAttrElements();
      if ((associationValue != null || destDNValue != null) && attributesToSearch != null && attributesToSearch.size() > 0) {
         return new AndMatcher(trace, new AssociationMatcher(trace, driver, associationValue, destDNValue), new AttributeMatcher(trace, attributesToSearch));
      } else if (associationValue != null || destDNValue != null) {
         return new AssociationMatcher(trace, driver, associationValue, destDNValue);
      } else {
         return attributesToSearch != null && attributesToSearch.size() > 0 ? new AttributeMatcher(trace, attributesToSearch) : new NullMatcher(trace);
      }
   }

   private static String getAssociationValueFromQuery(XDSQueryElement queryElem) {
      XDSAssociationElement association = queryElem.extractAssociationElement();
      String associationValue = null;
      if (association != null) {
         associationValue = association.extractText();
      }

      if (associationValue != null) {
         associationValue = associationValue.trim();
      }

      return "".equals(associationValue) ? null : associationValue;
   }

   public abstract boolean matchesRecord(Map<String, String> var1);
}
