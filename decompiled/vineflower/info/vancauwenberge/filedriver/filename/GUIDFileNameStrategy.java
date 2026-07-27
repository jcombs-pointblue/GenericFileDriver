package info.vancauwenberge.filedriver.filename;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.Constraint;
import com.novell.nds.dirxml.driver.xds.DataType;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.XDSParameterException;
import info.vancauwenberge.filedriver.api.AbstractStrategy;
import info.vancauwenberge.filedriver.api.IDriver;
import info.vancauwenberge.filedriver.api.IFileNameStrategy;
import java.util.HashMap;
import java.util.Map;

public class GUIDFileNameStrategy extends AbstractStrategy implements IFileNameStrategy {
   private String fileExtention;
   private String filePreFix;

   @Override
   public void init(Trace trace, Map<String, Parameter> driverParams, IDriver driver) throws XDSParameterException {
      this.fileExtention = getStringValueFor(GUIDFileNameStrategy.Parameters.GUID_NAME_FILE_POSTFIX, driverParams);
      this.filePreFix = getStringValueFor(GUIDFileNameStrategy.Parameters.GUID_NAME_FILE_PREFIX, driverParams);
   }

   @Override
   public String getNewFileName(Map<String, String> record) {
      StringBuilder sb = new StringBuilder(this.filePreFix);
      sb.append((new RandomGUID()).valueAfterMD5).append(this.fileExtention);
      return sb.toString();
   }

   @Override
   public <E extends Enum<?> & AbstractStrategy.IStrategyParameters> Class<E> getParametersEnum() {
      return (Class<E>)GUIDFileNameStrategy.Parameters.class;
   }

   public static void main(String[] args) {
      GUIDFileNameStrategy sdf = new GUIDFileNameStrategy();
      System.out.println("Params:" + sdf.getParameterDefinitions());
      HashMap<String, Parameter> map = new HashMap<>();
      map.put(
         GUIDFileNameStrategy.Parameters.GUID_NAME_FILE_POSTFIX.getParameterName(),
         new Parameter(GUIDFileNameStrategy.Parameters.GUID_NAME_FILE_POSTFIX.getParameterName(), ".csv", DataType.STRING)
      );
      map.put(
         GUIDFileNameStrategy.Parameters.GUID_NAME_FILE_PREFIX.getParameterName(),
         new Parameter(GUIDFileNameStrategy.Parameters.GUID_NAME_FILE_PREFIX.getParameterName(), "new_file", DataType.STRING)
      );

      try {
         sdf.init(null, map, null);
      } catch (XDSParameterException e) {
         e.printStackTrace();
      }

      System.out.println(sdf.getNewFileName(null));
   }

   private enum Parameters implements AbstractStrategy.IStrategyParameters {
      GUID_NAME_FILE_POSTFIX {
         @Override
         public String getParameterName() {
            return "GUIDNamer_FilePostFix";
         }

         @Override
         public String getDefaultValue() {
            return ".xml";
         }
      },
      GUID_NAME_FILE_PREFIX {
         @Override
         public String getParameterName() {
            return "GUIDNamer_FilePreFix";
         }

         @Override
         public String getDefaultValue() {
            return "";
         }
      };

      Parameters() {
      }

      @Override
      public abstract String getParameterName();

      @Override
      public abstract String getDefaultValue();

      @Override
      public DataType getDataType() {
         return DataType.STRING;
      }

      @Override
      public Constraint[] getConstraints() {
         return null;
      }
   }
}
