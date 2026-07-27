package info.vancauwenberge.filedriver.api;

import com.novell.nds.dirxml.driver.xds.Constraint;
import com.novell.nds.dirxml.driver.xds.DataType;
import com.novell.nds.dirxml.driver.xds.Parameter;
import java.util.HashMap;
import java.util.Map;

public abstract class AbstractStrategy implements IStrategy {
   public static String getStringValueFor(AbstractStrategy.IStrategyParameters paramDef, Map<String, Parameter> subParams) {
      return subParams.get(paramDef.getParameterName()).toString();
   }

   public static boolean getBoolValueFor(AbstractStrategy.IStrategyParameters paramDef, Map<String, Parameter> subParams) {
      return subParams.get(paramDef.getParameterName()).toBoolean();
   }

   public static int getIntValueFor(AbstractStrategy.IStrategyParameters paramDef, Map<String, Parameter> subParams) {
      return subParams.get(paramDef.getParameterName()).toInteger();
   }

   public static long getLongValueFor(AbstractStrategy.IStrategyParameters paramDef, Map<String, Parameter> subParams) {
      return subParams.get(paramDef.getParameterName()).toLong();
   }

   private <E extends Enum<?> & AbstractStrategy.IStrategyParameters> Map<String, Parameter> getIDMParameters(Class<E> parameters) {
      Enum[] values = parameters.getEnumConstants();
      Map<String, Parameter> result = new HashMap<>(values.length);
      Enum[] var7 = values;
      int var6 = values.length;

      for (int var5 = 0; var5 < var6; var5++) {
         E aParameter = (E)var7[var5];
         Parameter param = new Parameter(aParameter.getParameterName(), aParameter.getDefaultValue(), aParameter.getDataType());
         Constraint[] cons = aParameter.getConstraints();
         if (cons != null) {
            Constraint[] var13 = cons;
            int var12 = cons.length;

            for (int var11 = 0; var11 < var12; var11++) {
               Constraint constraint = var13[var11];
               param.add(constraint);
            }
         }

         result.put(aParameter.getParameterName(), param);
      }

      return result;
   }

   @Override
   public Map<String, Parameter> getParameterDefinitions() {
      return this.getIDMParameters(this.getParametersEnum());
   }

   public abstract <E extends Enum<?> & AbstractStrategy.IStrategyParameters> Class<E> getParametersEnum();

   public interface IStrategyParameters {
      String getParameterName();

      String getDefaultValue();

      DataType getDataType();

      Constraint[] getConstraints();
   }
}
