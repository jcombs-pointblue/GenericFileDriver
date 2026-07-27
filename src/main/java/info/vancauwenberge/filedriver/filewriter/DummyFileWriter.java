package info.vancauwenberge.filedriver.filewriter;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.XDSParameterException;
import info.vancauwenberge.filedriver.api.IDriver;
import info.vancauwenberge.filedriver.api.IFileWriteStrategy;
import info.vancauwenberge.filedriver.exception.WriteException;
import info.vancauwenberge.filedriver.util.Util;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.util.HashMap;
import java.util.Map;

public class DummyFileWriter implements IFileWriteStrategy {
   private File theFile;
   private OutputStreamWriter osw;
   private Trace trace;

   @Override
   public Map<String, Parameter> getParameterDefinitions() {
      return new HashMap<>();
   }

   @Override
   public void init(Trace trace, Map<String, Parameter> driverParams, IDriver driver) throws XDSParameterException {
      this.trace = trace;
   }

   @Override
   public void openFile(File f) throws WriteException {
      try {
         FileOutputStream fos = new FileOutputStream(f);
         this.osw = new OutputStreamWriter(fos, "UTF-8");
         this.theFile = f;
      } catch (Exception e) {
         Util.printStackTrace(this.trace, e);
         throw new WriteException(e);
      }
   }

   @Override
   public void writeRecord(Map<String, String> m) throws WriteException {
      try {
         this.osw.write(m.toString() + "\n");
      } catch (IOException e) {
         Util.printStackTrace(this.trace, e);
         throw new WriteException(e);
      }
   }

   @Override
   public File close() throws WriteException {
      try {
         this.osw.close();
         return this.theFile;
      } catch (IOException e) {
         Util.printStackTrace(this.trace, e);
         throw new WriteException(e);
      }
   }
}
