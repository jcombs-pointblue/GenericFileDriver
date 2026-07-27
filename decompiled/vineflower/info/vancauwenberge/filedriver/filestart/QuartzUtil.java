package info.vancauwenberge.filedriver.filestart;

import com.novell.nds.dirxml.driver.Trace;
import info.vancauwenberge.filedriver.api.ISubscriberShim;
import info.vancauwenberge.filedriver.util.Util;
import java.util.Date;
import java.util.Properties;
import java.util.UUID;
import org.quartz.CronScheduleBuilder;
import org.quartz.CronTrigger;
import org.quartz.JobBuilder;
import org.quartz.JobDataMap;
import org.quartz.JobDetail;
import org.quartz.Scheduler;
import org.quartz.SchedulerFactory;
import org.quartz.TriggerBuilder;
import org.quartz.impl.StdSchedulerFactory;

public class QuartzUtil {
   static Scheduler initQuartz(Trace trace, String cronExpression, ISubscriberShim subscriber, BasicNewFileDecider callabck) throws Exception {
      trace.trace("Initializing quartz for cron (if required)", 3);
      Scheduler cronScheduler = null;

      try {
         trace.trace("Using cron string " + cronExpression, 3);
         CronTrigger cronTrigger = (CronTrigger)TriggerBuilder.newTrigger()
            .withIdentity("GenFileDriverCrontrigger")
            .withSchedule(CronScheduleBuilder.cronSchedule(cronExpression))
            .build();
         Properties props = new Properties();
         props.put("org.quartz.scheduler.makeSchedulerThreadDaemon", "true");
         props.put("org.quartz.threadPool.makeThreadsDaemons", "true");
         props.put("org.quartz.threadPool.threadCount", "1");
         String uniqueId = UUID.randomUUID().toString();
         props.put("org.quartz.scheduler.instanceName", uniqueId);
         trace.trace("Creating Quartz schedular factory", 3);
         SchedulerFactory schFactory = new StdSchedulerFactory(props);
         cronScheduler = schFactory.getScheduler();
         cronScheduler.start();
         JobDataMap map = new JobDataMap();
         map.put("callback", subscriber);
         map.put("BasicNewFileDecider", callabck);
         trace.trace("Creating Quartz jobDetail", 3);
         JobDetail job = JobBuilder.newJob(ForceCloseJob.class).withIdentity("GenerifFileDriver_" + uniqueId).usingJobData(map).build();
         trace.trace("Scheduling Quartz cron job:", 3);
         cronScheduler.scheduleJob(job, cronTrigger);
         trace.trace("Cron will trigger first on: " + cronTrigger.getFireTimeAfter(new Date()), 3);
         return cronScheduler;
      } catch (Exception e) {
         trace.trace("Error initializing Quartz cron schedular:" + e.getClass() + "-" + e.getMessage(), 1);
         Util.printStackTrace(trace, e);
         throw e;
      }
   }
}
