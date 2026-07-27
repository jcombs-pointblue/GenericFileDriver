package info.vancauwenberge.filedriver.filereader;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.XDSParameterException;
import info.vancauwenberge.filedriver.api.IFileReadStrategy;
import info.vancauwenberge.filedriver.exception.ReadException;
import info.vancauwenberge.filedriver.filepublisher.IPublisher;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;

public class DummyFileReader implements IFileReadStrategy {
   BufferedReader br;

   @Override
   public Map<String, Parameter> getParameterDefinitions() {
      return new HashMap<>(0);
   }

   @Override
   public void init(Trace trace, Map<String, Parameter> driverParams, IPublisher publisher) throws XDSParameterException {
   }

   @Override
   public void openFile(File f) throws ReadException {
      try {
         FileInputStream fis = new FileInputStream(f);
         InputStreamReader isr = new InputStreamReader(fis, "UTF-8");
         this.br = new BufferedReader(isr);
      } catch (IOException e) {
         throw new ReadException("Exception during openFile:" + e.getMessage(), e);
      }
   }

   @Override
   public Map<String, String> readRecord() throws ReadException {
      try {
         String line = this.br.readLine();
         if (line != null) {
            Map<String, String> m = new HashMap<>();
            m.put("field1", "dummy1");
            m.put("field2", "dummy2");
            m.put("line", line);
            return m;
         } else {
            return null;
         }
      } catch (IOException e) {
         throw new ReadException("Exception during readRecord:" + e.getMessage(), e);
      }
   }

   @Override
   public void close() throws ReadException {
      try {
         this.br.close();
      } catch (IOException e) {
         throw new ReadException("Exception during close:" + e.getMessage(), e);
      }
   }

   @Override
   public String[] getActualSchema() {
      return null;
   }
}
