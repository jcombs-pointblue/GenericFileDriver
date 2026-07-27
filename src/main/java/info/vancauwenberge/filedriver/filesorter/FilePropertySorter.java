package info.vancauwenberge.filedriver.filesorter;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.Constraint;
import com.novell.nds.dirxml.driver.xds.DataType;
import com.novell.nds.dirxml.driver.xds.EnumConstraint;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.XDSParameterException;
import info.vancauwenberge.filedriver.api.AbstractStrategy;
import info.vancauwenberge.filedriver.api.IFileSorterStrategy;
import info.vancauwenberge.filedriver.filepublisher.IPublisher;
import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public class FilePropertySorter extends AbstractStrategy implements IFileSorterStrategy {
   private Method fileSortMethod;
   private boolean fileSortOrderAsc = true;
   private Trace trace;
   private final Comparator<File> fileComparator = this.getFileComparator();

   public static List<String> getSortMethods() {
      Method[] methodes = File.class.getMethods();
      ArrayList<String> possibleMethods = new ArrayList<>();

      for (int i = 0; i < methodes.length; i++) {
         Method method = methodes[i];
         if (method.getParameterTypes().length == 0) {
            List<Class<?>> l = Arrays.asList(method.getReturnType().getInterfaces());
            if (l.contains(Comparable.class)
               || method.getReturnType().isPrimitive() && method.getReturnType() != void.class && method.getReturnType() != boolean.class) {
               possibleMethods.add(method.getName());
            }
         }
      }

      return possibleMethods;
   }

   @Override
   public File getFirstFile(File[] fileList) {
      if (fileList != null && fileList.length > 0) {
         this.trace.trace("getNextFile: found file(s)", 2);
         if (this.fileSortMethod != null && fileList.length > 1) {
            List<File> list = Arrays.asList(fileList);
            Collections.sort(list, this.fileComparator);
            return list.get(0);
         } else {
            return fileList[0];
         }
      } else {
         return null;
      }
   }

   @Override
   public void init(Trace trace, Map<String, Parameter> driverParams, IPublisher publisher) throws XDSParameterException {
      this.trace = trace;
      String fileSortMethodName = getStringValueFor(FilePropertySorter.Parameters.DRIVER_PARAM_FILE_SORT_METHOD, driverParams);
      List<String> possibleMethods = getSortMethods();
      if (possibleMethods.contains(fileSortMethodName)) {
         this.fileSortOrderAsc = getBoolValueFor(FilePropertySorter.Parameters.DRIVER_PARAM_FILE_SORT_ORDER_ASC, driverParams);

         try {
            this.fileSortMethod = File.class.getMethod(fileSortMethodName);
         } catch (SecurityException e) {
            this.throwXDSParameterException(trace, "fileSortMethodName cannot be called:" + e.getMessage());
         } catch (NoSuchMethodException e) {
            this.throwXDSParameterException(trace, "fileSortMethodName not found:" + e.getMessage());
         }
      } else if (this.fileSortMethod != null && !"".equals(this.fileSortMethod)) {
         this.throwXDSParameterException(
            trace, "fileSortMethode (" + fileSortMethodName + ") is not a valid method for the object File. Possible methodes are:" + possibleMethods
         );
      }
   }

   private void throwXDSParameterException(Trace trace, String message) throws XDSParameterException {
      trace.trace(message, 1);
      throw new XDSParameterException(message);
   }

   public Comparator<File> getFileComparator() {
      return new FilePropertySorter.SimpleFileComparator();
   }

   @Override
   public <E extends Enum<?> & AbstractStrategy.IStrategyParameters> Class<E> getParametersEnum() {
      return (Class<E>)FilePropertySorter.Parameters.class;
   }

   private enum Parameters implements AbstractStrategy.IStrategyParameters {
      DRIVER_PARAM_FILE_SORT_METHOD {
         @Override
         public String getParameterName() {
            return "fileSort_SortMethod";
         }

         @Override
         public String getDefaultValue() {
            return "";
         }

         @Override
         public DataType getDataType() {
            return DataType.STRING;
         }

         @Override
         public Constraint[] getConstraints() {
            EnumConstraint constraint = new EnumConstraint();
            List<String> possibleMethods = FilePropertySorter.getSortMethods();
            constraint.addLiterals(possibleMethods.toArray(new String[possibleMethods.size()]));
            return new Constraint[]{constraint};
         }
      },
      DRIVER_PARAM_FILE_SORT_ORDER_ASC {
         @Override
         public String getParameterName() {
            return "fileSort_SortOrderAsc";
         }

         @Override
         public String getDefaultValue() {
            return "";
         }

         @Override
         public DataType getDataType() {
            return DataType.BOOLEAN;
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
      public abstract DataType getDataType();

      @Override
      public abstract Constraint[] getConstraints();
   }

   public class SimpleFileComparator implements Comparator<File> {
      public int compare(File file1, File file2) {
         Comparable<Object> result1;
         try {
            result1 = (Comparable<Object>)FilePropertySorter.this.fileSortMethod.invoke(file1);
         } catch (Exception e) {
            throw new RuntimeException("Error trying to invoke " + FilePropertySorter.this.fileSortMethod.getName() + " on given file " + file1, e);
         }

         Comparable<Object> result2;
         try {
            result2 = (Comparable<Object>)FilePropertySorter.this.fileSortMethod.invoke(file2);
         } catch (Exception e) {
            throw new RuntimeException("Error trying to invoke " + FilePropertySorter.this.fileSortMethod.getName() + " on given file " + file2, e);
         }

         return FilePropertySorter.this.fileSortOrderAsc ? result1.compareTo(result2) : -result1.compareTo(result2);
      }
   }
}
