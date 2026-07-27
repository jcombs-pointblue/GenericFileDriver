package info.vancauwenberge.filedriver.filereader.xml;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.Constraint;
import com.novell.nds.dirxml.driver.xds.DataType;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.XDSParameterException;
import info.vancauwenberge.filedriver.api.AbstractStrategy;
import info.vancauwenberge.filedriver.api.IFileReadStrategy;
import info.vancauwenberge.filedriver.exception.ReadException;
import info.vancauwenberge.filedriver.filepublisher.IPublisher;
import info.vancauwenberge.filedriver.filereader.RecordQueue;
import info.vancauwenberge.filedriver.shim.driver.GenericFileDriverShim;
import info.vancauwenberge.filedriver.util.Util;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.InputStreamReader;
import java.io.UnsupportedEncodingException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpression;
import javax.xml.xpath.XPathExpressionException;
import javax.xml.xpath.XPathFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

public class XPathXMLFileReader extends AbstractStrategy implements IFileReadStrategy {
   private RecordQueue queue;
   private Thread parsingThread;
   private String[] tagNames = null;
   private String encoding = "ISO-8859-1";
   private Trace trace;
   private DocumentBuilder builder;
   private ArrayList<XPathExpression> xPathExpressions;
   private XPathExpression xpathRecordNodeSet;

   @Override
   public <E extends Enum<?> & AbstractStrategy.IStrategyParameters> Class<E> getParametersEnum() {
      return (Class<E>)XPathXMLFileReader.Parameters.class;
   }

   @Override
   public void init(Trace trace, Map<String, Parameter> driverParams, IPublisher publisher) throws XDSParameterException {
      try {
         this.trace = trace;
         if (trace.getTraceLevel() > 3) {
            trace.trace("XPathXMLFileReader.init() driverParams:" + driverParams);
         }

         this.encoding = getStringValueFor(XPathXMLFileReader.Parameters.FORCED_ENCODING, driverParams);
         if ("".equals(this.encoding)) {
            this.encoding = null;
         }

         DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
         this.builder = factory.newDocumentBuilder();
         XPathFactory xPathfactory = XPathFactory.newInstance();
         XPath xpath = xPathfactory.newXPath();
         String xPathExpressionsParam = getStringValueFor(XPathXMLFileReader.Parameters.XPATH_EXPRESSIONS, driverParams);
         String[] expressions = xPathExpressionsParam.split(",");
         this.xPathExpressions = new ArrayList<>();
         List<String> fieldNames = new ArrayList<>();
         StringBuilder thisExpr = new StringBuilder();
         String[] var14 = expressions;
         int var13 = expressions.length;

         for (int i = 0; i < var13; i++) {
            String anExpression = var14[i];

            try {
               if (thisExpr.length() > 0) {
                  thisExpr.append(',').append(anExpression);
               } else {
                  thisExpr.append(anExpression);
               }

               XPathExpression expr = xpath.compile(thisExpr.toString());
               trace.trace("Valid XPAth compiled:" + thisExpr.toString(), 3);
               fieldNames.add(thisExpr.toString());
               this.xPathExpressions.add(expr);
               thisExpr.setLength(0);
            } catch (Exception e) {
               trace.trace("Illigal XPAth found, trying to merge with next:" + anExpression, 2);
            }
         }

         if (thisExpr.length() > 0) {
            throw new XDSParameterException("Invalid XPath. Renaming part:" + thisExpr.toString());
         }

         if (getBoolValueFor(XPathXMLFileReader.Parameters.USE_DRIVER_SCHEMA, driverParams)) {
            this.tagNames = GenericFileDriverShim.getSchemaAsArray(driverParams);
            if (this.tagNames.length < fieldNames.size()) {
               String[] extendedTagNames = new String[fieldNames.size()];
               System.arraycopy(this.tagNames, 0, extendedTagNames, 0, this.tagNames.length);

               for (int i = this.tagNames.length; i < extendedTagNames.length; i++) {
                  extendedTagNames[i] = "field" + i;
               }

               this.tagNames = extendedTagNames;
            }
         } else {
            this.tagNames = new String[fieldNames.size()];

            for (int i = 0; i < this.tagNames.length; i++) {
               this.tagNames[i] = fieldNames.get(i).replaceAll("[^a-zA-Z0-9]", "_");
            }
         }

         String xPathRecordParam = getStringValueFor(XPathXMLFileReader.Parameters.XPATH_RECORD_NODESET, driverParams);
         this.xpathRecordNodeSet = xpath.compile(xPathRecordParam);
      } catch (ParserConfigurationException e1) {
         Util.printStackTrace(trace, e1);
         throw new XDSParameterException(e1.getClass().getName() + ":" + e1.getMessage());
      } catch (XPathExpressionException e) {
         Util.printStackTrace(trace, e);
         throw new XDSParameterException(e.getClass().getName() + ":" + e.getMessage());
      }
   }

   @Override
   public void openFile(File initialFile) throws ReadException {
      try {
         InputSource is = this.getEncodedInputSource(initialFile);
         final Document doc = this.builder.parse(is);
         this.queue = new RecordQueue();
         this.parsingThread = new Thread() {
            @Override
            public void run() {
               try {
                  NodeList nodes = (NodeList)XPathXMLFileReader.this.xpathRecordNodeSet.evaluate(doc, XPathConstants.NODESET);

                  for (int i = 0; i < nodes.getLength(); i++) {
                     Map<String, String> record = new HashMap<>();

                     for (int j = 0; j < XPathXMLFileReader.this.xPathExpressions.size(); j++) {
                        XPathExpression anExpression = XPathXMLFileReader.this.xPathExpressions.get(j);
                        String value = null;

                        try {
                           Node result = (Node)anExpression.evaluate(nodes.item(i), XPathConstants.NODE);
                           switch (result.getNodeType()) {
                              case 2:
                              case 3:
                              case 4:
                              case 8:
                                 value = result.getNodeValue();
                                 break;
                              case 5:
                              case 6:
                              case 7:
                              default:
                                 value = result.getNodeName();
                           }
                        } catch (Exception e) {
                           try {
                              value = (String)anExpression.evaluate(nodes.item(i), XPathConstants.STRING);
                           } catch (Exception e3) {
                              value = ((Boolean)anExpression.evaluate(nodes.item(i), XPathConstants.BOOLEAN)).toString();
                           }
                        }

                        record.put(XPathXMLFileReader.this.tagNames[j], value);
                     }

                     XPathXMLFileReader.this.queue.addRecord(record);
                  }

                  XPathXMLFileReader.this.queue.setFinished();
               } catch (Exception e) {
                  Util.printStackTrace(XPathXMLFileReader.this.trace, e);
                  XPathXMLFileReader.this.queue.setFinishedInError(e);
               }
            }
         };
         this.parsingThread.setName("XMLParser");
         this.parsingThread.start();
      } catch (Exception e1) {
         Util.printStackTrace(this.trace, e1);
         throw new ReadException("Exception while handeling XML document:" + e1.getClass().getName() + " - " + e1.getMessage(), e1);
      }
   }

   private InputSource getEncodedInputSource(File targetFile) throws UnsupportedEncodingException, FileNotFoundException {
      InputSource source;
      if (this.encoding != null) {
         InputStreamReader fis = new InputStreamReader(new FileInputStream(targetFile), this.encoding);
         source = new InputSource(fis);
      } else {
         source = new InputSource(new FileInputStream(targetFile));
      }

      return source;
   }

   @Override
   public Map<String, String> readRecord() throws ReadException {
      try {
         return this.queue.getNextRecord();
      } catch (Exception e) {
         throw new ReadException(e);
      }
   }

   @Override
   public void close() throws ReadException {
      this.queue = null;
      if (this.parsingThread.isAlive()) {
         this.trace.trace("WARN: parsing thread is still alive...", 1);

         try {
            this.parsingThread.join();
         } catch (InterruptedException e) {
            e.printStackTrace();
         }
      }

      this.parsingThread = null;
   }

   @Override
   public String[] getActualSchema() {
      return this.tagNames;
   }

   protected enum Parameters implements AbstractStrategy.IStrategyParameters {
      USE_DRIVER_SCHEMA("xmlxpathReader_UseDriverSchema", "true", DataType.BOOLEAN),
      FORCED_ENCODING("xmlxpathReader_forcedEncoding", null, DataType.STRING),
      XPATH_EXPRESSIONS("xmlxpathReader_attributeXpaths", null, DataType.STRING),
      XPATH_RECORD_NODESET("xmlxpathReader_recordXpath", "/", DataType.STRING);

      private final String name;
      private final String defaultValue;
      private final DataType dataType;

      Parameters(String name, String defaultValue, DataType dataType) {
         this.name = name;
         this.defaultValue = defaultValue;
         this.dataType = dataType;
      }

      @Override
      public String getParameterName() {
         return this.name;
      }

      @Override
      public String getDefaultValue() {
         return this.defaultValue;
      }

      @Override
      public DataType getDataType() {
         return this.dataType;
      }

      @Override
      public Constraint[] getConstraints() {
         return null;
      }
   }
}
