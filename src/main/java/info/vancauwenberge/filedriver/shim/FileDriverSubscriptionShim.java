package info.vancauwenberge.filedriver.shim;

import com.novell.nds.dirxml.driver.SubscriptionShim;
import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.XmlDocument;
import com.novell.nds.dirxml.driver.XmlQueryProcessor;
import com.novell.nds.dirxml.driver.xds.CommandElement;
import com.novell.nds.dirxml.driver.xds.Constraint;
import com.novell.nds.dirxml.driver.xds.DataType;
import com.novell.nds.dirxml.driver.xds.NonXDSElement;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.QueryScope;
import com.novell.nds.dirxml.driver.xds.RequiredConstraint;
import com.novell.nds.dirxml.driver.xds.StateDocument;
import com.novell.nds.dirxml.driver.xds.StatusLevel;
import com.novell.nds.dirxml.driver.xds.StatusType;
import com.novell.nds.dirxml.driver.xds.ValueType;
import com.novell.nds.dirxml.driver.xds.XDSAddAssociationElement;
import com.novell.nds.dirxml.driver.xds.XDSAddAttrElement;
import com.novell.nds.dirxml.driver.xds.XDSAddElement;
import com.novell.nds.dirxml.driver.xds.XDSAddValueElement;
import com.novell.nds.dirxml.driver.xds.XDSAttrElement;
import com.novell.nds.dirxml.driver.xds.XDSAuthenticationInfoElement;
import com.novell.nds.dirxml.driver.xds.XDSCommandDocument;
import com.novell.nds.dirxml.driver.xds.XDSCommandResultDocument;
import com.novell.nds.dirxml.driver.xds.XDSComponentElement;
import com.novell.nds.dirxml.driver.xds.XDSException;
import com.novell.nds.dirxml.driver.xds.XDSInitDocument;
import com.novell.nds.dirxml.driver.xds.XDSInitParamsElement;
import com.novell.nds.dirxml.driver.xds.XDSInstanceElement;
import com.novell.nds.dirxml.driver.xds.XDSModifyAttrElement;
import com.novell.nds.dirxml.driver.xds.XDSModifyElement;
import com.novell.nds.dirxml.driver.xds.XDSParameterException;
import com.novell.nds.dirxml.driver.xds.XDSParseException;
import com.novell.nds.dirxml.driver.xds.XDSQueryDocument;
import com.novell.nds.dirxml.driver.xds.XDSQueryElement;
import com.novell.nds.dirxml.driver.xds.XDSQueryResultDocument;
import com.novell.nds.dirxml.driver.xds.XDSReadAttrElement;
import com.novell.nds.dirxml.driver.xds.XDSResultDocument;
import com.novell.nds.dirxml.driver.xds.XDSStatusElement;
import com.novell.nds.dirxml.driver.xds.XDSSubscriberStateElement;
import com.novell.nds.dirxml.driver.xds.XDSValueElement;
import com.novell.nds.dirxml.driver.xds.util.StatusAttributes;
import com.novell.nds.dirxml.driver.xds.util.XDSUtil;
import info.vancauwenberge.filedriver.api.IFileNameStrategy;
import info.vancauwenberge.filedriver.api.IFileStartStrategy;
import info.vancauwenberge.filedriver.api.IFileWriteStrategy;
import info.vancauwenberge.filedriver.api.IPostProcessStrategy;
import info.vancauwenberge.filedriver.api.IShutdown;
import info.vancauwenberge.filedriver.api.IStrategy;
import info.vancauwenberge.filedriver.api.ISubscriberFileListener;
import info.vancauwenberge.filedriver.api.ISubscriberShim;
import info.vancauwenberge.filedriver.api.ISubscriberStrategy;
import info.vancauwenberge.filedriver.exception.WriteException;
import info.vancauwenberge.filedriver.filename.SimpleDateFormatFileNameStrategy;
import info.vancauwenberge.filedriver.filepostprocess.ExternalExec;
import info.vancauwenberge.filedriver.filestart.BasicNewFileDecider;
import info.vancauwenberge.filedriver.filewriter.DummyFileWriter;
import info.vancauwenberge.filedriver.shim.driver.GenericFileDriverShim;
import info.vancauwenberge.filedriver.util.Util;
import info.vancauwenberge.filedriver.util.XDSInstanceDocument;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class FileDriverSubscriptionShim extends ChannelShim implements SubscriptionShim, ISubscriberShim {
   private static final String TRACE_SUFFIX = "ST";
   private static final String STATE_ADD_COUNT = "addCount";
   private static final String DRIVER_ID_VALUE = "SVCGENFILE";
   private static final String DRIVER_MIN_ACTIVATION_VERSION = "0";
   private final Map<FileDriverSubscriptionShim.Strategies, IStrategy> strategyMap = new EnumMap<>(FileDriverSubscriptionShim.Strategies.class);
   private boolean isFileOpen = false;
   private final List<ISubscriberFileListener> fileListeners = new ArrayList<>();
   private final Object fileLock = new Object();
   private String workDir;
   private String destDir;
   private String localCopyDir;
   private String newFileName;
   private FileDriverSubscriptionShim.ShutdownHook shutdownHook;
   private int currentFileRecordCount;
   private int totalRecordCount;
   private ConnectionInfo connectInfo = null;

   public FileDriverSubscriptionShim(GenericFileDriverShim someDriver) {
      super(someDriver, "ST");
      this.totalRecordCount = -1;
      this.currentFileRecordCount = -1;
   }

   @Override
   protected Map<String, Parameter> getParameterDefs() {
      return FileDriverSubscriptionShim.Parameters.getIDMParameters();
   }

   private void initState(XDSInitDocument init) {
      XDSInitParamsElement subOptionsParam = init.extractInitParamsElement();
      XDSSubscriberStateElement subOptions = subOptionsParam.extractSubscriberStateElement();
      if (subOptions != null) {
         try {
            String strAddCount = subOptions.paramText("addCount");
            if (strAddCount == null) {
               this.trace.trace("init - Initial driver boot (no addCount found)", 2);
            } else {
               try {
                  this.totalRecordCount = Integer.parseInt(strAddCount);
               } catch (NumberFormatException e) {
                  this.trace.trace("init - addCount was not a number. Resetting to 0", 1);
                  this.totalRecordCount = 0;
               }

               this.trace.trace("init - Written " + this.totalRecordCount + " records already in the past...", 2);
            }
         } catch (XDSParameterException e) {
            this.trace.trace("init - unable to read addCount(" + e.getMessage() + "). Resetting to 0", 1);
            this.totalRecordCount = 0;
         }
      } else {
         this.trace.trace("init - Initial driver boot (no subscriber state found)", 2);
      }
   }

   private ISubscriberStrategy initStrategy(XDSInitDocument initDocument, String className, Map<String, Parameter> allParams) throws Exception {
      ISubscriberStrategy aStrategy = (ISubscriberStrategy)Class.forName(className).getDeclaredConstructor().newInstance();
      Map<String, Parameter> strategyParameters = aStrategy.getParameterDefinitions();
      if (strategyParameters != null && !strategyParameters.isEmpty()) {
         initDocument.parameters(strategyParameters);
         allParams.putAll(strategyParameters);
         strategyParameters.putAll(this.driver.getDriverParams());
      }

      Trace trace = new Trace(this.driver.getDriverInstanceName() + "\\" + aStrategy.getClass().getSimpleName());
      aStrategy.init(trace, strategyParameters, this.driver);
      return aStrategy;
   }

   private void initStrategyMap(XDSInitDocument init, Map<String, Parameter> pubParams, Map<String, Parameter> allParams) throws Exception {
      FileDriverSubscriptionShim.Strategies[] var7;
      int var6 = (var7 = FileDriverSubscriptionShim.Strategies.values()).length;

      for (int var5 = 0; var5 < var6; var5++) {
         FileDriverSubscriptionShim.Strategies strategy = var7[var5];
         this.trace.trace("init - Creating strategy: " + strategy);
         Parameter param = pubParams.get(strategy.parameter.name);
         IStrategy strategyInstance = this.initStrategy(init, param.toString(), allParams);
         if (!strategy.interfaceClass.isAssignableFrom(strategyInstance.getClass())) {
            throw new ClassCastException(param.toString() + " cannot be casted to " + strategy.interfaceClass);
         }

         this.strategyMap.put(strategy, strategyInstance);
      }
   }

   public XmlDocument init(XmlDocument initXML) {
      this.shutdownHook = new FileDriverSubscriptionShim.ShutdownHook();
      Runtime.getRuntime().addShutdownHook(this.shutdownHook);
      this.trace.trace("init", 1);
      XDSResultDocument result = this.newResultDoc();

      try {
         HashMap<String, Parameter> allParams = new HashMap<>();
         XDSInitDocument initDocument = new XDSInitDocument(initXML);
         XDSInitParamsElement iniutParams = initDocument.extractInitParamsElement();
         XDSAuthenticationInfoElement auth = iniutParams.extractAuthenticationInfoElement();
         if (auth != null) {
            this.connectInfo = new ConnectionInfo(auth.extractPasswordText(), auth.extractUserText(), auth.extractServerText());
         }

         Map<String, Parameter> subParams = this.getParameterDefs();
         initDocument.parameters(subParams);
         subParams.putAll(this.driver.getDriverParams());
         this.trace.trace("Mergde parameters:" + subParams);
         this.initState(initDocument);
         this.initStrategyMap(initDocument, subParams, allParams);
         this.workDir = FileDriverSubscriptionShim.Parameters.SUB_WORK_DIR.getValueFor(subParams);
         if (!this.workDir.endsWith(File.separator)) {
            this.workDir = this.workDir + File.separatorChar;
         }

         this.localCopyDir = FileDriverSubscriptionShim.Parameters.SUB_LOCAL_COPY_PATH.getValueFor(subParams);
         if (this.localCopyDir != null) {
            this.localCopyDir = this.localCopyDir.trim();
         }

         if ("".equals(this.localCopyDir)) {
            this.localCopyDir = null;
         } else if (!this.localCopyDir.endsWith(File.separator)) {
            this.localCopyDir = this.localCopyDir + File.separator;
         }

         this.destDir = FileDriverSubscriptionShim.Parameters.SUB_DEST_DIR.getValueFor(subParams);
         if (!this.destDir.endsWith(File.separator)) {
            this.destDir = this.destDir + File.separatorChar;
         }

         StatusAttributes attrs = StatusAttributes.factory(StatusLevel.SUCCESS, StatusType.DRIVER_STATUS, null);
         XDSStatusElement status = XDSUtil.appendStatus(result, attrs, null);
         allParams.putAll(subParams);
         status.parametersAppend(allParams);
      } catch (ClassCastException e) {
         Util.printStackTrace(this.trace, e);
         StatusAttributes attrs = StatusAttributes.factory(StatusLevel.FATAL, StatusType.DRIVER_STATUS, null);
         XDSUtil.appendStatus(
            result,
            attrs,
            "One or more strategies specified in the subscriber channel are not implementing the correct interface.",
            e,
            XDSUtil.appendStackTrace(e),
            initXML
         );
      } catch (Exception e) {
         Util.printStackTrace(this.trace, e);
         StatusAttributes attrs = StatusAttributes.factory(StatusLevel.FATAL, StatusType.DRIVER_STATUS, null);
         XDSUtil.appendStatus(result, attrs, null, e, XDSUtil.appendStackTrace(e), initXML);
      }

      return result.toXML();
   }

   public XmlDocument execute(XmlDocument commandXML, XmlQueryProcessor processor) {
      this.trace.trace("execute", 1);
      XDSCommandResultDocument result = new XDSCommandResultDocument();
      this.appendSourceInfo(result);
      String eventID = null;

      try {
         XDSCommandDocument commands = new XDSCommandDocument(commandXML);
         if (commands.containsIdentityQuery()) {
            XDSQueryElement query = commands.identityQuery();
            eventID = query.getEventID();
            this.appendDriverIdentityInfo(result);
            StatusAttributes attrs = StatusAttributes.factory(StatusLevel.SUCCESS, StatusType.DRIVER_GENERAL, eventID);
            XDSUtil.appendStatus(result, attrs, null);
         } else {
            for (Object __cmd : commands.childElements()) {
         CommandElement command = (CommandElement) __cmd;
               eventID = command.getEventID();
               this.dispatch(command, result, processor);
               StatusAttributes attrs = StatusAttributes.factory(StatusLevel.SUCCESS, StatusType.DRIVER_GENERAL, eventID);
               XDSUtil.appendStatus(result, attrs, null);
            }
         }
      } catch (VirtualMachineError vme) {
         StatusAttributes attrs = StatusAttributes.factory(StatusLevel.FATAL, StatusType.DRIVER_GENERAL, null);
         Util.appendStatus(result, attrs, "Fatal error. Stopping driver.", vme, false, commandXML);
      } catch (XDSException xds) {
         StatusAttributes attrs = StatusAttributes.factory(StatusLevel.ERROR, StatusType.DRIVER_GENERAL, null);
         XDSUtil.appendStatus(result, attrs, "Document is invalid.", xds, false, commandXML);
      } catch (WriteException we) {
         StatusAttributes attrs = StatusAttributes.factory(StatusLevel.ERROR, StatusType.DRIVER_GENERAL, null);
         Exception e = (Exception)we.getCause();
         if (e == null) {
            e = we;
         }

         File workFile = new File(this.workDir, this.newFileName);
         this.trace.trace("An error occured writing the output file.(" + workFile.getAbsolutePath() + ")" + e.getMessage(), 1);
         XDSUtil.appendStatus(result, attrs, "An error occured writing the output file.(" + workFile.getAbsolutePath() + ")", e, false, commandXML);
      } catch (Exception e) {
         StatusAttributes attrs = StatusAttributes.factory(StatusLevel.FATAL, StatusType.DRIVER_STATUS, eventID);
         XDSUtil.appendStatus(result, attrs, e.getMessage(), e, true, commandXML);
      }

      return result.toXML();
   }

   private void dispatch(CommandElement command, XDSCommandResultDocument result, XmlQueryProcessor processor) throws XDSParseException, WriteException {
      this.trace.trace("dispatch start", 3);
      if (this.driver.getObjectClass().equals(command.getClassName())) {
         if (command instanceof XDSAddElement) {
            this.addHandler((XDSAddElement)command, result);
            this.appendStateInfo(result);
         } else if ("instance".equals(command.tagName()) && command instanceof NonXDSElement) {
            this.instanceHandler((NonXDSElement)command, result);
            this.appendStateInfo(result);
         } else if (command instanceof XDSModifyElement) {
            this.modifyHandler((XDSModifyElement)command, result, processor);
            this.appendStateInfo(result);
         } else if (command instanceof XDSQueryElement) {
            this.queryHandler((XDSQueryElement)command, result, processor);
         } else {
            this.trace.trace("unhandled element:  " + command.tagName() + " - " + command.getClass().getName(), 3);
         }
      } else {
         this.trace.trace("unhandled object class:  " + command.getClassName(), 3);
      }

      this.trace.trace("dispatch done", 3);
   }

   private void queryHandler(XDSQueryElement command, XDSCommandResultDocument result, XmlQueryProcessor processor) {
      String fieldName = command.extractAssociationText();
      if (fieldName != null) {
         this.trace.trace("Query with association: returning empty instance. This is in order to support sync events.");
         XDSInstanceElement instanceElem = result.appendInstanceElement();
         String eventId = command.getEventID();
         if (eventId != null && !"".equals(eventId)) {
            instanceElem.setEventID(eventId);
         }

         String className = command.getClassName();
         if (className != null && !"".equals(className)) {
            instanceElem.setClassName(className);
         }

         instanceElem.appendAssociationElement(fieldName);
      } else {
         this.trace.trace("Not responding to a query without association.");
      }
   }

   private void modifyHandler(XDSModifyElement command, XDSCommandResultDocument result, XmlQueryProcessor processor) throws WriteException, XDSParseException {
      this.trace.trace("modifyHandler start", 1);
      Set<String> availableAttributes = new HashSet<>();
      HashMap<String, String> data = new HashMap<>();

      for (Object __ma : command.extractModifyAttrElements()) {
            XDSModifyAttrElement addAttr = (XDSModifyAttrElement) __ma;
         String attrName = addAttr.getAttrName();
         this.trace.trace("modifyHandler: attr-name  == " + Util.toLiteral(addAttr.getAttrName()), 2);
         availableAttributes.add(addAttr.getAttrName());

         for (Object aValue : addAttr.childElements()) {
            if (aValue instanceof XDSAddValueElement) {
               XDSAddValueElement addElemValue = (XDSAddValueElement)aValue;
               List<XDSValueElement> addedValueList = addElemValue.extractValueElements();
               this.addValueList2Map(data, addedValueList, attrName);
            }
         }
      }

      Set<String> missingAttributes = new HashSet<>(Arrays.asList(this.driver.getSchema()));
      missingAttributes.removeAll(availableAttributes);
      this.trace.trace("Missing attributes:" + missingAttributes);
      IFileStartStrategy fileStarter = (IFileStartStrategy)this.strategyMap.get(FileDriverSubscriptionShim.Strategies.FILESTARTER);
      if (this.driver.getSchema().length == missingAttributes.size() && fileStarter.requiresNewFile(data)) {
         this.trace.trace("Missing all attributes and we seem required to close file. Assume only closing file is required.");
         if (!this.finishFile()) {
            this.trace.trace("Not closed file.", 1);
         }
      } else {
         XDSQueryResultDocument instance = this.queryForMissingAttributes(command, processor, missingAttributes);
         if (instance != null) {
            List<XDSInstanceElement> instanceElems = instance.extractInstanceElements();
            if (instanceElems.size() == 0) {
               this.trace.trace("Unable to read current state of object:" + command.getSrcDN());
            } else {
               XDSInstanceElement instanceElem = instanceElems.get(0);

               for (Object __ae : instanceElem.extractAttrElements()) {
            XDSAttrElement instanceAttr = (XDSAttrElement) __ae;
                  this.trace.trace("modifyHandler: attr-name  == " + Util.toLiteral(instanceAttr.getAttrName()), 2);
                  List<XDSValueElement> valueList = instanceAttr.extractValueElements();
                  String attrName = instanceAttr.getAttrName();
                  this.addValueList2Map(data, valueList, attrName);
               }
            }
         }

         this.addRecord(data);
      }
   }

   private XDSQueryResultDocument queryForMissingAttributes(XDSModifyElement command, XmlQueryProcessor processor, Set<String> missingAttributes) throws XDSParseException {
      if (missingAttributes.size() <= 0) {
         return null;
      }

      XDSQueryDocument queryDoc = this.newQueryDoc();
      XDSQueryElement queryElem = queryDoc.appendQueryElement();

      for (String object : missingAttributes) {
         XDSReadAttrElement readAttrElem = queryElem.appendReadAttrElement();
         readAttrElem.setAttrName(object);
      }

      queryElem.setDestDN(command.getSrcDN());
      queryElem.setScope(QueryScope.ENTRY);
      queryElem.setClassName(this.driver.getObjectClass());
      XmlDocument queryResult = processor.query(queryDoc.toXML());
      return new XDSQueryResultDocument(queryResult);
   }

   private void addValueList2Map(HashMap<String, String> data, List<XDSValueElement> valueList, String attrName) {
      if (valueList.size() > 0) {
         XDSValueElement value = valueList.get(0);
         if (value.getType().equals(ValueType.STRUCTURED)) {
            List<XDSComponentElement> components = value.extractComponentElements();
            StringBuffer text = new StringBuffer();

            for (Object __ce : components) {
                  XDSComponentElement aComponent = (XDSComponentElement) __ce;
               String textValue = aComponent.extractText();
               if (textValue != null) {
                  text.append(textValue);
               }
            }

            data.put(attrName, text.toString());
         } else {
            String textValue = value.extractText();
            if (textValue != null) {
               data.put(attrName, textValue);
            } else {
               data.put(attrName, "");
            }
         }
      }
   }

   private void instanceHandler(NonXDSElement command, XDSCommandResultDocument result) throws WriteException {
      this.trace.trace("instanceHandler start", 1);
      HashMap<String, String> data = new HashMap<>();
      XmlDocument xmlDoc = new XmlDocument(command.domDocument());

      XDSInstanceDocument instance;
      try {
         instance = new XDSInstanceDocument(xmlDoc, this.trace);
      } catch (XDSParseException e) {
         this.trace.trace(e.getClass().getName() + "-" + e.getMessage(), 1);
         return;
      }

      for (Object __ie : instance.extractInstanceElements()) {
         XDSInstanceElement instanceElem = (XDSInstanceElement) __ie;
         for (Object __ae : instanceElem.extractAttrElements()) {
            XDSAttrElement instanceAttr = (XDSAttrElement) __ae;
            this.trace.trace("instanceHandler: attr-name  == " + Util.toLiteral(instanceAttr.getAttrName()), 2);
            List<XDSValueElement> valueList = instanceAttr.extractValueElements();
            String attrName = instanceAttr.getAttrName();
            this.addValueList2Map(data, valueList, attrName);
         }

         this.addRecord(data);
      }
   }

   private void addHandler(XDSAddElement add, XDSCommandResultDocument result) throws WriteException {
      this.trace.trace("addHandler start", 1);
      HashMap<String, String> data = new HashMap<>();

      for (Object __aa : add.extractAddAttrElements()) {
         XDSAddAttrElement addAttr = (XDSAddAttrElement) __aa;
         this.trace.trace("addHandler: attr-name  == " + Util.toLiteral(addAttr.getAttrName()), 2);
         List<XDSValueElement> valueList = addAttr.extractValueElements();
         String attrName = addAttr.getAttrName();
         this.addValueList2Map(data, valueList, attrName);
      }

      this.addRecord(data);
      String fieldName = this.driver.getAssociationField(data);
      if (fieldName != null && !fieldName.trim().equals("")) {
         XDSAddAssociationElement associationElem = result.appendAddAssociationElement();
         associationElem.appendText(fieldName);
         associationElem.setDestDN(add.getSrcDN());
         associationElem.setEventID(add.getEventID());
      }
   }

   private void startFile(HashMap<String, String> data) throws WriteException {
      IFileNameStrategy fileNamer = (IFileNameStrategy)this.strategyMap.get(FileDriverSubscriptionShim.Strategies.FILENAMER);
      IFileWriteStrategy fileWriter = (IFileWriteStrategy)this.strategyMap.get(FileDriverSubscriptionShim.Strategies.FILEWRITER);
      synchronized (this.fileLock) {
         this.newFileName = fileNamer.getNewFileName(data);
         File f = new File(this.workDir, this.newFileName);
         fileWriter.openFile(f);
         this.trace.trace("Starting new file " + f.getPath(), 3);
         this.isFileOpen = true;
         this.fireAfterFileOpened(f);
      }
   }

   private void addRecord(HashMap<String, String> data) throws WriteException {
      IFileStartStrategy fileStarter = (IFileStartStrategy)this.strategyMap.get(FileDriverSubscriptionShim.Strategies.FILESTARTER);
      IFileWriteStrategy fileWriter = (IFileWriteStrategy)this.strategyMap.get(FileDriverSubscriptionShim.Strategies.FILEWRITER);
      synchronized (this.fileLock) {
         if (!this.isFileOpen || fileStarter.requiresNewFile(data)) {
            this.finishFile();
            this.startFile(data);
         }

         this.trace.trace("Appending record to file.", 3);
         this.fireBeforeRecordAdded(data);
         fileWriter.writeRecord(data);
         if (this.currentFileRecordCount < 0) {
            this.currentFileRecordCount = 1;
         } else {
            this.currentFileRecordCount++;
         }

         if (this.totalRecordCount < 0) {
            this.totalRecordCount = 1;
         } else {
            this.totalRecordCount++;
         }
      }

      this.fireAfterRecordAdded(data);
   }

   private void fireAfterRecordAdded(HashMap<String, String> data) {
      synchronized (this.fileListeners) {
         for (ISubscriberFileListener listener : this.fileListeners) {
            try {
               listener.afterRecordAdded(null);
            } catch (Throwable th) {
               this.trace.trace("Error while notifying fileListener:", 0);
               Util.printStackTrace(this.trace, th);
            }
         }
      }
   }

   private void fireBeforeRecordAdded(HashMap<String, String> data) {
      synchronized (this.fileListeners) {
         for (ISubscriberFileListener listener : this.fileListeners) {
            try {
               listener.beforeRecordAdded(null);
            } catch (Throwable th) {
               this.trace.trace("Error while notifying fileListener:", 0);
               Util.printStackTrace(this.trace, th);
            }
         }
      }
   }

   private void fireAfterFileOpened(File f) {
      synchronized (this.fileListeners) {
         for (ISubscriberFileListener listener : this.fileListeners) {
            try {
               listener.afterFileOpened(null);
            } catch (Throwable th) {
               this.trace.trace("Error while notifying fileListener:", 0);
               Util.printStackTrace(this.trace, th);
            }
         }
      }
   }

   private void fireAfterFileClosed() {
      synchronized (this.fileListeners) {
         for (ISubscriberFileListener listener : this.fileListeners) {
            try {
               listener.afterFileClose(null);
            } catch (Throwable th) {
               this.trace.trace("Error while notifying fileListener:", 0);
               Util.printStackTrace(this.trace, th);
            }
         }
      }
   }

   private void appendDriverIdentityInfo(XDSCommandResultDocument result) {
      if (result != null) {
         String driverID = "<instance class-name=\"__driver_identification_class__\"><attr attr-name=\"driver-id\"><value type=\"string\">SVCGENFILE</value></attr><attr attr-name=\"driver-version\"><value type=\"string\">3.5.2</value></attr><attr attr-name=\"min-activation-version\"><value type=\"string\">0</value></attr></instance>";
         XDSUtil.appendXML(result.domIOElement(), driverID);
      }
   }

   @Override
   public void shutdown(XDSResultDocument reasonXml) {
      synchronized (this.fileLock) {
         if (this.shutdownHook != null) {
            Runtime.getRuntime().removeShutdownHook(this.shutdownHook);
         }

         this.shutdownHook = null;
         this.trace.trace("shutdown", 1);
         if (this.isFileOpen) {
            try {
               this.finishFile();
            } catch (WriteException e) {
               StatusAttributes attrs = StatusAttributes.factory(StatusLevel.FATAL, StatusType.DRIVER_GENERAL, null);
               Util.appendStatus(reasonXml, attrs, "Fatal error. Stopping driver.", e, false, null);
            }
         }

         for (IStrategy aStrategy : this.strategyMap.values()) {
            if (aStrategy instanceof IShutdown) {
               ((IShutdown)aStrategy).onShutdown(reasonXml);
            }
         }
      }
   }

   void appendStateInfo(StateDocument doc) {
      if (doc != null) {
         String state = "<init-params><subscriber-state>"
            + (this.totalRecordCount > 0 ? "<addCount>" + String.valueOf(this.totalRecordCount) + "</" + "addCount" + ">" : "")
            + "</subscriber-state>"
            + "</init-params>";
         XDSUtil.appendXML(doc.domIOElement(), state);
      }
   }

   @Override
   public boolean finishFile() throws WriteException {
      IFileWriteStrategy fileWriter = (IFileWriteStrategy)this.strategyMap.get(FileDriverSubscriptionShim.Strategies.FILEWRITER);
      synchronized (this.fileLock) {
         if (this.isFileOpen) {
            this.trace.trace("Closing file", 3);
            File tmpResult = fileWriter.close();
            this.isFileOpen = false;
            this.currentFileRecordCount = -1;
            this.fireAfterFileClosed();
            if (this.localCopyDir != null) {
               try {
                  this.trace.trace("Creating a local copy of your file in " + this.localCopyDir, 0);
                  File localCopy = new File(this.localCopyDir, this.newFileName);
                  Files.copy(tmpResult.toPath(), localCopy.toPath(), StandardCopyOption.REPLACE_EXISTING);
               } catch (Exception e) {
                  this.trace.trace("Exception while creating a local copy. This exception will be ignored in favour of the actual destination copy.", 0);
                  Util.printStackTrace(this.trace, e);
               }
            }

            File result = new File(this.destDir, this.newFileName);
            if (!Util.moveFile(this.trace, tmpResult, result)) {
               this.trace.trace("Unable to move the file. See trace for reason.", 1);
               throw new WriteException("Unable to move the file. See trace for reason.", null);
            }

            this.trace.trace("File closed", 3);
            IPostProcessStrategy postProcess = (IPostProcessStrategy)this.strategyMap.get(FileDriverSubscriptionShim.Strategies.FILEPOSTPROCESS);
            if (postProcess != null) {
               this.trace.trace("finishFile() postprocess.doProcess() begin", 3);
               postProcess.doPostProcess(result);
               this.trace.trace("finishFile() postprocess.doProcess() end", 3);
            }

            this.trace.trace("finishFile() end", 3);
            return true;
         } else {
            return false;
         }
      }
   }

   @Override
   public Object getFileLock() {
      return this.fileLock;
   }

   @Override
   public int getCurrentFileRecordCount() {
      return this.currentFileRecordCount;
   }

   @Override
   public boolean isFileOpen() {
      synchronized (this.fileLock) {
         return this.isFileOpen;
      }
   }

   @Override
   public void addFileListener(ISubscriberFileListener listener) {
      synchronized (this.fileListeners) {
         this.fileListeners.add(listener);
      }
   }

   @Override
   public void removeFileListener(ISubscriberFileListener listener) {
      synchronized (this.fileListeners) {
         this.fileListeners.remove(listener);
      }
   }

   @Override
   public ConnectionInfo getConnectionInfo() {
      return this.connectInfo;
   }

   private enum Parameters {
      SUB_FILE_NAME_STRATEGY("sub_FileNameStrategy", RequiredConstraint.REQUIRED, SimpleDateFormatFileNameStrategy.class.getName()),
      SUB_FILE_START_STRATEGY("sub_FileStartStrategy", RequiredConstraint.REQUIRED, BasicNewFileDecider.class.getName()),
      SUB_FILE_WRITE_STRATEGY("sub_FileWriteStrategy", RequiredConstraint.REQUIRED, DummyFileWriter.class.getName()),
      SUB_WORK_DIR("sub_WorkDir", RequiredConstraint.REQUIRED, "/var/opt/temp"),
      SUB_DEST_DIR("sub_DestFolder", RequiredConstraint.REQUIRED, "/var/opt"),
      SUB_LOCAL_COPY_PATH("sub_LocalCopyPath", null, ""),
      SUB_FILE_POSTPROCESS_STRATEGY("sub_PostProcessStrategy", RequiredConstraint.REQUIRED, ExternalExec.class.getName());

      private String name;
      private String defaultValue;
      private Constraint constraint;

      Parameters(String name, Constraint constraint, String defaultValue) {
         this.name = name;
         this.defaultValue = defaultValue;
         this.constraint = constraint;
      }

      public String getValueFor(Map<String, Parameter> subParams) {
         return subParams.get(this.name).toString();
      }

      public static Map<String, Parameter> getIDMParameters() {
         FileDriverSubscriptionShim.Parameters[] values = values();
         Map<String, Parameter> result = new HashMap<>(values.length);
         FileDriverSubscriptionShim.Parameters[] var5 = values;
         int var4 = values.length;

         for (int var3 = 0; var3 < var4; var3++) {
            FileDriverSubscriptionShim.Parameters subscriptionShimParameter = var5[var3];
            Parameter param = new Parameter(subscriptionShimParameter.name, subscriptionShimParameter.defaultValue, DataType.STRING);
            if (subscriptionShimParameter.constraint != null) {
               param.add(subscriptionShimParameter.constraint);
            }

            result.put(subscriptionShimParameter.name, param);
         }

         return result;
      }
   }

   private final class ShutdownHook extends Thread {
      private ShutdownHook() {
      }

      @Override
      public void run() {
         try {
            FileDriverSubscriptionShim.this.finishFile();
         } catch (Throwable e) {
            e.printStackTrace();
         }
      }
   }

   private enum Strategies {
      FILENAMER(FileDriverSubscriptionShim.Parameters.SUB_FILE_NAME_STRATEGY, IFileNameStrategy.class),
      FILESTARTER(FileDriverSubscriptionShim.Parameters.SUB_FILE_START_STRATEGY, IFileStartStrategy.class),
      FILEWRITER(FileDriverSubscriptionShim.Parameters.SUB_FILE_WRITE_STRATEGY, IFileWriteStrategy.class),
      FILEPOSTPROCESS(FileDriverSubscriptionShim.Parameters.SUB_FILE_POSTPROCESS_STRATEGY, IPostProcessStrategy.class);

      private FileDriverSubscriptionShim.Parameters parameter;
      private Class<?> interfaceClass;

      Strategies(FileDriverSubscriptionShim.Parameters paramDef, Class<?> interfaceClass) {
         this.parameter = paramDef;
         this.interfaceClass = interfaceClass;
      }
   }
}
