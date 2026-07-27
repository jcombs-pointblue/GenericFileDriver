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
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import org.apache.poi.hssf.usermodel.HSSFRow;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;

public class XlsFileWriter extends AbstractStrategy implements IFileWriteStrategy {
   private HSSFWorkbook wb = null;
   private HSSFSheet currentSheet = null;
   private String sheetName;
   private boolean addHeader;
   private String[] schema;
   private File targetFile;
   private Trace trace;

   @Override
   public File close() throws WriteException {
      this.trace.trace("Writing file " + this.targetFile.getAbsolutePath(), 2);

      try {
         FileOutputStream fileOut = new FileOutputStream(this.targetFile);
         this.wb.write(fileOut);
         fileOut.close();
         return this.targetFile;
      } catch (IOException e) {
         throw new WriteException("Error while trying to write the xls file to file system.", e);
      }
   }

   @Override
   public void init(Trace trace, Map<String, Parameter> driverParams, IDriver driver) throws XDSParameterException {
      this.trace = trace;
      this.sheetName = getStringValueFor(XlsFileWriter.Parameters.XLS_FILE_WRITE_SCHEET_NAME, driverParams);
      this.addHeader = getBoolValueFor(XlsFileWriter.Parameters.XLS_FILE_WRITE_ADD_HEADER, driverParams);
      this.schema = GenericFileDriverShim.getSchemaAsArray(driverParams);
   }

   @Override
   public void openFile(File f) throws WriteException {
      this.targetFile = f;
      this.wb = new HSSFWorkbook();
      this.currentSheet = this.wb.createSheet(this.sheetName);
      if (this.addHeader) {
         Map<String, String> headerMap = new HashMap<>(this.schema.length);

         for (int i = 0; i < this.schema.length; i++) {
            String fieldName = this.schema[i];
            headerMap.put(fieldName, fieldName);
         }

         this.writeRecord(headerMap);
      }
   }

   @Override
   public void writeRecord(Map<String, String> m) throws WriteException {
      if (this.schema.length > 32767) {
         throw new WriteException("XLS files cannot contain more then 32767 values.", null);
      }

      int rowNum = 0;
      if (this.currentSheet.getPhysicalNumberOfRows() != 0) {
         rowNum = this.currentSheet.getLastRowNum() + 1;
      }

      this.trace.trace("Adding datarow at position " + rowNum, 2);
      HSSFRow row = this.currentSheet.createRow((short)rowNum);

      for (short i = 0; i < this.schema.length; i++) {
         String fieldName = this.schema[i];
         String value = m.get(fieldName);
         row.createCell(i).setCellValue(value);
      }
   }

   @Override
   public <E extends Enum<?> & AbstractStrategy.IStrategyParameters> Class<E> getParametersEnum() {
      return (Class<E>)XlsFileWriter.Parameters.class;
   }

   enum Parameters implements AbstractStrategy.IStrategyParameters {
      XLS_FILE_WRITE_SCHEET_NAME {
         @Override
         public String getParameterName() {
            return "xlsWriter_SheetName";
         }

         @Override
         public String getDefaultValue() {
            return "Data";
         }

         @Override
         public DataType getDataType() {
            return DataType.STRING;
         }
      },
      XLS_FILE_WRITE_ADD_HEADER {
         @Override
         public String getParameterName() {
            return "xlsWriter_AddHeader";
         }

         @Override
         public String getDefaultValue() {
            return "true";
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
