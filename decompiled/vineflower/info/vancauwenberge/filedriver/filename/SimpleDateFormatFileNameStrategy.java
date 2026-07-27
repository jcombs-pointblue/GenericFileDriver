package info.vancauwenberge.filedriver.filename;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.Constraint;
import com.novell.nds.dirxml.driver.xds.DataType;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.RequiredConstraint;
import com.novell.nds.dirxml.driver.xds.XDSParameterException;
import info.vancauwenberge.filedriver.api.AbstractStrategy;
import info.vancauwenberge.filedriver.api.IDriver;
import info.vancauwenberge.filedriver.api.IFileNameStrategy;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.TimeZone;

public class SimpleDateFormatFileNameStrategy extends AbstractStrategy implements IFileNameStrategy {
   private String formatString;
   private TimeZone timeZone;

   @Override
   public void init(Trace trace, Map<String, Parameter> driverParams, IDriver driver) throws XDSParameterException {
      this.formatString = getStringValueFor(SimpleDateFormatFileNameStrategy.Parameters.DATE_NAME_FORMAT_STRING, driverParams);
      String strTimeZone = getStringValueFor(SimpleDateFormatFileNameStrategy.Parameters.DATE_NAME_TIMEZONE, driverParams);
      if ("".equals(strTimeZone)) {
         this.timeZone = TimeZone.getDefault();
      } else {
         this.timeZone = TimeZone.getTimeZone(strTimeZone);
      }
   }

   @Override
   public String getNewFileName(Map<String, String> record) {
      SimpleDateFormat formatter = new SimpleDateFormat(this.formatString);
      formatter.setTimeZone(this.timeZone);
      return formatter.format(new Date());
   }

   public static void main(String[] args) {
      SimpleDateFormatFileNameStrategy sdf = new SimpleDateFormatFileNameStrategy();
      HashMap<String, Parameter> map = new HashMap<>();
      map.put(
         SimpleDateFormatFileNameStrategy.Parameters.DATE_NAME_FORMAT_STRING.getParameterName(),
         new Parameter(
            SimpleDateFormatFileNameStrategy.Parameters.DATE_NAME_FORMAT_STRING.getParameterName(), "'NEWER'_'FILE'_yyyy-MM-dd_HH-mm-ss_SSS", DataType.STRING
         )
      );
      map.put(
         SimpleDateFormatFileNameStrategy.Parameters.DATE_NAME_TIMEZONE.getParameterName(),
         new Parameter(SimpleDateFormatFileNameStrategy.Parameters.DATE_NAME_TIMEZONE.getParameterName(), "GMT", DataType.STRING)
      );

      try {
         sdf.init(null, map, null);
      } catch (XDSParameterException e) {
         e.printStackTrace();
      }

      System.out.println(sdf.getNewFileName(null));
   }

   @Override
   public <E extends Enum<?> & AbstractStrategy.IStrategyParameters> Class<E> getParametersEnum() {
      return (Class<E>)SimpleDateFormatFileNameStrategy.Parameters.class;
   }

   private enum Parameters implements AbstractStrategy.IStrategyParameters {
      DATE_NAME_FORMAT_STRING {
         @Override
         public String getParameterName() {
            return "simpleDateNamer_FormatString";
         }

         @Override
         public String getDefaultValue() {
            return "'NEW'_'FILE'_yyyyMMdd-HHmmssSSS.'out'";
         }

         @Override
         public Constraint[] getConstraints() {
            return new Constraint[]{RequiredConstraint.REQUIRED};
         }
      },
      DATE_NAME_TIMEZONE {
         @Override
         public String getParameterName() {
            return "simpleDateNamer_TimeZone";
         }

         @Override
         public String getDefaultValue() {
            return "GMT";
         }

         @Override
         public Constraint[] getConstraints() {
            return null;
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
      public abstract Constraint[] getConstraints();
   }
}
