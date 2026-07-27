package info.vancauwenberge.filedriver.filepostprocess;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.Constraint;
import com.novell.nds.dirxml.driver.xds.DataType;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.RangeConstraint;
import info.vancauwenberge.filedriver.api.AbstractStrategy;
import info.vancauwenberge.filedriver.api.IDriver;
import info.vancauwenberge.filedriver.api.IPostProcessStrategy;
import info.vancauwenberge.filedriver.filereader.csv.CSVFileParser;
import info.vancauwenberge.filedriver.shim.ConnectionInfo;
import info.vancauwenberge.filedriver.util.Util;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public class ExternalExec extends AbstractStrategy implements IPostProcessStrategy {
   private ProcessBuilder pb = null;
   private List<String> commandAndParams = null;
   private Trace trace;
   private int maxWaitTime;
   private ConnectionInfo connectioninfo;
   private String userNameTriggerLine;
   private String passwordTriggerLine;
   private String connectURLTriggerLine;

   @Override
   public void init(Trace trace, Map<String, Parameter> driverParams, IDriver driver) throws Exception {
      this.trace = trace;
      this.connectioninfo = driver.getSubscriber().getConnectionInfo();
      this.maxWaitTime = getIntValueFor(ExternalExec.Parameters.EXTERNALEXEC_MAXWAITTIMESECONDS, driverParams);
      String command = getStringValueFor(ExternalExec.Parameters.EXTERNALEXEC_COMMAND, driverParams);
      if (!"".equals(command)) {
         this.commandAndParams = new ArrayList<>();
         CSVFileParser parser = new CSVFileParser(' ', new String[0], true, false, false);
         parser.resetParser();
         parser.doParse(new StringReader(command));
         Map<String, String> fields = parser.getQueue().getNextRecord();

         for (int i = 0; i < fields.size(); i++) {
            String value = fields.get("field" + i);
            if (!"".equals(value)) {
               this.commandAndParams.add(value);
            }
         }

         this.pb = new ProcessBuilder();
         this.pb.redirectErrorStream(true);
         String workDir = getStringValueFor(ExternalExec.Parameters.EXTERNALEXEC_WORKDIR, driverParams);
         if (!"".equals(workDir)) {
            File workdirFile = new File(workDir);
            if (!workdirFile.isDirectory()) {
               throw new IllegalArgumentException("The workdirectory is not a directory.");
            }

            this.pb.directory(workdirFile);
         }

         this.userNameTriggerLine = getStringValueFor(ExternalExec.Parameters.EXTERNALEXEC_USERNAMETRIGGER, driverParams);
         if (this.userNameTriggerLine != null && this.userNameTriggerLine.equals("")) {
            this.userNameTriggerLine = null;
         }

         this.passwordTriggerLine = getStringValueFor(ExternalExec.Parameters.EXTERNALEXEC_PASSWORDTRIGGER, driverParams);
         if (this.passwordTriggerLine != null && this.passwordTriggerLine.equals("")) {
            this.passwordTriggerLine = null;
         }

         this.connectURLTriggerLine = getStringValueFor(ExternalExec.Parameters.EXTERNALEXEC_CONNECTURLTRIGGER, driverParams);
         if (this.connectURLTriggerLine != null && this.connectURLTriggerLine.equals("")) {
            this.connectURLTriggerLine = null;
         }

         if (trace.getTraceLevel() >= 3) {
            trace.trace("Initialization completed:", 3);
            trace.trace("Post processes environment: " + this.pb.environment(), 3);
            trace.trace("Post processes command and arguments: " + this.commandAndParams, 3);
            trace.trace("Post processes workDir: " + workDir, 3);
            trace.trace("Post processes max process wait time: " + this.maxWaitTime, 3);
         }
      }
   }

   @Override
   public void doPostProcess(File result) {
      try {
         if (this.pb != null) {
            String fileName = result.getName();
            String filePath = result.getCanonicalPath();
            File parentPathFile = result.getParentFile();
            String parentPath = parentPathFile.getCanonicalPath();
            List<String> commands = new ArrayList<>(this.commandAndParams.size());

            for (String aCmd : this.commandAndParams) {
               String thisValue = aCmd.replace("$PARENTPATH$", parentPath).replace("$FILENAME$", fileName).replace("$FILEPATH$", filePath);
               if (this.connectioninfo != null) {
                  thisValue = thisValue.replace("$CONNECTUSER$", this.connectioninfo.getUserName())
                     .replace("$CONNECTPASSWORD$", this.connectioninfo.getPassword())
                     .replace("$CONNECTURL$", this.connectioninfo.getConnectURL());
               }

               commands.add(thisValue);
            }

            if (this.trace.getTraceLevel() >= 3) {
               this.trace.trace("Command and arguments:" + commands, 3);
            }

            if (this.pb.directory() == null) {
               this.pb.directory(parentPathFile);
            }

            this.pb.command(commands);
            this.trace.trace("Process starting", 3);
            final Process process = this.pb.start();
            Thread th = new Thread("postProcessReader") {
               @Override
               public void run() {
                  try {
                     OutputStream os = process.getOutputStream();
                     OutputStreamWriter wr = new OutputStreamWriter(os);
                     InputStream is = process.getInputStream();
                     InputStreamReader isr = new InputStreamReader(is);
                     char[] buffer = new char[1024];
                     StringBuilder aLine = new StringBuilder();
                     ExternalExec.LineScanner userNameScanner = ExternalExec.this.new LineScanner(ExternalExec.this.userNameTriggerLine);
                     ExternalExec.LineScanner passwordScanner = ExternalExec.this.new LineScanner(ExternalExec.this.passwordTriggerLine);
                     ExternalExec.LineScanner urlScanner = ExternalExec.this.new LineScanner(ExternalExec.this.connectURLTriggerLine);

                     int numCharsRead;
                     while ((numCharsRead = isr.read(buffer)) > 0) {
                        for (int c = 0; c < numCharsRead; c++) {
                           char thisChar = buffer[c];
                           String stringToWrite = null;
                           if (userNameScanner.nextChar(thisChar)) {
                              stringToWrite = ExternalExec.this.connectioninfo.getUserName();
                           }

                           if (passwordScanner.nextChar(thisChar)) {
                              stringToWrite = ExternalExec.this.connectioninfo.getPassword();
                           }

                           if (urlScanner.nextChar(thisChar)) {
                              stringToWrite = ExternalExec.this.connectioninfo.getConnectURL();
                           }

                           if (stringToWrite != null) {
                              wr.write(stringToWrite);
                              wr.write("\n");
                              wr.flush();
                              aLine.append(thisChar);
                              ExternalExec.this.trace.trace(aLine + stringToWrite, 3);
                              aLine.setLength(0);
                           } else if (thisChar == '\n') {
                              ExternalExec.this.trace.trace(aLine.toString(), 3);
                              aLine.setLength(0);
                           } else {
                              aLine.append(thisChar);
                           }
                        }
                     }

                     ExternalExec.this.trace.trace(aLine.toString(), 3);
                     isr.close();
                     wr.close();
                  } catch (IOException e) {
                     Util.printStackTrace(ExternalExec.this.trace, e);
                  }
               }
            };
            th.start();
            boolean terminated = waitFor18(process, this.maxWaitTime);
            if (terminated) {
               this.trace.trace("Process terminated with exit value " + process.exitValue(), 3);
            } else {
               this.trace.trace("WARN: process did not finish after " + this.maxWaitTime + " seconds.", 1);
               this.trace.trace("If this happens to often, you might get a cumulative effect. To prevent this, increase the max wait time.", 1);
            }
         }
      } catch (Exception e) {
         this.trace.trace("Unhandled exception while executing the external postprocessing command for file " + result, 1);
         Util.printStackTrace(this.trace, e);
      }
   }

   private static boolean waitFor18(Process proces, long timeout) throws InterruptedException {
      long startTime = System.nanoTime();
      long rem = TimeUnit.SECONDS.toNanos(timeout);

      while (true) {
         try {
            proces.exitValue();
            return true;
         } catch (IllegalThreadStateException ex) {
            if (rem > 0L) {
               Thread.sleep(Math.min(TimeUnit.NANOSECONDS.toMillis(rem) + 1L, 200L));
            }

            rem = TimeUnit.SECONDS.toNanos(timeout) - (System.nanoTime() - startTime);
            if (rem <= 0L) {
               return false;
            }
         }
      }
   }

   @Override
   public <E extends Enum<?> & AbstractStrategy.IStrategyParameters> Class<E> getParametersEnum() {
      return (Class<E>)ExternalExec.Parameters.class;
   }

   private class LineScanner {
      private final String stringToMatch;
      private final int stringToMatchLen;
      private int currentIndex;

      public LineScanner(String stringToMatch) {
         this.stringToMatchLen = stringToMatch == null ? -1 : stringToMatch.length();
         this.stringToMatch = stringToMatch;
         this.currentIndex = 0;
      }

      public boolean nextChar(char thisChar) throws IOException {
         if (this.stringToMatch != null) {
            if (thisChar == this.stringToMatch.charAt(this.currentIndex)) {
               this.currentIndex++;
            } else {
               this.currentIndex = 0;
            }
         }

         if (this.currentIndex == this.stringToMatchLen) {
            this.currentIndex = 0;
            return true;
         } else {
            return false;
         }
      }
   }

   enum Parameters implements AbstractStrategy.IStrategyParameters {
      EXTERNALEXEC_MAXWAITTIMESECONDS {
         @Override
         public String getParameterName() {
            return "externalExec_maxWaitTimeSeconds";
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
            return new Constraint[]{new RangeConstraint(0L, 2147483L)};
         }
      },
      EXTERNALEXEC_WORKDIR {
         @Override
         public String getParameterName() {
            return "externalExec_workDir";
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
      EXTERNALEXEC_COMMAND {
         @Override
         public String getParameterName() {
            return "externalExec_command";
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
      EXTERNALEXEC_USERNAMETRIGGER {
         @Override
         public String getParameterName() {
            return "externalExec_trigger_username";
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
      EXTERNALEXEC_PASSWORDTRIGGER {
         @Override
         public String getParameterName() {
            return "externalExec_trigger_password";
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
      EXTERNALEXEC_CONNECTURLTRIGGER {
         @Override
         public String getParameterName() {
            return "externalExec_trigger_connectURL";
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
