package info.vancauwenberge.filedriver;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.TraceInterface;
import com.novell.nds.dirxml.driver.XmlDocument;

/**
 * Minimal TraceInterface for standalone ImageFileReader tests.
 * Not used in the DirXML runtime path.
 */
public final class SysoutTrace implements TraceInterface {
   public SysoutTrace() {
   }

   public SysoutTrace(Class<?> o) {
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
