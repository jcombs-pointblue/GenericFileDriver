package info.vancauwenberge.filedriver.shim;

import com.novell.nds.dirxml.driver.xds.XDSResultDocument;
import info.vancauwenberge.filedriver.shim.driver.GenericFileDriverShim;

public abstract class ChannelShim extends AbstractShim {
   protected GenericFileDriverShim driver;

   protected ChannelShim(GenericFileDriverShim someDriver, String traceSuffix) {
      this.driver = someDriver;
      this.setTrace(traceSuffix);
   }

   public abstract void shutdown(XDSResultDocument var1);

   @Override
   protected String getDriverInstanceName() {
      return this.driver == null ? "null" : this.driver.getDriverInstanceName();
   }
}
