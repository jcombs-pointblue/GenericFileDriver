package info.vancauwenberge.filedriver.filereader.xls;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.Constraint;
import com.novell.nds.dirxml.driver.xds.DataType;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.XDSParameterException;
import info.vancauwenberge.filedriver.api.AbstractStrategy;
import info.vancauwenberge.filedriver.api.IFileReadStrategy;
import info.vancauwenberge.filedriver.exception.ReadException;
import info.vancauwenberge.filedriver.filepublisher.IPublisher;
import info.vancauwenberge.filedriver.shim.driver.GenericFileDriverShim;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import org.apache.poi.hssf.usermodel.HSSFCell;
import org.apache.poi.hssf.usermodel.HSSFRow;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.poifs.filesystem.POIFSFileSystem;
import org.apache.poi.ss.usermodel.Cell;

public class XlsFileReader extends AbstractStrategy implements IFileReadStrategy {
   private int nextRowNumber = 0;
   private HSSFWorkbook wb = null;
   private HSSFSheet currentSheet = null;
   private String sheetName;
   private boolean hasHeader;
   private String[] schema;
   private boolean useHeaderNames;
   private Trace trace;

   @Override
   public void init(Trace trace, Map<String, Parameter> driverParams, IPublisher publisher) throws XDSParameterException {
      this.trace = trace;
      this.sheetName = getStringValueFor(XlsFileReader.Parameters.XLS_FILE_READ_SCHEET_NAME, driverParams);
      this.hasHeader = getBoolValueFor(XlsFileReader.Parameters.XLS_FILE_READ_HAS_HEADER, driverParams);
      this.useHeaderNames = getBoolValueFor(XlsFileReader.Parameters.XLS_USE_HEADER_NAMES, driverParams);
      this.schema = GenericFileDriverShim.getSchemaAsArray(driverParams);
   }

   @Override
   public void openFile(File f) throws ReadException {
      this.trace.trace("Reading " + f.getAbsolutePath());

      try {
         FileInputStream fin = new FileInputStream(f);
         POIFSFileSystem poifs = new POIFSFileSystem(fin);
         this.wb = new HSSFWorkbook(poifs);
      } catch (IOException e) {
         throw new ReadException("Error while trying to read file " + f.getAbsolutePath(), e);
      }

      this.currentSheet = this.wb.getSheet(this.sheetName);
      if (this.currentSheet == null) {
         throw new ReadException("No sheet with name " + this.sheetName + " found in file " + f.getAbsolutePath(), null);
      }

      this.nextRowNumber = this.currentSheet.getFirstRowNum();
      if (this.hasHeader && this.useHeaderNames) {
         HSSFRow row = this.currentSheet.getRow(this.nextRowNumber);
         String[] fields = new String[row.getLastCellNum()];
         this.trace.trace("Number of fields:" + fields.length);
         Iterator<Cell> iter = row.cellIterator();

         while (iter.hasNext()) {
            HSSFCell element = (HSSFCell)iter.next();
            String value = element.getStringCellValue();
            fields[element.getColumnIndex()] = value;
         }

         for (int i = 0; i < fields.length; i++) {
            String string = fields[i];
            if (string == null) {
               fields[i] = "_Unknown_" + i + "_";
            }
         }

         this.schema = fields;
         this.nextRowNumber++;
      }
   }

   @Override
   public Map<String, String> readRecord() throws ReadException {
      HSSFRow row = this.currentSheet.getRow(this.nextRowNumber);
      if (row != null) {
         Map<String, String> result = new HashMap<>(this.schema.length);

         for (short i = 0; i < this.schema.length; i++) {
            String fieldName = this.schema[i];
            HSSFCell cel = row.getCell(i);
            if (cel != null) {
               String value = "";
               if (cel.getCellType() == 0) {
                  value = String.valueOf(cel.getNumericCellValue());
               } else {
                  value = cel.getStringCellValue();
               }

               result.put(fieldName, value);
            } else {
               result.put(fieldName, "");
            }
         }

         this.nextRowNumber++;
         return result;
      } else {
         return null;
      }
   }

   @Override
   public void close() throws ReadException {
      this.wb = null;
      this.currentSheet = null;
   }

   @Override
   public <E extends Enum<?> & AbstractStrategy.IStrategyParameters> Class<E> getParametersEnum() {
      return (Class<E>)XlsFileReader.Parameters.class;
   }

   @Override
   public String[] getActualSchema() {
      return this.schema;
   }

   private enum Parameters implements AbstractStrategy.IStrategyParameters {
      XLS_FILE_READ_SCHEET_NAME {
         @Override
         public String getParameterName() {
            return "xlsReader_SheetName";
         }

         @Override
         public String getDefaultValue() {
            return "Sheet1";
         }

         @Override
         public DataType getDataType() {
            return DataType.STRING;
         }
      },
      XLS_FILE_READ_HAS_HEADER {
         @Override
         public String getParameterName() {
            return "xlsReader_HasHeader";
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
      XLS_USE_HEADER_NAMES {
         @Override
         public String getParameterName() {
            return "xlsReader_UseHeaderNames";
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
