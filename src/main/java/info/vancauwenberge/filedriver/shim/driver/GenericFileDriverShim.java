package info.vancauwenberge.filedriver.shim.driver;

import com.novell.nds.dirxml.driver.ClassFilter;
import com.novell.nds.dirxml.driver.DriverFilter;
import com.novell.nds.dirxml.driver.DriverShim;
import com.novell.nds.dirxml.driver.PublicationShim;
import com.novell.nds.dirxml.driver.SubscriptionShim;
import com.novell.nds.dirxml.driver.XmlCommandProcessor;
import com.novell.nds.dirxml.driver.XmlDocument;
import com.novell.nds.dirxml.driver.xds.Constraint;
import com.novell.nds.dirxml.driver.xds.DataType;
import com.novell.nds.dirxml.driver.xds.EnumConstraint;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.QueryScope;
import com.novell.nds.dirxml.driver.xds.RequiredConstraint;
import com.novell.nds.dirxml.driver.xds.StatusLevel;
import com.novell.nds.dirxml.driver.xds.StatusType;
import com.novell.nds.dirxml.driver.xds.XDSAttrDefElement;
import com.novell.nds.dirxml.driver.xds.XDSAttrElement;
import com.novell.nds.dirxml.driver.xds.XDSClassDefElement;
import com.novell.nds.dirxml.driver.xds.XDSComponentElement;
import com.novell.nds.dirxml.driver.xds.XDSInitDocument;
import com.novell.nds.dirxml.driver.xds.XDSInstanceElement;
import com.novell.nds.dirxml.driver.xds.XDSParseException;
import com.novell.nds.dirxml.driver.xds.XDSQueryDocument;
import com.novell.nds.dirxml.driver.xds.XDSQueryResultDocument;
import com.novell.nds.dirxml.driver.xds.XDSResultDocument;
import com.novell.nds.dirxml.driver.xds.XDSSchemaDefElement;
import com.novell.nds.dirxml.driver.xds.XDSSchemaResultDocument;
import com.novell.nds.dirxml.driver.xds.XDSStatusElement;
import com.novell.nds.dirxml.driver.xds.XDSValueElement;
import com.novell.nds.dirxml.driver.xds.util.StatusAttributes;
import com.novell.nds.dirxml.driver.xds.util.XDSUtil;
import com.novell.soa.script.mozilla.javascript.Context;
import com.novell.xml.util.Base64Codec;
import info.vancauwenberge.filedriver.api.IDriver;
import info.vancauwenberge.filedriver.api.ISubscriberShim;
import info.vancauwenberge.filedriver.shim.FileDriverPublicationShim;
import info.vancauwenberge.filedriver.shim.FileDriverSubscriptionShim;
import info.vancauwenberge.filedriver.util.EcmascriptBuilder;
import info.vancauwenberge.filedriver.util.Util;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class GenericFileDriverShim extends AbstractDriverShim implements DriverShim, IDriver {
   private static final String TRACE_SUFFIX = "GenFileDrv";
   private static final String APPLICATION_NAME = "Generic File Driver";
   private FileDriverSubscriptionShim subscriptionShim = null;
   private FileDriverPublicationShim publicationShim = null;
   private String objectClass;
   private String associationField;
   private boolean includeEcmaLibraries = false;
   private String[] schema;
   private String sourceField;
   private EcmascriptBuilder.JsProcessing jsProcessingMode;
   private String jsIdentifierReplacement;
   private Map<String, Parameter> driverParams;
   private EcmascriptBuilder ecmaBuilder;

   public GenericFileDriverShim() {
      this.setDriverRDN("Generic File Driver");
   }

   @Override
   protected Map<String, Parameter> getParameterDefs() {
      this.trace.trace("getInitialDriverParams start", 3);
      GenericFileDriverShim.DriverParam[] parameters = GenericFileDriverShim.DriverParam.values();
      HashMap<String, Parameter> driverParams = new HashMap<>(parameters.length);
      GenericFileDriverShim.DriverParam[] var6 = parameters;
      int var5 = parameters.length;

      for (int var4 = 0; var4 < var5; var4++) {
         GenericFileDriverShim.DriverParam driverParam = var6[var4];
         Parameter param = new Parameter(driverParam.getParamName(), driverParam.getDefaultValue(), driverParam.getDataType());

         for (Constraint constraint : driverParam.getConstraints()) {
            param.add(constraint);
         }

         driverParams.put(param.tagName(), param);
      }

      this.trace.trace("getInitialDriverParams done", 3);
      return driverParams;
   }

   public XmlDocument init(XmlDocument initXML) {
      this.trace.trace("init start", 3);
      XDSResultDocument result = new XDSResultDocument();

      try {
         XDSInitDocument init = new XDSInitDocument(initXML);
         this.setDriverRDN(init.rdn());
         this.setDriverSrcDN(init.srcDN());
         this.setTrace("GenFileDrv");
         this.appendSourceInfo(result);
         this.driverParams = this.getParameterDefs();
         init.parameters(this.driverParams);
         this.objectClass = this.driverParams.get(GenericFileDriverShim.DriverParam.OBJECT_CLASS.getParamName()).toString();
         Object param = this.driverParams.get(GenericFileDriverShim.DriverParam.ASSOCIATION_FIELD.getParamName());
         if (param != null) {
            this.associationField = param.toString();
         }

         param = this.driverParams.get(GenericFileDriverShim.DriverParam.SOURCE_FIELD.getParamName());
         if (param != null) {
            this.sourceField = param.toString();
         }

         this.schema = getSchemaAsArray(this.driverParams);
         param = this.driverParams.get(GenericFileDriverShim.DriverParam.JS_PROCESS.getParamName());
         if (param != null) {
            this.jsProcessingMode = EcmascriptBuilder.JsProcessing.valueOf(param.toString());
         }

         param = this.driverParams.get(GenericFileDriverShim.DriverParam.JS_REPLACEMENT_CHAR.getParamName());
         if (param != null) {
            this.jsIdentifierReplacement = param.toString();
         }

         param = this.driverParams.get(GenericFileDriverShim.DriverParam.INCLUDE_ECMA_LIBRARIES.getParamName());
         if (param != null) {
            this.includeEcmaLibraries = Boolean.parseBoolean(param.toString());
         }

         DriverFilter driverFilter = init.driverFilter();
         this.trace.trace("Filter:" + driverFilter, 3);
         if (driverFilter != null) {
            ClassFilter classFilter = driverFilter.getClassFilter(this.objectClass);
            this.trace.trace("ClassFilter:" + classFilter, 3);
            if (classFilter != null) {
               this.trace.trace("ClassFilter:" + classFilter.toString(), 3);
            }
         }

         this.subscriptionShim = new FileDriverSubscriptionShim(this);
         this.publicationShim = new FileDriverPublicationShim(this);
         StatusAttributes attrs = StatusAttributes.factory(StatusLevel.SUCCESS, StatusType.DRIVER_STATUS, null);
         XDSStatusElement status = XDSUtil.appendStatus(result, attrs, null);
         status.parametersAppend(this.driverParams);
      } catch (Exception e) {
         Util.printStackTrace(this.trace, e);
         StatusAttributes attrs = StatusAttributes.factory(StatusLevel.FATAL, StatusType.DRIVER_STATUS, null);
         XDSUtil.appendStatus(result, attrs, null, e, XDSUtil.appendStackTrace(e), initXML);
      }

      this.trace.trace("init done", 3);
      return result.toXML();
   }

   public XmlDocument shutdown(XmlDocument reasonXML) {
      this.trace.trace("shutdown start", 3);
      XDSResultDocument result = this.newResultDoc();

      try {
         if (this.publicationShim != null) {
            this.publicationShim.shutdown(result);
         }

         if (this.subscriptionShim != null) {
            this.subscriptionShim.shutdown(result);
         }

         StatusAttributes attrs = StatusAttributes.factory(StatusLevel.SUCCESS, StatusType.DRIVER_STATUS, null);
         XDSUtil.appendStatus(result, attrs, null);
      } catch (Exception e) {
         StatusAttributes attrs = StatusAttributes.factory(StatusLevel.FATAL, StatusType.DRIVER_STATUS, null);
         XDSUtil.appendStatus(result, attrs, null, e, true, null);
      }

      this.trace.trace("shutdown done", 3);
      return result.toXML();
   }

   public SubscriptionShim getSubscriptionShim() {
      this.trace.trace("getSubscriptionShim", 3);
      return this.subscriptionShim;
   }

   public PublicationShim getPublicationShim() {
      this.trace.trace("getPublicationShim", 3);
      return this.publicationShim;
   }

   @Override
   public ISubscriberShim getSubscriber() {
      return this.subscriptionShim;
   }

   public XmlDocument getSchema(XmlDocument initXML) {
      this.trace.trace("getSchema start", 3);
      XDSSchemaResultDocument result = new XDSSchemaResultDocument();

      try {
         XmlDocument initResultDoc = this.init(initXML);
         StatusLevel level = Util.getFirstStatus(initResultDoc);
         if (level.compareTo(StatusLevel.WARNING) < 0) {
            result.empty();
            StatusAttributes attrs = StatusAttributes.factory(level, StatusType.DRIVER_STATUS, null);
            String descr = Util.getFirstStatusDescription(initXML);
            XDSUtil.appendStatus(result, attrs, descr, null, false, initXML);
         } else {
            this.appendSourceInfo(result);
            XDSSchemaDefElement schemaDef = result.appendSchemaDefElement();
            schemaDef.setApplicationName("Generic File Driver");
            schemaDef.setHierarchical(true);
            XDSClassDefElement userClassDef = schemaDef.appendClassDefElement();
            userClassDef.setClassName(this.objectClass);
            userClassDef.setContainer(true);
            String[] var12 = this.schema;
            int var11 = this.schema.length;

            for (int var10 = 0; var10 < var11; var10++) {
               String aField = var12[var10];
               XDSAttrDefElement attrDef = userClassDef.appendAttrDefElement();
               attrDef.setAttrName(aField);
               attrDef.setMultiValued(false);
            }

            this.publicationShim.extendSchema(userClassDef, initXML);
            StatusAttributes attrs = StatusAttributes.factory(StatusLevel.SUCCESS, StatusType.DRIVER_GENERAL, null);
            XDSUtil.appendStatus(result, attrs, null);
         }
      } catch (Exception e) {
         Util.printStackTrace(this.trace, e);
         result.empty();
         StatusAttributes attrs = StatusAttributes.factory(StatusLevel.FATAL, StatusType.DRIVER_STATUS, null);
         XDSUtil.appendStatus(result, attrs, null, e, XDSUtil.appendStackTrace(e), initXML);
      }

      this.trace.trace("getSchema done", 3);
      return result.toXML();
   }

   public void onStart(XmlCommandProcessor processor) {
      try {
         Map<Integer, String> jsLibraries;
         if (this.includeEcmaLibraries) {
            jsLibraries = this.getLinkedEcmaLibraries(processor);
         } else {
            jsLibraries = Collections.emptyMap();
         }

         this.ecmaBuilder = this.createEcmaBuilder(processor, jsLibraries);
      } catch (Exception e) {
         Util.printStackTrace(this.trace, e);
         this.trace.trace("Driver's ecmascript libraries not loaded.", 0);

         try {
            this.ecmaBuilder = this.createEcmaBuilder(processor, null);
         } catch (XDSParseException var4) {
         }
      }
   }

   private EcmascriptBuilder createEcmaBuilder(XmlCommandProcessor processor, Map<Integer, String> jsLibraries) throws XDSParseException {
      EcmascriptBuilder ecmaBuilder = new EcmascriptBuilder(this.jsProcessingMode, this.jsIdentifierReplacement);
      if (jsLibraries != null && !jsLibraries.isEmpty()) {
         Set<Integer> keys = jsLibraries.keySet();
         List<Integer> list = new ArrayList<>(keys);
         Collections.sort(list);

         for (Integer index : list) {
            ArrayList<String> readAttrDetails = new ArrayList<>();
            readAttrDetails.add("DirXML-Data");
            XDSQueryDocument queryDetail = Util.createQueryDoc(null, jsLibraries.get(index), null, QueryScope.ENTRY, readAttrDetails, null);
            XmlDocument responseDetail = processor.execute(queryDetail.toXML(), null);
            XDSQueryResultDocument resultDetail = new XDSQueryResultDocument(responseDetail);
            List<XDSInstanceElement> instancesDetail = resultDetail.extractInstanceElements();
            if (instancesDetail != null && instancesDetail.size() == 1) {
               XDSInstanceElement singleton = instancesDetail.get(0);
               List<XDSAttrElement> attrs = singleton.extractAttrElements();
               if (attrs != null) {
                  for (XDSAttrElement xdsAttrElement : attrs) {
                     if ("DirXML-Data".equals(xdsAttrElement.getAttrName())) {
                        for (Object __v : xdsAttrElement.extractValueElements()) {
                           XDSValueElement xdsValueElement = (XDSValueElement) __v;
                           try {
                              byte[] decoded = Base64Codec.decode(xdsValueElement.extractText());
                              ecmaBuilder.addSharedLibrary(new String(decoded, "UTF-8"), jsLibraries.get(index));
                           } catch (IOException e) {
                              this.trace
                                 .trace(
                                    "Failed to decode the given octet string. The ECMAscript library '" + jsLibraries.get(index) + "'will not be included.", 1
                                 );
                           }
                        }
                     }
                  }
               }
            }
         }

         return ecmaBuilder;
      } else {
         return ecmaBuilder;
      }
   }

   private Map<Integer, String> getLinkedEcmaLibraries(XmlCommandProcessor processor) throws XDSParseException {
      List<String> readAttr = new ArrayList<>();
      readAttr.add("DirXML-Policies");
      XDSQueryDocument query = Util.createQueryDoc("DirXML-Driver", this.getDriverSrcDN(), null, QueryScope.ENTRY, readAttr, null);
      XmlDocument response = processor.execute(query.toXML(), null);
      XDSQueryResultDocument result = new XDSQueryResultDocument(response);
      List<XDSInstanceElement> instances = result.extractInstanceElements();
      Map<Integer, String> jsLibraries = new HashMap<>();
      if (instances != null && instances.size() == 1) {
         XDSInstanceElement singleton = instances.get(0);
         List<XDSAttrElement> attrs = singleton.extractAttrElements();
         if (attrs != null) {
            for (XDSAttrElement xdsAttrElement : attrs) {
               if ("DirXML-Policies".equals(xdsAttrElement.getAttrName())) {
                  for (Object __v : xdsAttrElement.extractValueElements()) {
                     XDSValueElement xdsValueElement = (XDSValueElement) __v;
                     List<XDSComponentElement> components = xdsValueElement.extractComponentElements();
                     String dn = null;
                     String index = null;
                     String path = null;

                     for (Object __c : components) {
                        XDSComponentElement xdsComponentElement = (XDSComponentElement) __c;
                        if (xdsComponentElement.getName().equals("level")) {
                           index = xdsComponentElement.extractText();
                        } else if (xdsComponentElement.getName().equals("dn")) {
                           dn = xdsComponentElement.extractText();
                        } else if (xdsComponentElement.getName().equals("interval")) {
                           path = xdsComponentElement.extractText();
                        }
                     }

                     if ("3".equals(path)) {
                        this.trace.trace("Found ECMAscript library:" + dn, 2);
                        jsLibraries.put(Integer.parseInt(index), dn);
                     } else {
                        this.trace.trace("Non ECMAscript policy:" + dn, 2);
                     }
                  }
               }
            }
         }
      }

      return jsLibraries;
   }

   @Override
   public String getAssociationField(Map<String, String> thisRecord) {
      if (this.associationField != null && !this.associationField.equals("")) {
         this.trace.trace("Calculating association value using ecmascript '" + this.associationField + "'", 3);

         try {
            Object result = this.ecmaBuilder
               .evaluateEcmaWithParams(this.trace, thisRecord, this.associationField, GenericFileDriverShim.DriverParam.ASSOCIATION_FIELD.getParamName());
            this.trace.trace("Calculated association: " + result, 3);
            String assValue = Context.toString(result);
            if (assValue != null) {
               assValue = assValue.trim();
            }

            if ("".equals(assValue)) {
               assValue = null;
            }

            return assValue;
         } catch (Exception e) {
            StringBuilder error = new StringBuilder("Error while calculating the association using ecmascript :'");
            error.append(this.associationField)
               .append("'. ")
               .append(e.getClass().getName())
               .append(":")
               .append(e.getMessage())
               .append(".")
               .append("Record read:")
               .append(thisRecord);
            String errorStr = error.toString();
            this.trace.trace(errorStr, 1);
            throw new IllegalArgumentException(errorStr, e);
         }
      } else {
         this.trace.trace("No association script set.", 3);
         return null;
      }
   }

   @Override
   public String getSourceField(Map<String, String> thisRecord) {
      if (this.sourceField != null && !this.sourceField.equals("")) {
         this.trace.trace("Calculating src-dn value using ecmascript '" + this.sourceField + "'", 3);

         try {
            Object result = this.ecmaBuilder
               .evaluateEcmaWithParams(this.trace, thisRecord, this.sourceField, GenericFileDriverShim.DriverParam.SOURCE_FIELD.getParamName());
            this.trace.trace("Calculated src-dn: " + result, 3);
            String srcValue = Context.toString(result);
            if (srcValue != null) {
               srcValue = srcValue.trim().replaceAll("[+=,\\.\\\\]", "-");
               srcValue = srcValue.trim();
            }

            if ("".equals(srcValue)) {
               srcValue = null;
            }

            return srcValue;
         } catch (Exception e) {
            StringBuilder error = new StringBuilder("Error while calculating the src-dn value using ecmascript :'");
            error.append(this.sourceField)
               .append("'. ")
               .append(e.getClass().getName())
               .append(":")
               .append(e.getMessage())
               .append(".")
               .append("Record read:")
               .append(thisRecord);
            String errorStr = error.toString();
            this.trace.trace(errorStr, 1);
            throw new IllegalArgumentException(errorStr, e);
         }
      } else {
         this.trace.trace("No src-dn script set.", 3);
         return null;
      }
   }

   public String[] getSchema() {
      return this.schema;
   }

   public String getObjectClass() {
      return this.objectClass;
   }

   @Override
   public Map<String, Parameter> getDriverParams() {
      return this.driverParams;
   }

   public static String[] getSchemaAsArray(Map<String, Parameter> parammap) {
      String tempFieldNames = parammap.get(GenericFileDriverShim.DriverParam.SCHEMA.getParamName()).toString();
      return tempFieldNames.split(",");
   }

   @Override
   public EcmascriptBuilder getEcmaBuilder() {
      return this.ecmaBuilder;
   }

   public enum DriverParam {
      SCHEMA("schema", "LastName,FirstName,Title,Email,WorkPhone,Fax,WirelessPhone,Description", DataType.STRING, RequiredConstraint.REQUIRED),
      OBJECT_CLASS("objectClass", "User", DataType.STRING, RequiredConstraint.REQUIRED),
      ASSOCIATION_FIELD("association-field-script", null, DataType.STRING),
      INCLUDE_ECMA_LIBRARIES("include-ecma-libraries", "false", DataType.BOOLEAN),
      SOURCE_FIELD("source-field-script", null, DataType.STRING),
      JS_PROCESS(
         "js-processing",
         EcmascriptBuilder.JsProcessing.NOPROCESSING.toString(),
         DataType.STRING,
         RequiredConstraint.REQUIRED,
         EcmascriptBuilder.JsProcessing.values()
      ),
      JS_REPLACEMENT_CHAR("js-replacement-char", "_", DataType.CHAR);

      private final String paramName;
      private final String defaultValue;
      private final List<Constraint> cons;
      private final DataType dataType;

      DriverParam(String paramName, String defaultValue, DataType type) {
         this(paramName, defaultValue, type, null, null);
      }

      DriverParam(String paramName, String defaultValue, DataType type, Constraint cons) {
         this(paramName, defaultValue, type, cons, null);
      }

      DriverParam(String paramName, String defaultValue, DataType type, Constraint cons, Object[] enumConstraint) {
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
}
