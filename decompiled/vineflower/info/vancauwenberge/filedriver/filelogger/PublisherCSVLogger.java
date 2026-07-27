package info.vancauwenberge.filedriver.filelogger;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.Constraint;
import com.novell.nds.dirxml.driver.xds.DataType;
import com.novell.nds.dirxml.driver.xds.ElementImpl;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.StatusLevel;
import com.novell.nds.dirxml.driver.xds.XDSParameterException;
import com.novell.nds.dirxml.driver.xds.XDSStatusElement;
import info.vancauwenberge.filedriver.api.AbstractStrategy;
import info.vancauwenberge.filedriver.api.IPublisherLoggerStrategy;
import info.vancauwenberge.filedriver.exception.WriteException;
import info.vancauwenberge.filedriver.filepublisher.IPublisher;
import info.vancauwenberge.filedriver.util.Util;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class PublisherCSVLogger extends AbstractStrategy implements IPublisherLoggerStrategy {
   private boolean writeHeader = false;
   private boolean flushEvryLine = false;
   private char seperator = ';';
   private String encoding = null;
   private BufferedWriter bos;
   private File theFile;
   private Trace trace;
   private EnumMap<IPublisherLoggerStrategy.LogField, Integer> logFieldPositionMap;
   private String[] schema;

   @Override
   public void init(Trace trace, Map<String, Parameter> driverParams, IPublisher publisher) throws Exception {
      this.trace = trace;
      trace.trace("Initialization.", 3);
      this.encoding = getStringValueFor(PublisherCSVLogger.Parameters.CSV_FILE_WRITE_ENCODING, driverParams);
      this.writeHeader = getBoolValueFor(PublisherCSVLogger.Parameters.CSV_FILE_WRITE_HEADER, driverParams);
      this.flushEvryLine = getBoolValueFor(PublisherCSVLogger.Parameters.CSV_FILE_WRITE_FLSUH, driverParams);
      String strSeperator = getStringValueFor(PublisherCSVLogger.Parameters.CSV_FILE_WRITE_SEPERATOR, driverParams);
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

      trace.trace("Initialization completed:", 3);
      trace.trace(" Encoding:" + this.encoding, 3);
      trace.trace(" WriteHeader:" + this.writeHeader, 3);
      trace.trace(" FlushEvryLine:" + this.flushEvryLine, 3);
      trace.trace(" Seperator:" + this.seperator, 3);
   }

   private String escapeCsv(String input) {
      if (input == null) {
         return "";
      }

      String temp = input.replaceAll("\"", "\"\"");
      if (temp.indexOf(34) >= 0 | temp.indexOf(10) >= 0 | temp.indexOf(this.seperator) >= 0) {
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
   public void openFile(File f, String[] schema, EnumMap<IPublisherLoggerStrategy.LogField, String> logFieldSchemaMap) throws WriteException {
      this.trace.trace(" Open LogFile " + f.getName(), 3);
      this.trace.trace(" schema map" + logFieldSchemaMap, 3);
      this.schema = schema;
      this.logFieldPositionMap = new EnumMap<>(IPublisherLoggerStrategy.LogField.class);

      try {
         FileOutputStream fos = new FileOutputStream(f);
         OutputStreamWriter osw = new OutputStreamWriter(fos, this.encoding);
         this.bos = new BufferedWriter(osw);
         this.theFile = f;
         String[] extendedSchema = new String[schema.length + logFieldSchemaMap.size()];
         System.arraycopy(schema, 0, extendedSchema, 0, schema.length);
         Set<IPublisherLoggerStrategy.LogField> keys = logFieldSchemaMap.keySet();
         int index = schema.length;

         for (IPublisherLoggerStrategy.LogField logField : keys) {
            extendedSchema[index] = logFieldSchemaMap.get(logField);
            this.logFieldPositionMap.put(logField, index);
            this.trace.trace("Adding " + logField + " at position " + index, 3);
            index++;
         }

         if (this.writeHeader) {
            this.writeLine(extendedSchema);
         }
      } catch (Exception e) {
         Util.printStackTrace(this.trace, e);
         throw new WriteException(e);
      }

      this.trace.trace(" OpenFile completed.", 3);
      this.trace.trace("  Logfields:" + this.logFieldPositionMap, 3);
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
   public void logCommand(int recordNumber, Map<String, String> thisRecord, XDSStatusElement xdsStatusElement) throws WriteException {
      String[] values = new String[this.schema.length + this.logFieldPositionMap.size()];

      for (int i = 0; i < this.schema.length; i++) {
         String fieldName = this.schema[i];
         values[i] = thisRecord.get(fieldName);
      }

      if (xdsStatusElement != null) {
         values = this.appendStatusFields(recordNumber, xdsStatusElement, values);
      }

      try {
         this.writeLine(values);
         if (this.flushEvryLine) {
            this.bos.flush();
         }
      } catch (IOException e) {
         Util.printStackTrace(this.trace, e);
         throw new WriteException(e);
      }
   }

   private String[] appendStatusFields(int recordNumber, XDSStatusElement xdsStatusElement, String[] values) {
      List children = xdsStatusElement.childElements();
      this.trace.trace("status children: " + children);
      if (children != null) {
         for (Object object : children) {
            if (object instanceof ElementImpl) {
               ElementImpl elem = (ElementImpl)object;
               this.trace.trace("status child: " + elem.localName());
               this.trace.trace("status child: " + elem.tagName());
            }
         }
      }

      for (IPublisherLoggerStrategy.LogField logField : this.logFieldPositionMap.keySet()) {
         switch (logField) {
            case RECORDNUMBER:
               values[this.logFieldPositionMap.get(logField)] = Integer.toString(recordNumber);
               break;
            case LOGSTATUS:
               StatusLevel level = xdsStatusElement.getLevel();
               if (level == null) {
                  values[this.logFieldPositionMap.get(logField)] = "";
               } else {
                  values[this.logFieldPositionMap.get(logField)] = level.toString();
               }
               break;
            case LOGMESSAGE:
               values[this.logFieldPositionMap.get(logField)] = xdsStatusElement.extractText();
               break;
            case LOGEVENTID:
               values[this.logFieldPositionMap.get(logField)] = xdsStatusElement.getEventID();
         }
      }

      return values;
   }

   @Override
   public <E extends Enum<?> & AbstractStrategy.IStrategyParameters> Class<E> getParametersEnum() {
      return (Class<E>)PublisherCSVLogger.Parameters.class;
   }

   private enum Parameters implements AbstractStrategy.IStrategyParameters {
      CSV_FILE_WRITE_HEADER {
         @Override
         public String getParameterName() {
            return "csvLogger_WriteHeader";
         }

         @Override
         public String getDefaultValue() {
            return "true";
         }

         @Override
         public DataType getDataType() {
            return DataType.BOOLEAN;
         }
      },
      CSV_FILE_WRITE_SEPERATOR {
         @Override
         public String getParameterName() {
            return "csvLogger_Seperator";
         }

         @Override
         public String getDefaultValue() {
            return ";";
         }

         @Override
         public DataType getDataType() {
            return DataType.STRING;
         }
      },
      CSV_FILE_WRITE_ENCODING {
         @Override
         public String getParameterName() {
            return "csvLogger_ForcedEncoding";
         }

         @Override
         public String getDefaultValue() {
            return "UTF-8";
         }

         @Override
         public DataType getDataType() {
            return DataType.STRING;
         }
      },
      CSV_FILE_WRITE_FLSUH {
         @Override
         public String getParameterName() {
            return "csvLogger_FlushMethod";
         }

         @Override
         public String getDefaultValue() {
            return "false";
         }

         @Override
         public DataType getDataType() {
            return DataType.BOOLEAN;
         }
      };

      Parameters() {
      }

      @Override
      public abstract String getParameterName();

      @Override
      public abstract String getDefaultValue();

      @Override
      public abstract DataType getDataType();

      @Override
      public Constraint[] getConstraints() {
         return null;
      }
   }
}
