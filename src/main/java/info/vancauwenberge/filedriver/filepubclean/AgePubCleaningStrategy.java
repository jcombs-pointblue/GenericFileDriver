package info.vancauwenberge.filedriver.filepubclean;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.Constraint;
import com.novell.nds.dirxml.driver.xds.DataType;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.RangeConstraint;
import com.novell.nds.dirxml.driver.xds.XDSResultDocument;
import info.vancauwenberge.filedriver.api.AbstractStrategy;
import info.vancauwenberge.filedriver.api.IPubFileCleanStrategy;
import info.vancauwenberge.filedriver.api.IShutdown;
import info.vancauwenberge.filedriver.filepublisher.IPublisher;
import info.vancauwenberge.filedriver.util.Util;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FilenameFilter;
import java.io.RandomAccessFile;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.util.Calendar;
import java.util.Date;
import java.util.Map;

public class AgePubCleaningStrategy extends AbstractStrategy implements IPubFileCleanStrategy, IShutdown {
   private final Object lock = new Object();
   private Thread runningThread = null;
   private long testIntervalInSeconds = 0L;
   private int ageInSeconds = 0;
   private IPublisher publisher;
   private Trace trace;

   @Override
   public void init(Trace trace, Map<String, Parameter> driverParams, IPublisher publisher) throws Exception {
      this.publisher = publisher;
      this.trace = trace;
      long tmpAgeInSeconds = getLongValueFor(AgePubCleaningStrategy.Parameters.AGE_NUMBER, driverParams)
         * getLongValueFor(AgePubCleaningStrategy.Parameters.AGE_UNITS, driverParams);
      this.testIntervalInSeconds = getLongValueFor(AgePubCleaningStrategy.Parameters.TEST_INTERVAL, driverParams)
         * getLongValueFor(AgePubCleaningStrategy.Parameters.TEST_INTERVAL_UNIT, driverParams);
      if (this.testIntervalInSeconds <= 0L) {
         this.testIntervalInSeconds = Integer.parseInt(AgePubCleaningStrategy.Parameters.TEST_INTERVAL.getDefaultValue())
            * Integer.parseInt(AgePubCleaningStrategy.Parameters.TEST_INTERVAL_UNIT.getDefaultValue());
         trace.trace("Invalid value for the testinterval. Using default of " + this.testIntervalInSeconds, 1);
      }

      if (tmpAgeInSeconds < 0L) {
         tmpAgeInSeconds = Integer.parseInt(AgePubCleaningStrategy.Parameters.AGE_NUMBER.getDefaultValue())
            * Integer.parseInt(AgePubCleaningStrategy.Parameters.AGE_UNITS.getDefaultValue());
         trace.trace("Invalid value for the testinterval. Use '0' if you want to disable the age test. Using default of " + tmpAgeInSeconds, 1);
      }

      if (tmpAgeInSeconds > 2147483647L) {
         tmpAgeInSeconds = Integer.parseInt(AgePubCleaningStrategy.Parameters.AGE_NUMBER.getDefaultValue())
            * Integer.parseInt(AgePubCleaningStrategy.Parameters.AGE_UNITS.getDefaultValue());
         trace.trace("Invalid value for the testinterval. Using default of " + tmpAgeInSeconds, 1);
      }

      this.ageInSeconds = (int)(-tmpAgeInSeconds);
      this.start();
   }

   private boolean isLocked(File f) {
      FileChannel channel = null;
      FileLock theLock = null;

      try {
         channel = new RandomAccessFile(f, "rw").getChannel();
         theLock = channel.tryLock();
         if (theLock == null) {
            this.trace.trace("File is locked. Will try again later:" + f.getName(), 2);
            return true;
         } else {
            theLock.release();
            channel.close();
            return false;
         }
      } catch (FileNotFoundException e) {
         try {
            if (theLock != null) {
               theLock.release();
            }

            if (channel != null) {
               channel.close();
            }
         } catch (Exception var7) {
         }

         this.trace.trace("File is locked. Will try again later:" + f.getName(), 2);
         return true;
      } catch (Exception e) {
         try {
            if (theLock != null) {
               theLock.release();
            }

            if (channel != null) {
               channel.close();
            }
         } catch (Exception var6) {
         }

         Util.printStackTrace(this.trace, e);
         return true;
      }
   }

   private void deleteFiles(File file) {
      if (file.isDirectory()) {
         this.trace.trace("Deleting folder contents of " + file.getName(), 2);
         File[] var5;
         int var4 = (var5 = file.listFiles()).length;

         for (int var3 = 0; var3 < var4; var3++) {
            File f = var5[var3];
            this.deleteFiles(f);
         }
      }

      this.trace.trace("Deleting " + file.getName(), 2);
      if (!file.isDirectory() && this.isLocked(file)) {
         this.trace.trace("Unable to delete locked file:" + file.getName(), 2);
      } else {
         try {
            Files.delete(file.toPath());
         } catch (Exception e) {
            this.trace.trace("Exception while deleting file " + file.getName(), 0);
            Util.printStackTrace(this.trace, e);
         }
      }
   }

   private File[] getFileList() {
      String publisherDir = this.publisher.getWorkDir();
      this.trace.trace("AgePubCleaningStrategy.getFileList start (" + publisherDir + ")", 3);

      try {
         File f = new File(publisherDir);
         String[] fileList = f.list(this.getFileFilter());
         if (fileList != null && fileList.length > 0) {
            File[] files = new File[fileList.length];

            for (int i = 0; i < fileList.length; i++) {
               String fileName = fileList[i];
               files[i] = new File(publisherDir, fileName);
            }

            return files;
         }

         this.trace.trace("FileList is null. Nothing to do.", 2);
      } finally {
         this.trace.trace("AgePubCleaningStrategy.getFileList done", 3);
      }

      return null;
   }

   private FilenameFilter getFileFilter() {
      Calendar calc = Calendar.getInstance();
      calc.add(13, this.ageInSeconds);
      if (this.trace.getTraceLevel() >= 2) {
         this.trace.trace("Current date: " + new Date(), 2);
         this.trace.trace("Searching for files last modified before: " + calc.getTime(), 2);
      }

      return new AgePubCleaningStrategy.RegExpFileFilter(this.trace, calc.getTimeInMillis());
   }

   private void start() {
      synchronized (this.lock) {
         this.runningThread = new Thread() {
            @Override
            public void run() {
               synchronized (AgePubCleaningStrategy.this.lock) {
                  while (true) {
                     try {
                        AgePubCleaningStrategy.this.lock.wait(AgePubCleaningStrategy.this.testIntervalInSeconds * 1000L);
                     } catch (InterruptedException e) {
                        return;
                     }

                     if (this.isInterrupted()) {
                        return;
                     }

                     File[] files = AgePubCleaningStrategy.this.getFileList();
                     if (files != null) {
                        for (int i = 0; i < files.length; i++) {
                           AgePubCleaningStrategy.this.deleteFiles(files[i]);
                        }
                     }
                  }
               }
            }
         };
         this.runningThread.setDaemon(true);
         this.runningThread.setPriority(1);
         this.runningThread.setName("AgePubCleaningThread");
         this.runningThread.start();
      }
   }

   @Override
   public <E extends Enum<?> & AbstractStrategy.IStrategyParameters> Class<E> getParametersEnum() {
      return (Class<E>)AgePubCleaningStrategy.Parameters.class;
   }

   @Override
   public void onShutdown(XDSResultDocument reasonXML) {
      synchronized (this.lock) {
         if (this.runningThread != null) {
            this.runningThread.interrupt();
         }
      }
   }

   @Override
   public void onPreFile(File f) {
   }

   @Override
   public void onPostFile(File f) {
   }

   private enum Parameters implements AbstractStrategy.IStrategyParameters {
      AGE_NUMBER {
         @Override
         public String getParameterName() {
            return "pubclean_age_number";
         }

         @Override
         public String getDefaultValue() {
            return "1";
         }
      },
      AGE_UNITS {
         @Override
         public String getParameterName() {
            return "pubclean_age_unit";
         }

         @Override
         public String getDefaultValue() {
            return "2592000";
         }
      },
      TEST_INTERVAL {
         @Override
         public String getParameterName() {
            return "pubclean_age_test_interval_number";
         }

         @Override
         public String getDefaultValue() {
            return "1";
         }
      },
      TEST_INTERVAL_UNIT {
         @Override
         public String getParameterName() {
            return "pubclean_age_test_interval_unit";
         }

         @Override
         public String getDefaultValue() {
            return "3600";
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
         return DataType.LONG;
      }

      @Override
      public Constraint[] getConstraints() {
         return new Constraint[]{RangeConstraint.POSITIVE};
      }
   }

   private class RegExpFileFilter implements FilenameFilter {
      private final Trace trace;
      private long maxAge;

      public RegExpFileFilter(Trace trace, long maxAge) {
         this.trace = trace;
         this.maxAge = maxAge;
      }

      @Override
      public boolean accept(File dir, String name) {
         File f = new File(dir, name);
         if (f.equals(AgePubCleaningStrategy.this.publisher.getCurrentFile())) {
            return false;
         }

         if (f.isDirectory()) {
            if (f.lastModified() < this.maxAge) {
               this.trace.trace("Marked '" + name + "' for deletion: last modified is " + new Date(f.lastModified()), 2);
               return true;
            } else {
               this.trace.trace("Not marked for deletion (" + name + "): last modified is " + new Date(f.lastModified()), 2);
               return false;
            }
         } else {
            return false;
         }
      }
   }
}
