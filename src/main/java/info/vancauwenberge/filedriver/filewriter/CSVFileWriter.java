package info.vancauwenberge.filedriver.filewriter;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.Constraint;
import com.novell.nds.dirxml.driver.xds.DataType;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.XDSParameterException;
import info.vancauwenberge.filedriver.api.AbstractStrategy;
import info.vancauwenberge.filedriver.api.IDriver;
import info.vancauwenberge.filedriver.api.IFileWriteStrategy;
import info.vancauwenberge.filedriver.exception.WriteException;
import info.vancauwenberge.filedriver.shim.driver.GenericFileDriverShim;
import info.vancauwenberge.filedriver.util.Util;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.util.Map;

public class CSVFileWriter extends AbstractStrategy implements IFileWriteStrategy {
   private boolean writeHeader = false;
   private boolean flushEvryLine = false;
   private char seperator = ';';
   private String encoding = null;
   private BufferedWriter bos;
   private File theFile;
   private String[] schema;
   private Trace trace;
   private boolean quoteAlways;

   @Override
   public void init(Trace trace, Map<String, Parameter> driverParams, IDriver driver) throws XDSParameterException {
      this.trace = trace;
      trace.trace("Initialization.", 3);
      this.encoding = getStringValueFor(CSVFileWriter.Parameters.CSV_FILE_WRITE_ENCODING, driverParams);
      this.writeHeader = getBoolValueFor(CSVFileWriter.Parameters.CSV_FILE_WRITE_HEADER, driverParams);
      this.quoteAlways = getBoolValueFor(CSVFileWriter.Parameters.CSV_FILE_QUOTE_ALWAYS, driverParams);
      this.flushEvryLine = getBoolValueFor(CSVFileWriter.Parameters.CSV_FILE_WRITE_FLSUH, driverParams);
      String strSeperator = getStringValueFor(CSVFileWriter.Parameters.CSV_FILE_WRITE_SEPERATOR, driverParams);
      if ("{tab}".equalsIgnoreCase(strSeperator)) {
         this.seperator = '\t';
      } else if ("{space}".equalsIgnoreCase(strSeperator)) {
         this.seperator = ' ';
      } else {
         if (strSeperator == null || "".equals(strSeperator)) {
            throw new XDSParameterException("Invalid parameter value for seperator:" + strSeperator);
         }

         this.seperator = strSeperator.charAt(0);
      }

      if ("".equals(this.encoding) || this.encoding == null) {
         this.encoding = Util.getSystemDefaultEncoding();
         trace.trace("No encoding given. Using system default of " + this.encoding, 1);
      }

      this.schema = GenericFileDriverShim.getSchemaAsArray(driverParams);
      trace.trace("Initialization completed:", 3);
      trace.trace(" Encoding:" + this.encoding, 3);
      trace.trace(" WriteHeader:" + this.writeHeader, 3);
      trace.trace(" FlushEvryLine:" + this.flushEvryLine, 3);
      trace.trace(" Seperator:" + this.seperator, 3);
      trace.trace(" AlwaysQuote:" + this.quoteAlways, 3);
   }

   @Override
   public void openFile(File f) throws WriteException {
      this.trace.trace(" OpenFile " + f.getName(), 3);

      try {
         FileOutputStream fos = new FileOutputStream(f);
         OutputStreamWriter osw = new OutputStreamWriter(fos, this.encoding);
         this.bos = new BufferedWriter(osw);
         this.theFile = f;
         if (this.writeHeader) {
            this.writeLine(this.schema);
         }
      } catch (Exception e) {
         Util.printStackTrace(this.trace, e);
         throw new WriteException(e);
      }

      this.trace.trace(" OpenFile completed.", 3);
   }

   private String escapeCsv(String input) {
      if (input == null) {
         return "";
      }

      String temp = input.replaceAll("\"", "\"\"");
      if (this.quoteAlways || temp.indexOf(34) >= 0 || temp.indexOf(10) >= 0 || temp.indexOf(this.seperator) >= 0) {
         temp = "\"" + temp + "\"";
      }

      return temp;
   }

   private void writeLine(String[] values) throws IOException {
      for (int i = 0; i < values.length; i++) {
         if (i > 0) {
            this.bos.write(this.seperator);
         }

         String string = values[i];
         this.bos.write(this.escapeCsv(string));
      }

      this.bos.newLine();
      if (this.flushEvryLine) {
         this.bos.flush();
      }
   }

   @Override
   public File close() throws WriteException {
      this.trace.trace(" Closing file.", 3);

      try {
         this.bos.close();
         return this.theFile;
      } catch (IOException e) {
         Util.printStackTrace(this.trace, e);
         throw new WriteException(e);
      } finally {
         this.trace.trace(" Closing file completed.", 3);
      }
   }

   @Override
   public void writeRecord(Map<String, String> m) throws WriteException {
      this.trace.trace(" Writing record.", 3);
      String[] values = new String[this.schema.length];

      for (int i = 0; i < this.schema.length; i++) {
         String value = m.get(this.schema[i]);
         values[i] = value;
      }

      try {
         this.writeLine(values);
      } catch (IOException e) {
         Util.printStackTrace(this.trace, e);
         throw new WriteException(e);
      }

      this.trace.trace(" Writing record completed.", 3);
   }

   @Override
   public <E extends Enum<?> & AbstractStrategy.IStrategyParameters> Class<E> getParametersEnum() {
      return (Class<E>)CSVFileWriter.Parameters.class;
   }

   protected enum Parameters implements AbstractStrategy.IStrategyParameters {
      CSV_FILE_WRITE_HEADER("csvWriter_WriteHeader", "true", DataType.BOOLEAN),
      CSV_FILE_QUOTE_ALWAYS("csvWriter_QuoteAlways", "false", DataType.BOOLEAN),
      CSV_FILE_WRITE_SEPERATOR("csvWriter_Seperator", ";", DataType.STRING),
      CSV_FILE_WRITE_ENCODING("csvWriter_ForcedEncoding", "UTF-8", DataType.STRING),
      CSV_FILE_WRITE_FLSUH("csvWriter_FlushMethod", "false", DataType.BOOLEAN);

      private final String name;
      private final String defaultValue;
      private final DataType dataType;

      Parameters(String name, String defaultValue, DataType dataType) {
         this.name = name;
         this.defaultValue = defaultValue;
         this.dataType = dataType;
      }

      @Override
      public String getParameterName() {
         return this.name;
      }

      @Override
      public String getDefaultValue() {
         return this.defaultValue;
      }

      @Override
      public DataType getDataType() {
         return this.dataType;
      }

      @Override
      public Constraint[] getConstraints() {
         return null;
      }
   }
}
