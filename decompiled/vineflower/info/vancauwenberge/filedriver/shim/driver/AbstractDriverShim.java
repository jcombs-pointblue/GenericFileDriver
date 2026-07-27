package info.vancauwenberge.filedriver.shim.driver;

import info.vancauwenberge.filedriver.shim.AbstractShim;

public abstract class AbstractDriverShim extends AbstractShim {
   protected static final String TRACE_ID = "Generic File Driver";
   protected String driverRDN = null;
   private String driverSrcDN;

   protected AbstractDriverShim() {
   }

   protected void setDriverRDN(String name) {
      this.driverRDN = name;
   }

   protected void setDriverSrcDN(String name) {
      this.driverSrcDN = name;
   }

   @Override
   public String getDriverInstanceName() {
      return this.driverRDN == null ? "Generic File Driver" : this.driverRDN;
   }

   public String getDriverSrcDN() {
      return this.driverSrcDN == null ? "Generic File Driver" : this.driverSrcDN;
   }
}
