package info.vancauwenberge.filedriver.filename;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.Constraint;
import com.novell.nds.dirxml.driver.xds.DataType;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.RequiredConstraint;
import com.novell.soa.script.mozilla.javascript.Context;
import info.vancauwenberge.filedriver.api.AbstractStrategy;
import info.vancauwenberge.filedriver.api.IDriver;
import info.vancauwenberge.filedriver.api.IFileNameStrategy;
import java.util.Map;

public class EcmaScriptFileNameStrategy extends AbstractStrategy implements IFileNameStrategy {
   private String ecmaScript;
   private IDriver driver;
   private Trace trace;

   @Override
   public void init(Trace trace, Map<String, Parameter> driverParams, IDriver driver) throws Exception {
      this.trace = trace;
      this.ecmaScript = getStringValueFor(EcmaScriptFileNameStrategy.Parameters.SCRIPT, driverParams);
      this.driver = driver;
   }

   @Override
   public String getNewFileName(Map<String, String> record) {
      Object result = this.driver
         .getEcmaBuilder()
         .evaluateEcmaWithParams(this.trace, record, this.ecmaScript, EcmaScriptFileNameStrategy.Parameters.SCRIPT.getParameterName());
      return Context.toString(result);
   }

   @Override
   public <E extends Enum<?> & AbstractStrategy.IStrategyParameters> Class<E> getParametersEnum() {
      return (Class<E>)EcmaScriptFileNameStrategy.Parameters.class;
   }

   private enum Parameters implements AbstractStrategy.IStrategyParameters {
      SCRIPT {
         @Override
         public String getParameterName() {
            return "ecmaNamer_script.js";
         }

         @Override
         public String getDefaultValue() {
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
      public Constraint[] getConstraints() {
         return new Constraint[]{RequiredConstraint.REQUIRED};
      }
   }
}
