package info.vancauwenberge.filedriver.shim;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.WriteableDocument;
import com.novell.nds.dirxml.driver.xds.XDSCommandDocument;
import com.novell.nds.dirxml.driver.xds.XDSProductElement;
import com.novell.nds.dirxml.driver.xds.XDSQueryDocument;
import com.novell.nds.dirxml.driver.xds.XDSResultDocument;
import com.novell.nds.dirxml.driver.xds.XDSSourceElement;
import info.vancauwenberge.filedriver.Build;
import java.lang.reflect.Method;
import java.util.Map;

public abstract class AbstractShim {
   protected Trace trace;

   protected void setTrace(String suffix) {
      String header = suffix == null ? this.getDriverInstanceName() : this.getDriverInstanceName() + "\\" + suffix;
      this.trace = new Trace(header);
      if (header != null) {
         try {
            Class.forName("org.slf4j.impl.StaticMDCBinder");
            Class<?> c = Class.forName("org.slf4j.MDC");
            Method m = c.getMethod("put", String.class, String.class);
            m.invoke(null, "Trace", header);
            if (this.trace != null) {
               this.trace.trace("SLF4J MDC set to:" + header, 3);
            }
         } catch (Exception e) {
            if (this.trace != null) {
               this.trace.trace("SLF4J not found. MDC not configured.", 3);
            }
         }
      }
   }

   protected abstract String getDriverInstanceName();

   public void appendSourceInfo(WriteableDocument doc) {
      if (doc != null) {
         XDSSourceElement source = doc.appendSourceElement();
         XDSProductElement product = source.appendProductElement();
         product.setBuild(Build.BUILD_NO);
         product.setInstance(this.getDriverInstanceName());
         product.setVersion(Build.PRODUCT_VERSION);
         product.appendText(Build.PRODUCT_NAME);
         source.appendContactElement(Build.COMPANY_NAME);
      }
   }

   protected abstract Map<String, Parameter> getParameterDefs();

   public XDSCommandDocument newCommandDoc() {
      XDSCommandDocument commandDoc = new XDSCommandDocument();
      this.appendSourceInfo(commandDoc);
      return commandDoc;
   }

   public XDSQueryDocument newQueryDoc() {
      XDSQueryDocument commandDoc = new XDSQueryDocument();
      this.appendSourceInfo(commandDoc);
      return commandDoc;
   }

   public XDSResultDocument newResultDoc() {
      XDSResultDocument resultDoc = new XDSResultDocument();
      this.appendSourceInfo(resultDoc);
      return resultDoc;
   }

   protected AbstractShim() {
      this.setTrace(null);
   }
}
