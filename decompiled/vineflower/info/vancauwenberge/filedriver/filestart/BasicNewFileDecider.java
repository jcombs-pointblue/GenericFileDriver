package info.vancauwenberge.filedriver.filestart;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.Constraint;
import com.novell.nds.dirxml.driver.xds.DataType;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.RangeConstraint;
import com.novell.nds.dirxml.driver.xds.StatusLevel;
import com.novell.nds.dirxml.driver.xds.StatusType;
import com.novell.nds.dirxml.driver.xds.XDSResultDocument;
import com.novell.nds.dirxml.driver.xds.util.StatusAttributes;
import com.novell.nds.dirxml.driver.xds.util.XDSUtil;
import info.vancauwenberge.filedriver.api.AbstractStrategy;
import info.vancauwenberge.filedriver.api.IDriver;
import info.vancauwenberge.filedriver.api.IFileStartStrategy;
import info.vancauwenberge.filedriver.api.IShutdown;
import info.vancauwenberge.filedriver.api.ISubscriberFileListener;
import info.vancauwenberge.filedriver.api.ISubscriberShim;
import info.vancauwenberge.filedriver.exception.WriteException;
import info.vancauwenberge.filedriver.util.Util;
import java.util.Map;
import org.quartz.Scheduler;

public class BasicNewFileDecider extends AbstractStrategy implements IFileStartStrategy, IShutdown, ISubscriberFileListener {
   private static final RangeConstraint positiveSecondsRange = new RangeConstraint(0L, 2147483L);
   private String fieldName;
   private int maxRecordCount = 0;
   private int maxFileAge = 0;
   private BasicNewFileDecider.MaxFileAgeMonitor maxFileAgeMonitor;
   private BasicNewFileDecider.InactivityMonitor fileInactivityMonitor;
   private int fileInactiveSaveInterval;
   private ISubscriberShim subscriber;
   private String cronExpression;
   private Scheduler cronScheduler = null;
   private Trace trace;

   @Override
   public void init(Trace trace, Map<String, Parameter> driverParams, IDriver driver) throws Exception {
      this.trace = trace;
      this.subscriber = driver.getSubscriber();
      this.subscriber.addFileListener(this);
      this.maxRecordCount = getIntValueFor(BasicNewFileDecider.Parameters.NEW_FILE_MAX_RECORDS, driverParams);
      this.maxFileAge = getIntValueFor(BasicNewFileDecider.Parameters.NEW_FILE_MAX_FILE_AGE, driverParams) * 1000;
      this.fileInactiveSaveInterval = getIntValueFor(BasicNewFileDecider.Parameters.NEW_FILE_INACTIVE_SAVE_INTERVAL, driverParams) * 1000;
      this.cronExpression = getStringValueFor(BasicNewFileDecider.Parameters.NEW_FILE_CRON_EXPRESSION, driverParams);
      this.fieldName = getStringValueFor(BasicNewFileDecider.Parameters.NEW_FILE_FIELD, driverParams);
      this.initQuartz();
      if (this.fileInactiveSaveInterval > 0) {
         if (this.maxFileAge == 0 | this.fileInactiveSaveInterval < this.maxFileAge) {
            this.fileInactivityMonitor = new BasicNewFileDecider.InactivityMonitor();
            this.fileInactivityMonitor.start();
         } else {
            trace.trace(
               "Warn: file inactivity monitor set but not used since fileInactiveSaveInterval("
                  + this.fileInactiveSaveInterval
                  + ") > maxFileAge("
                  + this.maxFileAge
                  + ")",
               1
            );
         }
      }

      if (trace.getTraceLevel() >= 3) {
         trace.trace("Initialization completed:", 3);
         trace.trace(" MaxRecordCount:" + this.maxRecordCount + (this.maxRecordCount == 0 ? "(disabled)" : "(enabled)"), 3);
         trace.trace(" maxFileAge:" + this.maxFileAge + (this.maxFileAge == 0 ? "(disabled)" : "(enabled)"), 3);
         trace.trace(" fileInactiveSaveInterval:" + this.fileInactiveSaveInterval + (this.fileInactivityMonitor == null ? "(disabled)" : "(enabled)"), 3);
         trace.trace(" cronExpression:" + this.cronExpression, 3);
         trace.trace(" fieldName:" + this.fieldName, 3);
      }
   }

   private void initQuartz() throws Exception {
      if (this.cronScheduler == null) {
         if (this.cronExpression != null && !"".equals(this.cronExpression.trim())) {
            this.cronScheduler = QuartzUtil.initQuartz(this.trace, this.cronExpression.trim(), this.subscriber, this);
         } else {
            this.trace.trace("No cron string defined. Skipping Quartz.", 3);
         }
      }
   }

   @Override
   public boolean requiresNewFile(Map<String, String> record) {
      this.trace.trace("requiresNewFile?", 3);
      synchronized (this.subscriber.getFileLock()) {
         if (this.subscriber.getCurrentFileRecordCount() <= 0) {
            this.trace.trace("No records have been written yet to the file.", 3);
            return true;
         }

         String value = record.get(this.fieldName);
         if (value != null) {
            if ("true".equals(value)) {
               this.trace.trace("Closing file after setting '" + this.fieldName + "' to 'true'.", 3);
               return true;
            } else {
               this.trace.trace("Not closing file after explicit setting of '" + this.fieldName + "' to NOT 'true'.", 3);
               return false;
            }
         } else if (this.maxRecordCount != 0 && this.subscriber.getCurrentFileRecordCount() >= this.maxRecordCount) {
            this.trace.trace("Closing file after " + this.maxRecordCount + " records have been added.", 3);
            return true;
         } else {
            this.trace.trace("Not required to close the file.", 3);
            return false;
         }
      }
   }

   public String getCronExpression() {
      return this.cronExpression;
   }

   @Override
   public void onShutdown(XDSResultDocument reasonXML) {
      this.subscriber.removeFileListener(this);
      if (this.maxFileAgeMonitor != null) {
         this.maxFileAgeMonitor.killMonitor();
      }

      if (this.fileInactivityMonitor != null) {
         this.fileInactivityMonitor.killMonitor();
      }

      if (this.cronScheduler != null) {
         try {
            this.cronScheduler.shutdown();
         } catch (Exception e) {
            StatusAttributes attrs = StatusAttributes.factory(StatusLevel.FATAL, StatusType.DRIVER_STATUS, null);
            XDSUtil.appendStatus(reasonXML, attrs, null, e, true, null);
            Util.printStackTrace(new Trace(""), e);
         }
      }
   }

   @Override
   public <E extends Enum<?> & AbstractStrategy.IStrategyParameters> Class<E> getParametersEnum() {
      return (Class<E>)BasicNewFileDecider.Parameters.class;
   }

   @Override
   public void afterFileOpened(ISubscriberFileListener.FileEvent event) {
      if (this.maxFileAge > 0) {
         if (this.maxFileAgeMonitor != null) {
            this.maxFileAgeMonitor.killMonitor();
         }

         this.maxFileAgeMonitor = new BasicNewFileDecider.MaxFileAgeMonitor();
         this.maxFileAgeMonitor.start();
      }
   }

   @Override
   public void afterFileClose(ISubscriberFileListener.FileEvent event) {
      if (this.maxFileAgeMonitor != null) {
         this.maxFileAgeMonitor.killMonitor();
      }
   }

   @Override
   public void afterRecordAdded(ISubscriberFileListener.FileEvent event) {
      if (this.maxRecordCount != 0 && this.subscriber.getCurrentFileRecordCount() >= this.maxRecordCount) {
         this.trace.trace(this.maxRecordCount + " records have been added. Trying to close the file.", 3);

         try {
            if (this.subscriber.finishFile()) {
               this.trace.trace("Closed file after " + this.maxRecordCount + " records have been added.", 3);
            }
         } catch (WriteException e) {
            Util.printStackTrace(this.trace, e);
         }
      }
   }

   @Override
   public void beforeRecordAdded(ISubscriberFileListener.FileEvent event) {
      if (this.fileInactivityMonitor != null) {
         this.fileInactivityMonitor.notifyActivity();
      }
   }

   private class InactivityMonitor extends Thread {
      boolean keepRunning = true;

      public InactivityMonitor() {
         this.setDaemon(true);
         this.setName("InactivityMonitor");
      }

      @Override
      public void run() {
         BasicNewFileDecider.this.trace.trace("InactivityMonitor - Starting.", 3);
         synchronized (BasicNewFileDecider.this.subscriber.getFileLock()) {
            while (this.keepRunning) {
               try {
                  BasicNewFileDecider.this.trace
                     .trace("InactivityMonitor - Waiting for " + BasicNewFileDecider.this.fileInactiveSaveInterval / 1000 + " seconds of inactivity.", 3);
                  BasicNewFileDecider.this.subscriber.getFileLock().wait(BasicNewFileDecider.this.fileInactiveSaveInterval);
                  BasicNewFileDecider.this.trace
                     .trace("InactivityMonitor - Awake after " + BasicNewFileDecider.this.fileInactiveSaveInterval / 1000 + " seconds of inactivity.", 3);
                  if (this.keepRunning && BasicNewFileDecider.this.subscriber.finishFile()) {
                     BasicNewFileDecider.this.trace
                        .trace(
                           "InactivityMonitor - Closed file after " + BasicNewFileDecider.this.fileInactiveSaveInterval / 1000 + " seconds of inactivity.", 3
                        );
                  }
               } catch (InterruptedException e) {
                  BasicNewFileDecider.this.trace.trace("InactivityMonitor - Interupted", 3);
               } catch (WriteException e) {
                  BasicNewFileDecider.this.trace.trace("InactivityMonitor - Unable to close file:" + e.getMessage(), 1);
                  Util.printStackTrace(BasicNewFileDecider.this.trace, e);
               }
            }
         }
      }

      public void notifyActivity() {
         this.interrupt();
      }

      public void killMonitor() {
         this.keepRunning = false;
         this.interrupt();
      }
   }

   private class MaxFileAgeMonitor extends Thread {
      public MaxFileAgeMonitor() {
         this.setDaemon(true);
         this.setName("MaxFileAgeMonitor");
      }

      @Override
      public void run() {
         BasicNewFileDecider.this.trace.trace("MaxFileAgeMonitor - Starting.", 3);
         synchronized (BasicNewFileDecider.this.subscriber.getFileLock()) {
            try {
               BasicNewFileDecider.this.trace
                  .trace("MaxFileAgeMonitor - Waiting for " + BasicNewFileDecider.this.maxFileAge / 1000 + " seconds after cration.", 3);
               BasicNewFileDecider.this.subscriber.getFileLock().wait(BasicNewFileDecider.this.maxFileAge);
               BasicNewFileDecider.this.trace
                  .trace("MaxFileAgeMonitor - Awake after " + BasicNewFileDecider.this.maxFileAge / 1000 + " seconds after cration.", 3);
               if (BasicNewFileDecider.this.subscriber.finishFile()) {
                  BasicNewFileDecider.this.trace
                     .trace("MaxFileAgeMonitor - Closed file after " + BasicNewFileDecider.this.maxFileAge / 1000 + " seconds of creation.", 3);
               }
            } catch (InterruptedException e) {
               BasicNewFileDecider.this.trace.trace("MaxFileAgeMonitor - Interupted", 3);
            } catch (WriteException e) {
               BasicNewFileDecider.this.trace.trace("MaxFileAgeMonitor - Unable to close file:" + e.getMessage(), 1);
               Util.printStackTrace(BasicNewFileDecider.this.trace, e);
            }
         }

         BasicNewFileDecider.this.trace.trace("MaxFileAgeMonitor - Stopped.", 3);
      }

      public void killMonitor() {
         synchronized (this) {
            this.interrupt();
         }
      }
   }

   private enum Parameters implements AbstractStrategy.IStrategyParameters {
      NEW_FILE_MAX_RECORDS {
         @Override
         public String getParameterName() {
            return "newFile_MaxRecords";
         }

         @Override
         public String getDefaultValue() {
            return "100";
         }

         @Override
         public DataType getDataType() {
            return DataType.INT;
         }

         @Override
         public Constraint[] getConstraints() {
            return new Constraint[]{RangeConstraint.NON_NEGATIVE};
         }
      },
      NEW_FILE_MAX_FILE_AGE {
         @Override
         public String getParameterName() {
            return "newFile_MaxFileAge";
         }

         @Override
         public String getDefaultValue() {
            return "60";
         }

         @Override
         public DataType getDataType() {
            return DataType.INT;
         }

         @Override
         public Constraint[] getConstraints() {
            return new Constraint[]{BasicNewFileDecider.positiveSecondsRange};
         }
      },
      NEW_FILE_INACTIVE_SAVE_INTERVAL {
         @Override
         public String getParameterName() {
            return "newFile_InactiveSaveInterval";
         }

         @Override
         public String getDefaultValue() {
            return "0";
         }

         @Override
         public DataType getDataType() {
            return DataType.INT;
         }

         @Override
         public Constraint[] getConstraints() {
            return new Constraint[]{BasicNewFileDecider.positiveSecondsRange};
         }
      },
      NEW_FILE_CRON_EXPRESSION {
         @Override
         public String getParameterName() {
            return "newFile_CronExpression";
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
            return null;
         }
      },
      NEW_FILE_FIELD {
         @Override
         public String getParameterName() {
            return "newFile_FieldName";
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
}
