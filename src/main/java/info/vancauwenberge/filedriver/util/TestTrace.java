package info.vancauwenberge.filedriver.util;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.TraceInterface;
import com.novell.nds.dirxml.driver.XmlDocument;

public final class TestTrace implements TraceInterface {
   static {
      Trace.registerImpl(TestTrace.class, 0.0);
   }

   public TestTrace() {
   }

   public TestTrace(Class o) {
   }

   public int getLevel() {
      return 99;
   }

   public void trace(int i, String s) {
      System.out.println(s);
   }

   public void trace(int i, int indent, String s) {
      System.out.println(s);
   }

   public void trace(int i, XmlDocument xmldocument) {
      System.out.println(xmldocument);
   }
}
