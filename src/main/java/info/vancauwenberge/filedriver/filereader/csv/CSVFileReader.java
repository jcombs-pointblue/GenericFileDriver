package info.vancauwenberge.filedriver.filereader.csv;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.Constraint;
import com.novell.nds.dirxml.driver.xds.DataType;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.XDSParameterException;
import info.vancauwenberge.filedriver.api.AbstractStrategy;
import info.vancauwenberge.filedriver.api.IFileReadStrategy;
import info.vancauwenberge.filedriver.exception.ReadException;
import info.vancauwenberge.filedriver.filepublisher.IPublisher;
import info.vancauwenberge.filedriver.filereader.RecordQueue;
import info.vancauwenberge.filedriver.shim.driver.GenericFileDriverShim;
import info.vancauwenberge.filedriver.util.Util;
import java.io.File;
import java.io.FileInputStream;
import java.io.Reader;
import java.util.Map;

public class CSVFileReader extends AbstractStrategy implements IFileReadStrategy {
   private boolean useHeaderNames;
   private char seperator;
   private String encoding;
   private boolean hasHeader;
   private boolean skipEmptyLines;
   private Thread parsingThread;
   private RecordQueue queue;
   private String[] schema;
   private Trace trace;
   private CSVFileParser handler;

   @Override
   public void init(Trace trace, Map<String, Parameter> driverParams, IPublisher publisher) throws XDSParameterException {
      if (trace.getTraceLevel() > 3) {
         trace.trace("CSVFileReader.init() driverParams:" + driverParams);
      }

      this.trace = trace;
      this.useHeaderNames = getBoolValueFor(CSVFileReader.Parameters.USE_HEADER_NAMES, driverParams);
      this.encoding = getStringValueFor(CSVFileReader.Parameters.FORCED_ENCODING, driverParams);
      this.hasHeader = getBoolValueFor(CSVFileReader.Parameters.HAS_HEADER, driverParams);
      this.skipEmptyLines = getBoolValueFor(CSVFileReader.Parameters.SKIP_EMPTY_LINES, driverParams);
      if ("".equals(this.encoding)) {
         this.encoding = Util.getSystemDefaultEncoding();
         trace.trace("No encoding given. Using system default of " + this.encoding, 1);
      }

      String strSeperator = getStringValueFor(CSVFileReader.Parameters.SEPERATOR, driverParams);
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

      this.schema = GenericFileDriverShim.getSchemaAsArray(driverParams);
   }

   @Override
   public void openFile(File f) throws ReadException {
      try {
         FileInputStream fr = new FileInputStream(f);
         final Reader reader = new UnicodeReader(fr, this.encoding);
         this.handler = new CSVFileParser(this.seperator, this.schema, this.skipEmptyLines, this.hasHeader, this.useHeaderNames);
         this.handler.resetParser();
         this.queue = this.handler.getQueue();
         this.parsingThread = new Thread() {
            @Override
            public void run() {
               try {
                  CSVFileReader.this.handler.doParse(reader);
               } catch (Exception e) {
                  Util.printStackTrace(CSVFileReader.this.trace, e);
                  CSVFileReader.this.queue.setFinishedInError(e);
               }
            }
         };
         this.parsingThread.setDaemon(true);
         this.parsingThread.setName("CSVParser");
         this.parsingThread.start();
      } catch (Exception e1) {
         this.trace.trace("Exception while handeling CSV document:" + e1.getMessage(), 1);
         throw new ReadException("Exception while handeling CSV document:" + e1.getMessage(), e1);
      }
   }

   @Override
   public Map<String, String> readRecord() throws ReadException {
      try {
         return this.queue.getNextRecord();
      } catch (Exception e) {
         throw new ReadException(e);
      }
   }

   @Override
   public void close() throws ReadException {
      this.queue = null;
      if (this.parsingThread.isAlive()) {
         this.trace.trace("WARN: parsing thread is still alive...", 1);

         try {
            this.parsingThread.join();
         } catch (InterruptedException e) {
            e.printStackTrace();
         }
      }

      this.parsingThread = null;
      this.handler = null;
   }

   @Override
   public <E extends Enum<?> & AbstractStrategy.IStrategyParameters> Class<E> getParametersEnum() {
      return (Class<E>)CSVFileReader.Parameters.class;
   }

   @Override
   public String[] getActualSchema() {
      return this.handler.getCurrentSchema();
   }

   protected enum Parameters implements AbstractStrategy.IStrategyParameters {
      SKIP_EMPTY_LINES("csvReader_skipEmptyLines", "true", DataType.BOOLEAN),
      USE_HEADER_NAMES("csvReader_UseHeaderNames", "true", DataType.BOOLEAN),
      HAS_HEADER("csvReader_hasHeader", "true", DataType.BOOLEAN),
      FORCED_ENCODING("csvReader_forcedEncoding", null, DataType.STRING),
      SEPERATOR("csvReader_seperator", ",", DataType.STRING);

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
