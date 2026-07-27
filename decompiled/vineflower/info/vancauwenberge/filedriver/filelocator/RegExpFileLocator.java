package info.vancauwenberge.filedriver.filelocator;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.Constraint;
import com.novell.nds.dirxml.driver.xds.DataType;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.XDSParameterException;
import info.vancauwenberge.filedriver.api.AbstractStrategy;
import info.vancauwenberge.filedriver.api.IFileLocatorStrategy;
import info.vancauwenberge.filedriver.filepublisher.IPublisher;
import info.vancauwenberge.filedriver.util.Util;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FilenameFilter;
import java.io.RandomAccessFile;
import java.lang.reflect.Field;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RegExpFileLocator extends AbstractStrategy implements IFileLocatorStrategy {
   private String sourceFolder;
   private Matcher regExpMatcher = null;
   private Trace trace;
   private FilenameFilter filter;

   @Override
   public File[] getFileList() {
      this.trace.trace("getFileList start (" + this.sourceFolder + ")", 3);
      File f = new File(this.sourceFolder);
      String[] fileList = f.list(this.filter);
      if (fileList != null && fileList.length > 0) {
         File[] files = new File[fileList.length];

         for (int i = 0; i < fileList.length; i++) {
            String fileName = fileList[i];
            files[i] = new File(this.sourceFolder, fileName);
         }

         this.trace.trace("getFileList done", 3);
         return files;
      } else {
         if (fileList == null) {
            this.trace.trace("FileList is null. Will try again in next polling cycle.", 1);
         }

         this.trace.trace("getFileList done", 3);
         return null;
      }
   }

   public FilenameFilter getFileFilter() {
      return new RegExpFileLocator.RegExpFileFilter();
   }

   @Override
   public void init(Trace trace, Map<String, Parameter> driverParams, IPublisher publisher) throws XDSParameterException {
      this.trace = trace;
      this.sourceFolder = getStringValueFor(RegExpFileLocator.Parameters.DRIVER_PARAM_SOURCE_FOLDER, driverParams);
      String regExpString = getStringValueFor(RegExpFileLocator.Parameters.DRIVER_PARAM_REGEXP, driverParams);
      if (regExpString != null && !"".equals(regExpString)) {
         this.regExpMatcher = Pattern.compile(regExpString).matcher("");
      }

      if (this.sourceFolder == null | this.regExpMatcher == null) {
         this.throwXDSParameterException(trace, "Sourcefolder nor regexp can be null.");
      }

      trace.trace("init:" + this.sourceFolder + " - " + this.regExpMatcher);
      File f = new File(this.sourceFolder);
      if (!f.exists()) {
         trace.trace("Creating source folder.", 2);
         f.mkdirs();
      }

      if (!f.isDirectory()) {
         this.throwXDSParameterException(trace, "Sourcefolder is not a directory.");
      }

      this.filter = this.getFileFilter();
   }

   private void throwXDSParameterException(Trace trace, String message) throws XDSParameterException {
      trace.trace(message, 1);
      throw new XDSParameterException(message);
   }

   public static void main(String[] args) {
      Field[] fields = File.class.getFields();
      Field[] var5 = fields;
      int var4 = fields.length;

      for (int var3 = 0; var3 < var4; var3++) {
         Field field = var5[var3];
         System.out.println(field.getName() + ":" + field.getType() + " - " + field.isAccessible());
      }

      try {
         System.out.println(new RegExpFileLocator().getParameterDefinitions());
      } catch (SecurityException e) {
         e.printStackTrace();
      }
   }

   @Override
   public <E extends Enum<?> & AbstractStrategy.IStrategyParameters> Class<E> getParametersEnum() {
      return (Class<E>)RegExpFileLocator.Parameters.class;
   }

   private enum Parameters implements AbstractStrategy.IStrategyParameters {
      DRIVER_PARAM_SOURCE_FOLDER {
         @Override
         public String getParameterName() {
            return "regExp-sourceFolder";
         }

         @Override
         public String getDefaultValue() {
            return "/opt/novell";
         }
      },
      DRIVER_PARAM_REGEXP {
         @Override
         public String getParameterName() {
            return "regExp-regExp";
         }

         @Override
         public String getDefaultValue() {
            return ".*";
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

   public class RegExpFileFilter implements FilenameFilter {
      @Override
      public boolean accept(File dir, String name) {
         RegExpFileLocator.this.regExpMatcher.reset(name);
         if (!RegExpFileLocator.this.regExpMatcher.matches()) {
            RegExpFileLocator.this.trace.trace("File does not match regexp, ignored:" + name, 2);
            return false;
         }

         RegExpFileLocator.this.trace.trace("File matches regexp:" + name, 2);
         File actualFile = new File(dir, name);
         if (actualFile.isDirectory()) {
            RegExpFileLocator.this.trace.trace("File is a folder, ignored:" + name, 2);
            return false;
         }

         FileChannel channel = null;
         FileLock theLock = null;
         RandomAccessFile raFileStream = null;

         try {
            raFileStream = new RandomAccessFile(actualFile, "rw");
            channel = raFileStream.getChannel();
            theLock = channel.tryLock();
            if (theLock == null) {
               RegExpFileLocator.this.trace.trace("File is locked, ignored:" + name, 2);
               return false;
            }
         } catch (FileNotFoundException e) {
            RegExpFileLocator.this.trace.trace("File is locked, ignored:" + name, 2);
            return false;
         } catch (Exception e) {
            Util.printStackTrace(RegExpFileLocator.this.trace, e);
            return false;
         } finally {
            if (theLock != null) {
               try {
                  theLock.release();
               } catch (Exception var30) {
               }
            }

            if (channel != null) {
               try {
                  channel.close();
               } catch (Exception var29) {
               }
            }

            if (raFileStream != null) {
               try {
                  raFileStream.close();
               } catch (Exception var28) {
               }
            }
         }

         return true;
      }
   }
}
