package info.vancauwenberge.filedriver.filepublisher;

import com.novell.nds.dirxml.driver.DriverFilter;
import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.XmlCommandProcessor;
import com.novell.nds.dirxml.driver.XmlDocument;
import com.novell.nds.dirxml.driver.XmlQueryProcessor;
import com.novell.nds.dirxml.driver.xds.Constraint;
import com.novell.nds.dirxml.driver.xds.DataType;
import com.novell.nds.dirxml.driver.xds.EnumConstraint;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.RangeConstraint;
import com.novell.nds.dirxml.driver.xds.RequiredConstraint;
import com.novell.nds.dirxml.driver.xds.StateDocument;
import com.novell.nds.dirxml.driver.xds.StatusLevel;
import com.novell.nds.dirxml.driver.xds.StatusType;
import com.novell.nds.dirxml.driver.xds.XDSAddAttrElement;
import com.novell.nds.dirxml.driver.xds.XDSAddElement;
import com.novell.nds.dirxml.driver.xds.XDSAddValueElement;
import com.novell.nds.dirxml.driver.xds.XDSAttrDefElement;
import com.novell.nds.dirxml.driver.xds.XDSAttrElement;
import com.novell.nds.dirxml.driver.xds.XDSClassDefElement;
import com.novell.nds.dirxml.driver.xds.XDSCommandDocument;
import com.novell.nds.dirxml.driver.xds.XDSCommandResultDocument;
import com.novell.nds.dirxml.driver.xds.XDSDeleteElement;
import com.novell.nds.dirxml.driver.xds.XDSHeartbeatDocument;
import com.novell.nds.dirxml.driver.xds.XDSInitDocument;
import com.novell.nds.dirxml.driver.xds.XDSInitParamsElement;
import com.novell.nds.dirxml.driver.xds.XDSInstanceElement;
import com.novell.nds.dirxml.driver.xds.XDSModifyAttrElement;
import com.novell.nds.dirxml.driver.xds.XDSModifyElement;
import com.novell.nds.dirxml.driver.xds.XDSParameterException;
import com.novell.nds.dirxml.driver.xds.XDSParseException;
import com.novell.nds.dirxml.driver.xds.XDSPublisherStateElement;
import com.novell.nds.dirxml.driver.xds.XDSQueryDocument;
import com.novell.nds.dirxml.driver.xds.XDSQueryElement;
import com.novell.nds.dirxml.driver.xds.XDSQueryResultDocument;
import com.novell.nds.dirxml.driver.xds.XDSReadAttrElement;
import com.novell.nds.dirxml.driver.xds.XDSResultDocument;
import com.novell.nds.dirxml.driver.xds.XDSStatusElement;
import com.novell.nds.dirxml.driver.xds.XDSValueElement;
import com.novell.nds.dirxml.driver.xds.util.StatusAttributes;
import com.novell.nds.dirxml.driver.xds.util.XDSUtil;
import info.vancauwenberge.filedriver.api.IDriver;
import info.vancauwenberge.filedriver.api.IFileLocatorStrategy;
import info.vancauwenberge.filedriver.api.IFileReadStrategy;
import info.vancauwenberge.filedriver.api.IFileSorterStrategy;
import info.vancauwenberge.filedriver.api.IPubFileCleanStrategy;
import info.vancauwenberge.filedriver.api.IPublisherLoggerStrategy;
import info.vancauwenberge.filedriver.api.IPublisherStrategy;
import info.vancauwenberge.filedriver.api.IShutdown;
import info.vancauwenberge.filedriver.api.IStrategy;
import info.vancauwenberge.filedriver.exception.ReadException;
import info.vancauwenberge.filedriver.exception.WriteException;
import info.vancauwenberge.filedriver.filelocator.RegExpFileLocator;
import info.vancauwenberge.filedriver.filelogger.PublisherNoLogger;
import info.vancauwenberge.filedriver.filepubclean.NoPubCleaningStrategy;
import info.vancauwenberge.filedriver.filereader.csv.CSVFileReader;
import info.vancauwenberge.filedriver.filesorter.NoSortSorter;
import info.vancauwenberge.filedriver.query.QueryMatcher;
import info.vancauwenberge.filedriver.shim.driver.GenericFileDriverShim;
import info.vancauwenberge.filedriver.util.MetaDataManager;
import info.vancauwenberge.filedriver.util.Util;
import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public class FileDriverPublicationShimImpl implements IPublisherImplStrategy, XmlQueryProcessor, IPublisher {
   private static final String STATE_RECORDNUMBER = "recordNumber";
   private static final String STATE_FILE_PATH = "filePath";
   private static final String STATE_FILRE_READER_CLASS = "fileReader";
   private PublisherStateMeta stateMeta = null;
   private boolean shutdown;
   private long pollingInterval;
   private long heartbeatInterval;
   private final Map<FileDriverPublicationShimImpl.Strategies, IStrategy> strategyMap = new EnumMap<>(FileDriverPublicationShimImpl.Strategies.class);
   private boolean doHeartbeat;
   private long interval;
   private final Object semaphore;
   private DriverFilter filter;
   private String workDir;
   private File currentFile;
   private MetaDataManager metaData;
   private long eventid = 0L;
   private HashMap<String, Parameter> allParams;
   private FileDriverPublicationShimImpl.GenerateCommnd commandToGenerate;
   private String commandIdentifierField;
   private Pattern commandDeleteRegexp;
   private Trace trace;
   private IDriver driver;
   private final EnumMap<IPublisherLoggerStrategy.LogField, String> logFieldschemaMap = new EnumMap<>(IPublisherLoggerStrategy.LogField.class);
   private List<String> sensitiveAttributes;

   public void setDriver(IDriver someDriver) {
      this.driver = someDriver;
      this.trace = new Trace(this.driver.getDriverInstanceName());
   }

   public FileDriverPublicationShimImpl() {
      this.shutdown = false;
      this.pollingInterval = -1L;
      this.semaphore = new short[0];
      this.filter = null;
      this.doHeartbeat = false;
   }

   private Map<String, Parameter> getDefaultParameterDefs() {
      this.trace.trace("getInitialDriverParams start", 3);
      FileDriverPublicationShimImpl.Parameters[] parameters = FileDriverPublicationShimImpl.Parameters.values();
      HashMap<String, Parameter> driverParams = new HashMap<>(parameters.length);
      FileDriverPublicationShimImpl.Parameters[] var6 = parameters;
      int var5 = parameters.length;

      for (int var4 = 0; var4 < var5; var4++) {
         FileDriverPublicationShimImpl.Parameters driverParam = var6[var4];
         Parameter param = new Parameter(driverParam.getParamName(), driverParam.getDefaultValue(), driverParam.getDataType());

         for (Constraint constraint : driverParam.getConstraints()) {
            param.add(constraint);
         }

         driverParams.put(param.tagName(), param);
      }

      this.trace.trace("getInitialDriverParams done", 3);
      return driverParams;
   }

   private IPublisherStrategy initStrategy(XDSInitDocument initDocument, String className, Map<String, Parameter> allParams) throws Exception {
      IPublisherStrategy aStrategy = (IPublisherStrategy)Class.forName(className).getDeclaredConstructor().newInstance();
      Map<String, Parameter> strategyParameters = aStrategy.getParameterDefinitions();
      if (strategyParameters != null && !strategyParameters.isEmpty()) {
         initDocument.parameters(strategyParameters);
         allParams.putAll(strategyParameters);
         strategyParameters.putAll(this.driver.getDriverParams());
      }

      Trace trace = new Trace(this.driver.getDriverInstanceName() + "\\" + aStrategy.getClass().getSimpleName());
      aStrategy.init(trace, strategyParameters, this);
      return aStrategy;
   }

   @Override
   public XmlDocument init(Trace trace, Map<String, Parameter> commonParams, IDriver driver, XmlDocument initXML) throws Exception {
      this.driver = driver;
      this.trace = trace;
      trace.trace("init", 1);
      XDSResultDocument result = driver.newResultDoc();

      try {
         this.allParams = new HashMap<>();
         XDSInitDocument init = new XDSInitDocument(initXML);
         System.out.println(commonParams);
         Map<String, Parameter> pubParams = this.getDefaultParameterDefs();
         pubParams.putAll(commonParams);
         init.parameters(pubParams);
         pubParams.putAll(driver.getDriverParams());
         Parameter param = pubParams.get(FileDriverPublicationShimImpl.Parameters.POLLING_INTERVAL.getParamName());
         this.pollingInterval = XDSUtil.toMillis(param.toInteger());
         param = pubParams.get("pub_heartbeatInterval");
         this.heartbeatInterval = XDSUtil.toMillis(param.toInteger() * 60);
         this.doHeartbeat = this.heartbeatInterval > 0L;
         this.interval = this.doHeartbeat ? Math.min(this.pollingInterval, this.heartbeatInterval) : this.pollingInterval;
         this.workDir = pubParams.get(FileDriverPublicationShimImpl.Parameters.WORK_DIR.getParamName()).toString();
         if (!this.workDir.endsWith(String.valueOf(File.separatorChar))) {
            this.workDir = this.workDir + File.separatorChar;
         }

         this.commandToGenerate = FileDriverPublicationShimImpl.GenerateCommnd.valueOf(
            pubParams.get(FileDriverPublicationShimImpl.Parameters.COMMAND.getParamName()).toString().toUpperCase()
         );
         if (this.commandToGenerate == FileDriverPublicationShimImpl.GenerateCommnd.DYNAMIC_INPUT) {
            this.commandIdentifierField = pubParams.get(FileDriverPublicationShimImpl.Parameters.COMMAND_FIELD.getParamName()).toString();
            if (this.commandIdentifierField == null || "".equals(this.commandIdentifierField.trim())) {
               throw new IllegalArgumentException(
                  "Value for " + FileDriverPublicationShimImpl.Parameters.COMMAND_FIELD.getParamName() + " is required when DYNAMIC_INPUT is selected."
               );
            }

            if (!Arrays.asList(driver.getSchema()).contains(this.commandIdentifierField)) {
               trace.trace(
                  "Warning: Value for "
                     + FileDriverPublicationShimImpl.Parameters.COMMAND_FIELD.getParamName()
                     + " is not part of the schema.This is probably an invalid configuration."
               );
            }

            String commandDeleteRegexpStr = pubParams.get(FileDriverPublicationShimImpl.Parameters.COMMAND_DELETE_EGEXP.getParamName()).toString();
            this.commandDeleteRegexp = Pattern.compile(commandDeleteRegexpStr);
         }

         String value = pubParams.get(FileDriverPublicationShimImpl.Parameters.LOGFIELD_STATUS.getParamName()).toString();
         if (value != null && !value.trim().equals("")) {
            this.logFieldschemaMap.put(IPublisherLoggerStrategy.LogField.LOGSTATUS, value);
         }

         value = pubParams.get(FileDriverPublicationShimImpl.Parameters.LOGFIELD_STATUSMESSAGE.getParamName()).toString();
         if (value != null && !value.trim().equals("")) {
            this.logFieldschemaMap.put(IPublisherLoggerStrategy.LogField.LOGMESSAGE, value);
         }

         value = pubParams.get(FileDriverPublicationShimImpl.Parameters.LOGFIELD_RECORDNUMBER.getParamName()).toString();
         if (value != null && !value.trim().equals("")) {
            this.logFieldschemaMap.put(IPublisherLoggerStrategy.LogField.RECORDNUMBER, value);
         }

         value = pubParams.get(FileDriverPublicationShimImpl.Parameters.LOGFIELD_EVENTID.getParamName()).toString();
         if (value != null && !value.trim().equals("")) {
            this.logFieldschemaMap.put(IPublisherLoggerStrategy.LogField.LOGEVENTID, value);
         }

         trace.trace("Log schema:" + this.logFieldschemaMap);
         param = pubParams.get(FileDriverPublicationShimImpl.Parameters.META_DATA.getParamName());
         trace.trace("MetaData read:" + param);
         this.metaData = new MetaDataManager(param.toString());
         trace.trace("MetaData result:" + this.metaData);
         String sensitive = pubParams.get(FileDriverPublicationShimImpl.Parameters.SENSITIVE_ATTRIBUTES.getParamName()).toString();
         if (sensitive != null && !"".equals(sensitive.trim())) {
            this.sensitiveAttributes = Arrays.asList(sensitive.split(","));
         } else {
            this.sensitiveAttributes = new ArrayList<>(0);
         }

         this.initStrategyMap(init, pubParams);
         this.initState(init);
         this.filter = init.driverFilter();
         StatusAttributes attrs = StatusAttributes.factory(StatusLevel.SUCCESS, StatusType.DRIVER_STATUS, null);
         XDSStatusElement status = XDSUtil.appendStatus(result, attrs, null);
         this.allParams.putAll(pubParams);
         status.parametersAppend(this.allParams);
      } catch (ClassCastException e) {
         Util.printStackTrace(trace, e);
         StatusAttributes attrs = StatusAttributes.factory(StatusLevel.FATAL, StatusType.DRIVER_STATUS, null);
         XDSUtil.appendStatus(
            result,
            attrs,
            "One or more strategies specified in the publisher channel are not implementing the correct interface.",
            e,
            XDSUtil.appendStackTrace(e),
            initXML
         );
      } catch (Exception e) {
         Util.printStackTrace(trace, e);
         StatusAttributes attrs = StatusAttributes.factory(StatusLevel.FATAL, StatusType.DRIVER_STATUS, null);
         XDSUtil.appendStatus(result, attrs, null, e, XDSUtil.appendStackTrace(e), initXML);
      }

      return result.toXML();
   }

   private void initStrategyMap(XDSInitDocument init, Map<String, Parameter> pubParams) throws Exception {
      boolean isLogging = Boolean.valueOf(pubParams.get(FileDriverPublicationShimImpl.Parameters.LOGENABLED.getParamName()).toString());
      FileDriverPublicationShimImpl.Strategies[] var7;
      int var6 = (var7 = FileDriverPublicationShimImpl.Strategies.values()).length;

      for (int var5 = 0; var5 < var6; var5++) {
         FileDriverPublicationShimImpl.Strategies strategy = var7[var5];
         this.trace.trace("init - Creating strategy: " + strategy);
         Parameter param = pubParams.get(strategy.parameter.getParamName());
         IStrategy strategyInstance;
         if (strategy == FileDriverPublicationShimImpl.Strategies.LOGGER && !isLogging) {
            strategyInstance = this.initStrategy(init, PublisherNoLogger.class.getName(), this.allParams);
         } else {
            strategyInstance = this.initStrategy(init, param.toString(), this.allParams);
         }

         this.trace.trace("init - Created strategy instance: " + strategyInstance.getClass().getName());
         if (!strategy.interfaceClass.isAssignableFrom(strategyInstance.getClass())) {
            throw new ClassCastException(param.toString() + " cannot be casted to " + strategy.interfaceClass);
         }

         this.strategyMap.put(strategy, strategyInstance);
      }
   }

   private void initState(XDSInitDocument init) {
      XDSInitParamsElement pubOptionsParam = init.extractInitParamsElement();
      XDSPublisherStateElement pubOptions = pubOptionsParam.extractPublisherStateElement();
      if (pubOptions != null) {
         String recNumber = pubOptions.attributeValueGet("recordNumber");
         if (recNumber == null) {
            this.trace.trace("init - Initial driver boot (no recNumber found)");
         } else if ("-1".equals(recNumber)) {
            this.trace.trace("init - Last file finished nicely. Nothing else to do.");
         } else {
            this.trace.trace("init - Last file did not complete.", 1);
            String fileReaderFromState = pubOptions.attributeValueGet("fileReader");
            IStrategy readerObject = this.strategyMap.get(FileDriverPublicationShimImpl.Strategies.FILEREADER);
            if (readerObject.getClass().getName().equals(fileReaderFromState)) {
               String filePath = pubOptions.attributeValueGet("filePath");
               this.stateMeta = new PublisherStateMeta(Integer.parseInt(recNumber), filePath);
               this.trace.trace("init - Will start file " + filePath + " after record " + recNumber, 1);
            } else {
               this.trace
                  .trace(
                     "init - File reader changed from " + fileReaderFromState + " to " + readerObject.getClass().getName() + ". Unable to reprocess last file.",
                     1
                  );
            }
         }
      } else {
         this.trace.trace("init - Initial driver boot (no publisher state found)");
      }
   }

   @Override
   public XmlDocument start(XmlCommandProcessor processor) {
      this.trace.trace("start", 3);
      XDSResultDocument result = this.driver.newResultDoc();
      XmlDocument heartbeat = this.createHeartbeatDocument();
      StatusAttributes shutdownAttrs = StatusAttributes.factory(StatusLevel.SUCCESS, StatusType.DRIVER_STATUS, null);
      long lastPollTime = this.pollingInterval;
      long lastBeatTime = this.heartbeatInterval;

      try {
         if (this.stateMeta != null) {
            if (this.stateMeta.getRecordNumber() >= 0) {
               this.processFile(processor, new File(this.stateMeta.getFileName()), this.stateMeta.getRecordNumber());
            }

            this.stateMeta = null;
         }

         while (!this.shutdown) {
            try {
               boolean published = false;
               if (lastPollTime >= this.pollingInterval) {
                  published = this.poll(processor);
                  lastPollTime = 0L;
               }

               if (published) {
                  lastBeatTime = 0L;
               } else if (lastBeatTime >= this.heartbeatInterval) {
                  lastBeatTime = 0L;
                  if (this.doHeartbeat) {
                     this.trace.trace("sending heartbeat", 2);
                     processor.execute(heartbeat, this);
                  }
               }

               long sleep = Math.min(this.pollingInterval - lastPollTime, this.heartbeatInterval - lastBeatTime);
               if (sleep == 0L) {
                  sleep = this.interval;
               }

               synchronized (this.semaphore) {
                  if (!this.shutdown) {
                     long start = System.currentTimeMillis();
                     this.trace.trace("Sleeping for " + sleep / 1000L + " seconds", 2);
                     this.semaphore.wait(sleep);
                     long elapsedTime = System.currentTimeMillis() - start;
                     lastPollTime += elapsedTime;
                     lastBeatTime += elapsedTime;
                  }
               }
            } catch (InterruptedException ie) {
               Util.printStackTrace(this.trace, ie);
            }
         }

         XDSUtil.appendStatus(result, shutdownAttrs, null);
      } catch (Exception e) {
         Util.printStackTrace(this.trace, e);
         shutdownAttrs.setLevel(StatusLevel.FATAL);
         XDSUtil.appendStatus(result, shutdownAttrs, null, e, true, null);
      } finally {
         this.trace.trace("stopping...", 2);
         this.strategyMap.clear();
      }

      return result.toXML();
   }

   private XmlDocument createHeartbeatDocument() {
      XDSHeartbeatDocument heartbeat = new XDSHeartbeatDocument();
      this.driver.appendSourceInfo(heartbeat);
      return heartbeat.toXML();
   }

   private String getNewTargetFolder() {
      Date d = new Date();
      SimpleDateFormat sdf = new SimpleDateFormat("yyyy.MM.dd_HH.mm.ss");
      StringBuffer sb = new StringBuffer(this.workDir);
      sb.append(sdf.format(d));
      sb.append(File.separatorChar);
      return sb.toString();
   }

   private boolean poll(XmlCommandProcessor processor) {
      boolean published = false;
      this.trace.trace("poll start", 3);
      File[] inputFiles = null;
      File targetFolder = null;
      IFileLocatorStrategy fileLocator = (IFileLocatorStrategy)this.strategyMap.get(FileDriverPublicationShimImpl.Strategies.FILELOCATOR);
      IPubFileCleanStrategy pubCleaner = (IPubFileCleanStrategy)this.strategyMap.get(FileDriverPublicationShimImpl.Strategies.FILECLEANER);
      IFileSorterStrategy fileSorter = (IFileSorterStrategy)this.strategyMap.get(FileDriverPublicationShimImpl.Strategies.FILESORTER);

      while (!this.shutdown && (inputFiles = fileLocator.getFileList()) != null) {
         File theInputFile = fileSorter.getFirstFile(inputFiles);
         this.trace.trace("File to process:" + theInputFile.getName(), 3);
         pubCleaner.onPreFile(theInputFile);
         if (targetFolder == null) {
            targetFolder = new File(this.getNewTargetFolder());
            targetFolder.mkdirs();
            if (targetFolder.exists()) {
               this.trace.trace("Folder created:" + targetFolder.getName(), 3);
            } else {
               this.trace.trace("Folder creation failed:" + targetFolder.getName(), 1);
            }
         }

         this.currentFile = new File(targetFolder, theInputFile.getName());
         this.trace.trace("File size before move:" + theInputFile.length());
         if (Util.moveFile(this.trace, theInputFile, this.currentFile)) {
            this.trace.trace("File size after move:" + this.currentFile.length());
            published = this.processFile(processor, this.currentFile, 0);
            pubCleaner.onPostFile(this.currentFile);
         } else {
            this.trace.trace("poll - Move failed!", 1);
         }

         this.currentFile = null;
      }

      this.trace.trace("poll done", 3);
      return published;
   }

   private boolean processFile(XmlCommandProcessor processor, File workFile, int recordsToSkip) {
      this.trace.trace("processFile: start", 3);
      boolean published = false;
      Map<String, String> metaDataMap = this.metaData.getStaticMetaData(workFile);
      this.trace.trace("processFile: staticMetaData added:" + metaDataMap, 3);
      Map<String, String> stateDataMap = this.getInitialStateMap(workFile);
      IPublisherLoggerStrategy fileLogger = (IPublisherLoggerStrategy)this.strategyMap.get(FileDriverPublicationShimImpl.Strategies.LOGGER);

      try {
         IFileReadStrategy fileReader = (IFileReadStrategy)this.strategyMap.get(FileDriverPublicationShimImpl.Strategies.FILEREADER);
         this.currentFile = workFile;
         fileReader.openFile(workFile);
         int recordNumber = this.skipRecords(recordsToSkip);
         Map<String, String> thisRecord = fileReader.readRecord();
         Map<String, String> nextRecord = fileReader.readRecord();

         try {
            fileLogger.openFile(getLogFileFor(workFile), fileReader.getActualSchema(), this.logFieldschemaMap);
         } catch (WriteException e1) {
            this.trace.trace("Logging will be disabled since the file generated an error.", 1);
            Util.printStackTrace(this.trace, e1);
         }

         while (thisRecord != null && !this.shutdown) {
            recordNumber++;

            try {
               this.metaData.addDynamicMetaData(metaDataMap, thisRecord, nextRecord, recordNumber);
               this.trace.trace("processFile: dynamicMetaData added:" + metaDataMap, 3);
               boolean recordProcessed = this.sendRecord(processor, fileLogger, recordNumber, thisRecord, stateDataMap);
               if (!recordProcessed) {
                  this.sendStatusState(processor, workFile, stateDataMap, recordNumber - 1);
               }

               published = true;
            } catch (Exception e) {
               XDSCommandDocument command = this.driver.newCommandDoc();
               StatusAttributes pollAttrs = StatusAttributes.factory(StatusLevel.ERROR, StatusType.DRIVER_GENERAL, null);
               XDSUtil.appendStatus(command, pollAttrs, "An error occured while processing a record.", e, true, null);
               processor.execute(command.toXML(), this);
               published = true;
            }

            thisRecord = nextRecord;
            nextRecord = fileReader.readRecord();
         }

         if (!this.shutdown) {
            this.sendStatusState(processor, workFile, stateDataMap, -1);
            published = true;
         }

         if (!published) {
            this.sendStatusState(processor, workFile, stateDataMap, recordNumber);
            published = true;
         }

         this.currentFile = null;
         fileReader.close();

         try {
            fileLogger.close();
         } catch (WriteException e) {
            this.trace.trace("Failed to close the log file.", 1);
            Util.printStackTrace(this.trace, e);
         }
      } catch (ReadException re) {
         XDSCommandDocument command = this.driver.newCommandDoc();
         StatusAttributes pollAttrs = StatusAttributes.factory(StatusLevel.ERROR, StatusType.DRIVER_GENERAL, null);
         Exception e = (Exception)re.getCause();
         if (e == null) {
            e = re;
         }

         this.trace.trace("An error occured reading the input file.(" + workFile.getAbsolutePath() + ")" + e.getMessage(), 1);
         XDSUtil.appendStatus(command, pollAttrs, "An error occured reading the input file.(" + workFile.getAbsolutePath() + ")", e, false, null);
         processor.execute(command.toXML(), this);
         published = true;
      }

      this.trace.trace("processFile done", 3);
      return published;
   }

   private static File getLogFileFor(File workFile) {
      String fileName = workFile.getName();
      int extentionPos = fileName.lastIndexOf(46);
      String extentionPart = fileName.substring(extentionPos + 1);
      String namePart = fileName.substring(0, extentionPos);
      File logfile = new File(workFile.getParentFile(), namePart + ".log." + extentionPart);
      if (!logfile.exists()) {
         return logfile;
      }

      int index = 0;

      while (true) {
         logfile = new File(workFile.getParentFile(), namePart + "." + index + ".log." + extentionPart);
         if (!logfile.exists()) {
            return logfile;
         }

         index++;
      }
   }

   private void sendStatusState(XmlCommandProcessor processor, File workFile, Map<String, String> stateDataMap, int recordNumber) {
      XDSCommandDocument command = this.driver.newCommandDoc();
      StatusAttributes pollAttrs = StatusAttributes.factory(StatusLevel.SUCCESS, StatusType.HEARTBEAT, "gfd-pub-state-" + this.getNextEventId());
      XDSUtil.appendStatus(command, pollAttrs, "Save state of file " + workFile.getName(), null, false, null);
      this.addPublisherState(command, stateDataMap, recordNumber);
      this.trace.trace("sendStatusState: heartbeat with status data.", 3);
      processor.execute(command.toXML(), this);
   }

   private boolean sendRecord(
      XmlCommandProcessor processor, IPublisherLoggerStrategy fileLogger, int recordNumber, Map<String, String> thisRecord, Map<String, String> stateDataMap
   ) {
      XDSCommandResultDocument response = null;
      boolean toRetry = false;

      try {
         XDSCommandDocument command = this.driver.newCommandDoc();
         this.addCommandElement(processor, command, thisRecord);
         this.addPublisherState(command, stateDataMap, recordNumber);

         do {
            toRetry = false;
            XmlDocument xmlCommand = command.toXML();
            this.trace.trace("processFile: Executing record " + recordNumber, 2);
            this.trace.trace(xmlCommand);
            XmlDocument executeResponse = processor.execute(xmlCommand, this);
            response = new XDSCommandResultDocument(executeResponse);
            StatusLevel level = response.mostSevereStatusLevel("");
            this.trace.trace("processFile: status == " + Util.toLiteral(level.toString()), 2);
            List<XDSStatusElement> statusList = response.extractStatusElements();
            if (statusList != null && statusList.size() != 0) {
               for (XDSStatusElement xdsStatusElement : statusList) {
                  try {
                     fileLogger.logCommand(recordNumber, thisRecord, xdsStatusElement);
                  } catch (WriteException e) {
                     this.trace.trace("Writing record entry to log file failed.", 1);
                     Util.printStackTrace(this.trace, e);
                  }

                  if (StatusLevel.RETRY.equals(xdsStatusElement.getLevel())) {
                     toRetry = true;
                  }
               }
            } else {
               try {
                  fileLogger.logCommand(recordNumber, thisRecord, null);
               } catch (WriteException e) {
                  this.trace.trace("Writing record entry to log file failed.", 1);
                  Util.printStackTrace(this.trace, e);
               }
            }

            if (toRetry) {
               this.trace.trace("processFile: Waiting for retry.", 1);

               try {
                  synchronized (this.semaphore) {
                     if (!this.shutdown) {
                        this.semaphore.wait(30000L);
                     }
                  }
               } catch (InterruptedException e) {
                  this.trace.trace("processFile: Retry was interrupted. Check the current state of the driver.", 1);
               }
            }
         } while (toRetry && !this.shutdown);
      } catch (XDSParseException xds) {
         XDSCommandDocument command = this.driver.newCommandDoc();
         StatusAttributes pollAttrs = StatusAttributes.factory(StatusLevel.ERROR, StatusType.DRIVER_GENERAL, null);
         XDSUtil.appendStatus(command, pollAttrs, "Document is invalid.", xds, false, response == null ? null : response.toXML());
         processor.execute(command.toXML(), this);
         return true;
      }

      return !toRetry;
   }

   private int skipRecords(int recordsToSkip) throws ReadException {
      int recordNumber = 0;
      IFileReadStrategy fileReader = (IFileReadStrategy)this.strategyMap.get(FileDriverPublicationShimImpl.Strategies.FILEREADER);
      if (recordsToSkip > 0) {
         this.trace.trace("Processing old file. Skipping " + recordsToSkip + " record(s).", 2);

         for (int i = 0; i < recordsToSkip; i++) {
            fileReader.readRecord();
            recordNumber++;
         }
      }

      return recordNumber;
   }

   private Map<String, String> getInitialStateMap(File workFile) {
      IFileReadStrategy fileReader = (IFileReadStrategy)this.strategyMap.get(FileDriverPublicationShimImpl.Strategies.FILEREADER);
      Map<String, String> stateDataMap = new HashMap<>();
      stateDataMap.put("recordNumber", "-1");
      stateDataMap.put("filePath", workFile.getPath());
      stateDataMap.put("fileReader", fileReader.getClass().getName());
      return stateDataMap;
   }

   private void addPublisherState(StateDocument command, Map<String, String> stateDataMap, int recordNumber) {
      XDSPublisherStateElement stateElem = command.appendInitParamsElement().appendPublisherStateElement();

      for (String element : stateDataMap.keySet()) {
         String value = stateDataMap.get(element);
         stateElem.attributeValueSet(element, value);
      }

      stateElem.attributeValueSet("recordNumber", String.valueOf(recordNumber));
   }

   private void addCommandElement(XmlCommandProcessor processor, XDSCommandDocument command, Map<String, String> thisRecord) throws XDSParseException {
      String assValue = this.driver.getAssociationField(thisRecord);
      String destDn = null;
      FileDriverPublicationShimImpl.GenerateCommnd calculatedCommand = this.commandToGenerate;
      if (calculatedCommand == FileDriverPublicationShimImpl.GenerateCommnd.DYNAMIC_INPUT) {
         calculatedCommand = FileDriverPublicationShimImpl.GenerateCommnd.DYNAMIC;
         String value = thisRecord.get(this.commandIdentifierField);
         if (value != null) {
            if (this.commandDeleteRegexp.matcher(value).matches()) {
               this.trace.trace("Field " + this.commandIdentifierField + "(" + value + ") matches delete regexp. Generating delete event.");
               calculatedCommand = FileDriverPublicationShimImpl.GenerateCommnd.DELETE;
            } else {
               this.trace.trace("Field " + this.commandIdentifierField + "(" + value + ") does not match delete regexp. Using dynamic add/modify.");
            }
         } else {
            this.trace.trace("Field " + this.commandIdentifierField + "is unvalued. Using dynamic add/modify.");
         }
      }

      if (calculatedCommand == FileDriverPublicationShimImpl.GenerateCommnd.DYNAMIC) {
         if (assValue == null) {
            calculatedCommand = FileDriverPublicationShimImpl.GenerateCommnd.ADD;
         } else {
            this.trace.trace("Command is dynamic. Querying vault to find associated object.", 2);
            XDSQueryDocument query = Util.createQueryDoc(((GenericFileDriverShim)this.driver).getObjectClass(), null, assValue, null, null, null);
            XmlDocument response = processor.execute(query.toXML(), null);
            XDSQueryResultDocument result = new XDSQueryResultDocument(response);
            List<XDSInstanceElement> instances = result.extractInstanceElements();
            if (instances != null && instances.size() == 1) {
               calculatedCommand = FileDriverPublicationShimImpl.GenerateCommnd.MODIFY;
               XDSInstanceElement singleton = instances.get(0);
               destDn = singleton.getSrcDN();
               this.trace.trace("Exactly one instance found. Will trigger a 'modify' command.", 2);
            } else {
               calculatedCommand = FileDriverPublicationShimImpl.GenerateCommnd.ADD;
               this.trace.trace("Zero or multiple instances found. Will trigger an 'add' command.", 2);
            }
         }
      }

      this._addCommandElement(command, thisRecord, assValue, destDn, calculatedCommand);
   }

   private long getNextEventId() {
      if (this.eventid == Long.MAX_VALUE) {
         this.eventid = 0L;
      }

      this.eventid++;
      return this.eventid;
   }

   private void _addCommandElement(
      XDSCommandDocument command,
      Map<String, String> thisRecord,
      String assValue,
      String destDn,
      FileDriverPublicationShimImpl.GenerateCommnd calculatedCommand
   ) {
      switch (calculatedCommand) {
         case ADD:
            XDSAddElement addElement = command.appendAddElement();
            addElement.setClassName(((GenericFileDriverShim)this.driver).getObjectClass());
            if (assValue != null) {
               addElement.appendAssociationElement(assValue);
            }

            String srcValue = this.driver.getSourceField(thisRecord);
            if (srcValue != null && !"".equals(srcValue)) {
               addElement.setSrcDN(srcValue);
            }

            addElement.setEventID("gfd-pub-" + this.getNextEventId());

            for (String key : thisRecord.keySet()) {
               String value = thisRecord.get(key);
               XDSAddAttrElement addAttr = addElement.appendAddAttrElement();
               addAttr.setAttrName(key);
               XDSValueElement valueElem = addAttr.appendValueElement(value);
               if (this.sensitiveAttributes.contains(key)) {
                  valueElem.attributeValueSet("is-sensitive", "true");
               }
            }
            break;
         case MODIFY:
         case DYNAMIC:
         case DYNAMIC_INPUT:
         default:
            XDSModifyElement modElement = command.appendModifyElement();
            modElement.setClassName(((GenericFileDriverShim)this.driver).getObjectClass());
            if (destDn != null) {
               modElement.setDestDN(destDn);
            }

            if (assValue != null) {
               modElement.appendAssociationElement(assValue);
            }

            String srcValueModify = this.driver.getSourceField(thisRecord);
            if (srcValueModify != null) {
               modElement.setSrcDN(srcValueModify);
            }

            modElement.setEventID("gfd-pub-" + this.eventid++);

            for (String key : thisRecord.keySet()) {
               String value = thisRecord.get(key);
               XDSModifyAttrElement addAttr = modElement.appendModifyAttrElement();
               addAttr.setAttrName(key);
               addAttr.appendRemoveAllValuesElement();
               XDSAddValueElement addValue = addAttr.appendAddValueElement();
               XDSValueElement valueElem = addValue.appendValueElement(value);
               if (this.sensitiveAttributes.contains(key)) {
                  valueElem.attributeValueSet("is-sensitive", "true");
               }
            }
            break;
         case DELETE:
            XDSDeleteElement deleteElem = command.appendDeleteElement();
            deleteElem.setClassName(((GenericFileDriverShim)this.driver).getObjectClass());
            if (assValue != null) {
               deleteElem.appendAssociationElement(assValue);
            }

            deleteElem.setEventID("gfd-pub-" + this.eventid++);
      }
   }

   @Override
   public void shutdown(XDSResultDocument reasonXml) {
      this.trace.trace("shutdown", 3);
      synchronized (this.semaphore) {
         this.shutdown = true;

         for (IStrategy aStrategy : this.strategyMap.values()) {
            if (aStrategy instanceof IShutdown) {
               ((IShutdown)aStrategy).onShutdown(reasonXml);
            }
         }

         this.semaphore.notifyAll();
      }
   }

   @Override
   public XmlDocument query(XmlDocument queryXML) {
      this.trace.trace("query --== beta implementation ==--", 1);
      if (this.currentFile == null) {
         String mssg = "No file is currently being processed.";
         return this.generateError("No file is currently being processed.");
      }

      XDSQueryResultDocument result = new XDSQueryResultDocument();
      this.driver.appendSourceInfo(result);

      try {
         XDSQueryDocument queryDoc = new XDSQueryDocument(queryXML);
         List<XDSQueryElement> queryList = queryDoc.extractQueryElements();
         boolean errorAdded = false;
         if (queryList.size() > 0) {
            XDSQueryElement queryElem = queryList.get(0);
            List<String> attributesToRead = this.getAttributesToRead(queryElem);
            QueryMatcher matcher = QueryMatcher.getMatcher(this.trace, queryDoc, this.driver);
            Map<String, String> metaDataMap = this.metaData.getStaticMetaData(this.currentFile);
            IFileReadStrategy queryFileReader = this.createQueryFileReader();

            try {
               queryFileReader.openFile(this.currentFile);
               Map<String, String> thisRecord = queryFileReader.readRecord();
               Map<String, String> nextRecord = queryFileReader.readRecord();
               int recordNumber = 0;

               while (thisRecord != null) {
                  recordNumber++;

                  try {
                     this.metaData.addDynamicMetaData(metaDataMap, thisRecord, nextRecord, recordNumber);
                     if (matcher.matchesRecord(thisRecord)) {
                        this.addInstanceToQueryResult(thisRecord, result, attributesToRead);
                     }
                  } catch (Exception e) {
                     StringWriter sw = new StringWriter();
                     PrintWriter ps = new PrintWriter(sw);
                     e.printStackTrace(ps);
                     this.trace.trace(sw.toString(), 0);
                     errorAdded = true;
                     StatusAttributes pollAttrs = StatusAttributes.factory(StatusLevel.ERROR, StatusType.DRIVER_GENERAL, null);
                     XDSUtil.appendStatus(result, pollAttrs, "An error occured while processing a record.", e, true, null);
                  }

                  thisRecord = nextRecord;
                  nextRecord = queryFileReader.readRecord();
               }
            } finally {
               try {
                  queryFileReader.close();
               } catch (Exception var25) {
               }
            }
         }

         if (!errorAdded) {
            StatusAttributes attrs = StatusAttributes.factory(StatusLevel.SUCCESS, StatusType.DRIVER_GENERAL, null);
            XDSUtil.appendStatus(result, attrs, "");
         }

         return result.toXML();
      } catch (Exception e) {
         StringWriter sw = new StringWriter();
         PrintWriter ps = new PrintWriter(sw);
         e.printStackTrace(ps);
         this.trace.trace(sw.toString(), 0);
         String mssg = "Error while executing query:" + e.getClass().getName() + " - " + e.getMessage();
         return this.generateError(mssg);
      }
   }

   private IFileReadStrategy createQueryFileReader() throws InstantiationException, IllegalAccessException, Exception {
      IFileReadStrategy fileReader = (IFileReadStrategy)this.strategyMap.get(FileDriverPublicationShimImpl.Strategies.FILEREADER);
      IFileReadStrategy queryFileReader = (IFileReadStrategy)fileReader.getClass().getDeclaredConstructor().newInstance();
      queryFileReader.init(this.trace, this.allParams, this);
      return queryFileReader;
   }

   private List<String> getAttributesToRead(XDSQueryElement queryElem) {
      List<XDSReadAttrElement> xdsAttributesToRead = queryElem.extractReadAttrElements();
      List<String> attributesToRead = new ArrayList<>(xdsAttributesToRead.size());

      for (XDSReadAttrElement readElem : xdsAttributesToRead) {
         attributesToRead.add(readElem.getAttrName());
      }

      return attributesToRead;
   }

   private void addInstanceToQueryResult(Map<String, String> thisRecord, XDSQueryResultDocument result, List<String> attributesToRead) {
      XDSInstanceElement instance = result.appendInstanceElement();
      instance.setClassName(((GenericFileDriverShim)this.driver).getObjectClass());
      String assValue = this.driver.getAssociationField(thisRecord);
      if (assValue != null) {
         instance.appendAssociationElement(assValue);
      }

      String srcValue = this.driver.getSourceField(thisRecord);
      if (srcValue != null) {
         instance.setSrcDN(srcValue);
      }

      for (String key : attributesToRead) {
         String value = thisRecord.get(key);
         if (value != null && !"".equals(value)) {
            XDSAttrElement addAttr = instance.appendAttrElement();
            addAttr.setAttrName(key);
            addAttr.appendValueElement(value);
         }
      }
   }

   private XmlDocument generateError(String mssg) {
      XDSQueryResultDocument result = new XDSQueryResultDocument();
      this.driver.appendSourceInfo(result);
      StatusAttributes attrs = StatusAttributes.factory(StatusLevel.ERROR, StatusType.DRIVER_GENERAL, null);
      XDSUtil.appendStatus(result, attrs, mssg);
      return result.toXML();
   }

   @Override
   public void extendSchema(XDSClassDefElement userClassDef, XmlDocument initXML) throws XDSParseException, XDSParameterException {
      new XDSInitDocument(initXML);

      for (String aField : this.metaData.getSchemaFields()) {
         XDSAttrDefElement attrDef = userClassDef.appendAttrDefElement();
         attrDef.setAttrName(aField);
         attrDef.setMultiValued(false);
      }
   }

   @Override
   public String getWorkDir() {
      return this.workDir;
   }

   @Override
   public File getCurrentFile() {
      return this.currentFile;
   }

   private enum GenerateCommnd {
      ADD,
      MODIFY,
      DYNAMIC,
      DYNAMIC_INPUT,
      DELETE;

      @Override
      public String toString() {
         return this.name().toLowerCase();
      }
   }

   private enum Parameters {
      FILE_LOCATOR_STRATEGY("pub_fileLocator", RegExpFileLocator.class.getName(), DataType.STRING, RequiredConstraint.REQUIRED),
      FILE_SORTER_STRATEGY("pub_FileSorter", NoSortSorter.class.getName(), DataType.STRING),
      FILE_LOGGER_STRATEGY("pub_FileLogger", PublisherNoLogger.class.getName(), DataType.STRING),
      FILE_READER_STRATEGY("pub_fileReader", CSVFileReader.class.getName(), DataType.STRING, RequiredConstraint.REQUIRED),
      FILE_CLEAN_STRATEGY("pub_fileClean", NoPubCleaningStrategy.class.getName(), DataType.STRING),
      POLLING_INTERVAL("pub_pollingInterval", "10", DataType.INT, RangeConstraint.POSITIVE),
      HEARTBEAT_INTERVAL("pub_heartbeatInterval", "0", DataType.INT, RangeConstraint.NON_NEGATIVE),
      WORK_DIR("pub_workDir", "/var/opt", DataType.STRING, RequiredConstraint.REQUIRED),
      SENSITIVE_ATTRIBUTES("pub_sensitiveAttributes", "", DataType.STRING),
      META_DATA("pub_metaData", "", DataType.STRING),
      COMMAND(
         "pub_command",
         FileDriverPublicationShimImpl.GenerateCommnd.ADD.toString().toLowerCase(),
         DataType.STRING,
         RequiredConstraint.REQUIRED,
         FileDriverPublicationShimImpl.GenerateCommnd.values()
      ),
      COMMAND_FIELD("pub_command_fieldName", "", DataType.STRING),
      COMMAND_DELETE_EGEXP("pub_command_delete_regexp", "", DataType.STRING),
      LOGENABLED("pub_IsLogging", "false", DataType.STRING),
      LOGFIELD_STATUS("pub_logFieldStatus", "", DataType.STRING),
      LOGFIELD_STATUSMESSAGE("pub_logFieldStatusMessage", "", DataType.STRING),
      LOGFIELD_RECORDNUMBER("pub_logFieldRecordNumber", "", DataType.STRING),
      LOGFIELD_EVENTID("pub_logFieldEventID", "", DataType.STRING);

      private final String paramName;
      private final String defaultValue;
      private final List<Constraint> cons;
      private final DataType dataType;

      Parameters(String paramName, String defaultValue, DataType type) {
         this(paramName, defaultValue, type, null, null);
      }

      Parameters(String paramName, String defaultValue, DataType type, Constraint cons) {
         this(paramName, defaultValue, type, cons, null);
      }

      Parameters(String paramName, String defaultValue, DataType type, Constraint cons, Object[] enumConstraint) {
         this.paramName = paramName;
         this.defaultValue = defaultValue;
         this.cons = new LinkedList<>();
         if (cons != null) {
            this.cons.add(cons);
         }

         if (enumConstraint != null) {
            EnumConstraint enumC = new EnumConstraint();
            Object[] var12 = enumConstraint;
            int var11 = enumConstraint.length;

            for (int var10 = 0; var10 < var11; var10++) {
               Object object = var12[var10];
               enumC.addLiteral(object.toString());
            }

            this.cons.add(enumC);
         }

         this.dataType = type;
      }

      public String getParamName() {
         return this.paramName;
      }

      public String getDefaultValue() {
         return this.defaultValue;
      }

      public List<Constraint> getConstraints() {
         return this.cons;
      }

      public DataType getDataType() {
         return this.dataType;
      }
   }

   private enum Strategies {
      FILELOCATOR(FileDriverPublicationShimImpl.Parameters.FILE_LOCATOR_STRATEGY, IFileLocatorStrategy.class),
      FILESORTER(FileDriverPublicationShimImpl.Parameters.FILE_SORTER_STRATEGY, IFileSorterStrategy.class),
      FILEREADER(FileDriverPublicationShimImpl.Parameters.FILE_READER_STRATEGY, IFileReadStrategy.class),
      FILECLEANER(FileDriverPublicationShimImpl.Parameters.FILE_CLEAN_STRATEGY, IPubFileCleanStrategy.class),
      LOGGER(FileDriverPublicationShimImpl.Parameters.FILE_LOGGER_STRATEGY, IPublisherLoggerStrategy.class);

      private FileDriverPublicationShimImpl.Parameters parameter;
      private Class<?> interfaceClass;

      Strategies(FileDriverPublicationShimImpl.Parameters paramDef, Class<?> interfaceClass) {
         this.parameter = paramDef;
         this.interfaceClass = interfaceClass;
      }
   }
}
