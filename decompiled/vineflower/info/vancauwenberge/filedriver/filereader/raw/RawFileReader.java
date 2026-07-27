package info.vancauwenberge.filedriver.filereader.raw;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.Constraint;
import com.novell.nds.dirxml.driver.xds.DataType;
import com.novell.nds.dirxml.driver.xds.EnumConstraint;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.XDSParameterException;
import com.novell.xml.util.Base64Codec;
import info.vancauwenberge.filedriver.api.AbstractStrategy;
import info.vancauwenberge.filedriver.api.IFileReadStrategy;
import info.vancauwenberge.filedriver.exception.ReadException;
import info.vancauwenberge.filedriver.filepublisher.IPublisher;
import info.vancauwenberge.filedriver.util.Util;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.util.HashMap;
import java.util.Map;

public class RawFileReader extends AbstractStrategy implements IFileReadStrategy {
   protected static final String FIELD_RAW_DATA = "rawData";
   private Trace trace;
   private FileInputStream inputStream = null;
   private boolean isBinary;
   private Charset encoding;
   private int maxFileSize;
   private long currentFileLength;

   @Override
   public void init(Trace trace, Map<String, Parameter> driverParams, IPublisher publisher) throws XDSParameterException {
      if (trace.getTraceLevel() > 3) {
         trace.trace("ImageFileReader.init() driverParams:" + driverParams, 3);
      }

      this.trace = trace;
      this.isBinary = "BINARY".equals(getStringValueFor(RawFileReader.Parameters.TYPE, driverParams));
      if (!this.isBinary) {
         String encodingStr = getStringValueFor(RawFileReader.Parameters.TEXT_ENCODING, driverParams);
         if (encodingStr.trim().equals("")) {
            this.encoding = Charset.defaultCharset();
         } else {
            try {
               this.encoding = Charset.forName(encodingStr);
            } catch (Exception e) {
               trace.trace("ERROR: Invalid character encoding:" + encodingStr, 1);
               Util.printStackTrace(trace, e);
               throw new XDSParameterException("Invalid character encoding");
            }
         }
      }

      String maxSizeStr = getStringValueFor(RawFileReader.Parameters.MAX_SIZE, driverParams);
      if (maxSizeStr != null && !maxSizeStr.trim().equals("")) {
         this.maxFileSize = Integer.parseInt(maxSizeStr);
         if (this.maxFileSize <= 0) {
            this.maxFileSize = Integer.MAX_VALUE;
         }
      } else {
         this.maxFileSize = Integer.MAX_VALUE;
      }
   }

   private byte[] readBinary() throws ReadException {
      byte[] buffer = new byte[(int)this.currentFileLength];

      try {
         if (this.inputStream.read(buffer) == -1) {
            throw new ReadException("Unexpected EOF reached while trying to read the whole file");
         }
      } catch (IOException e) {
         Util.printStackTrace(this.trace, e);
         throw new ReadException(e);
      } finally {
         try {
            if (this.inputStream != null) {
               this.inputStream.close();
            }
         } catch (IOException var9) {
         }

         this.inputStream = null;
      }

      return buffer;
   }

   @Override
   public void openFile(File f) throws ReadException {
      this.close();
      this.currentFileLength = f.length();
      if (this.currentFileLength > this.maxFileSize) {
         throw new ReadException("File is bigger than predefined maximum size:" + this.currentFileLength + ">" + this.maxFileSize);
      }

      if (this.currentFileLength > 2147483639L) {
         throw new ReadException("File is bigger than the maximum of 2147483639");
      }

      try {
         this.inputStream = new FileInputStream(f);
      } catch (Exception e1) {
         this.trace.trace("Exception while reading raw file:" + e1.getMessage(), 1);
         throw new ReadException("Exception while reading raw file:" + e1.getMessage(), e1);
      }
   }

   private String readFile() throws ReadException {
      return this.isBinary ? new String(Base64Codec.encode(this.readBinary())) : new String(this.readBinary(), this.encoding);
   }

   @Override
   public Map<String, String> readRecord() throws ReadException {
      if (this.inputStream != null) {
         try {
            Map<String, String> result = new HashMap<>();
            result.put("rawData", this.readFile());
            return result;
         } catch (Exception e) {
            this.trace.trace("Exception while reading raw file:" + e.getMessage(), 1);
            throw new ReadException(e);
         } finally {
            try {
               this.close();
            } catch (Exception var9) {
            }
         }
      } else {
         return null;
      }
   }

   @Override
   public void close() throws ReadException {
      if (this.inputStream != null) {
         try {
            this.inputStream.close();
            this.inputStream = null;
            this.currentFileLength = 0L;
         } catch (IOException e1) {
            this.trace.trace("Exception while closing image stream:" + e1.getMessage(), 1);
            throw new ReadException("Exception while closing image stream:" + e1.getMessage(), e1);
         }
      }
   }

   @Override
   public <E extends Enum<?> & AbstractStrategy.IStrategyParameters> Class<E> getParametersEnum() {
      return (Class<E>)RawFileReader.Parameters.class;
   }

   @Override
   public String[] getActualSchema() {
      return new String[]{"rawData"};
   }

   protected enum Parameters implements AbstractStrategy.IStrategyParameters {
      TYPE {
         @Override
         public String getParameterName() {
            return "rawReader_type";
         }

         @Override
         public String getDefaultValue() {
            return "BINARY";
         }

         @Override
         public DataType getDataType() {
            return DataType.STRING;
         }

         @Override
         public Constraint[] getConstraints() {
            EnumConstraint cons = new EnumConstraint();
            cons.addLiteral("BINARY");
            cons.addLiteral("TEXT");
            return new Constraint[]{cons};
         }
      },
      MAX_SIZE {
         @Override
         public String getParameterName() {
            return "rawReader_maxSize";
         }

         @Override
         public String getDefaultValue() {
            return "0";
         }

         @Override
         public DataType getDataType() {
            return DataType.INT;
         }
      },
      TEXT_ENCODING {
         @Override
         public String getParameterName() {
            return "rawReader_typeText_Encoding";
         }

         @Override
         public String getDefaultValue() {
            return "";
         }

         @Override
         public DataType getDataType() {
            return DataType.STRING;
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
