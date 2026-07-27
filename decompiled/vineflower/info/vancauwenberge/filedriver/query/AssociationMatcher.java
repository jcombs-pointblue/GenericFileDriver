package info.vancauwenberge.filedriver.query;

import com.novell.nds.dirxml.driver.Trace;
import info.vancauwenberge.filedriver.api.IDriver;
import java.util.Map;

public class AssociationMatcher extends QueryMatcher {
   private String associationValue;
   private String destDNValue;
   private IDriver driver;
   private Trace trace;

   protected AssociationMatcher(Trace trace, IDriver driver2, String associationValue, String destDNValue) {
      this.driver = driver2;
      this.associationValue = associationValue;
      this.destDNValue = destDNValue;
      this.trace = trace;
   }

   @Override
   public boolean matchesRecord(Map<String, String> record) {
      String thisRecordAssociation = this.driver.getAssociationField(record);
      String thisRecordDestDN = this.driver.getSourceField(record);
      if (this.destDNValue != null && this.associationValue != null) {
         boolean result = this.associationValue.equals(thisRecordAssociation) && this.destDNValue.equals(thisRecordDestDN);
         if (result) {
            this.trace.trace("Matched on association and destDn");
         }

         return result;
      } else if (this.destDNValue != null) {
         boolean result = this.destDNValue.equals(thisRecordDestDN);
         if (result) {
            this.trace.trace("Matched on destDn");
         }

         return result;
      } else if (this.associationValue != null) {
         boolean result = this.associationValue.equals(thisRecordAssociation);
         if (result) {
            this.trace.trace("Matched on association");
         }

         return result;
      } else {
         return false;
      }
   }
}
