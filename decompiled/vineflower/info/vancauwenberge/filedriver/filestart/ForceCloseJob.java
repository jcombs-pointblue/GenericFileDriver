package info.vancauwenberge.filedriver.filestart;

import com.novell.nds.dirxml.driver.Trace;
import info.vancauwenberge.filedriver.api.ISubscriberShim;
import info.vancauwenberge.filedriver.exception.WriteException;
import info.vancauwenberge.filedriver.util.Util;
import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;

public class ForceCloseJob implements Job {
   public static final String JOBMAP_SUBSCRIBER = "callback";
   public static final String JOBMAP_BASICNEWFILEDECIDER = "BasicNewFileDecider";

   public void execute(JobExecutionContext arg0) throws JobExecutionException {
      Trace trace = new Trace("CronJob");
      trace.trace("Cron triggered.");

      try {
         ISubscriberShim subscriberShim = (ISubscriberShim)arg0.getJobDetail().getJobDataMap().get("callback");
         BasicNewFileDecider master = (BasicNewFileDecider)arg0.getJobDetail().getJobDataMap().get("BasicNewFileDecider");
         trace.trace("Cron executing");

         try {
            if (subscriberShim.finishFile()) {
               trace.trace("Closed file due to cron " + master.getCronExpression());
            }
         } catch (WriteException e) {
            trace.trace("Unable to close file:" + e.getMessage());
            Util.printStackTrace(trace, e);
         }
      } catch (RuntimeException e) {
         Util.printStackTrace(trace, e);
         throw e;
      }

      trace.trace("Cron finished.", 3);
   }
}
