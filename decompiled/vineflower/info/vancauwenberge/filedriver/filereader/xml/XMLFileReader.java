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
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.StringReader;
import java.io.UnsupportedEncodingException;
import java.util.Map;
import javax.xml.transform.Result;
import javax.xml.transform.Source;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerConfigurationException;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;
import org.xml.sax.InputSource;
import org.xml.sax.XMLReader;
import org.xml.sax.helpers.XMLReaderFactory;

public class XMLFileReader extends AbstractStrategy implements IFileReadStrategy {
   private RecordQueue queue;
   private Thread parsingThread;
   private boolean useTagNames = true;
   private String[] tagNames;
   private Transformer xsltTransformer;
   private SaxHandler handler = null;
   private String encoding = "ISO-8859-1";
   private Trace trace;

   @Override
   public <E extends Enum<?> & AbstractStrategy.IStrategyParameters> Class<E> getParametersEnum() {
      return (Class<E>)XMLFileReader.Parameters.class;
   }

   @Override
   public void init(Trace trace, Map<String, Parameter> driverParams, IPublisher publisher) throws XDSParameterException {
      this.trace = trace;
      this.useTagNames = getBoolValueFor(XMLFileReader.Parameters.USE_TAG_NAMES, driverParams);
      this.tagNames = GenericFileDriverShim.getSchemaAsArray(driverParams);
      this.encoding = getStringValueFor(XMLFileReader.Parameters.FORCED_ENCODING, driverParams);
      if ("".equals(this.encoding)) {
         this.encoding = null;
      }

      String preXslt = getStringValueFor(XMLFileReader.Parameters.PRE_XSLT, driverParams);
      if (preXslt != null && !"".equals(preXslt.trim())) {
         TransformerFactory factory = TransformerFactory.newInstance();
         StreamSource xslSource = new StreamSource(new StringReader(preXslt));

         try {
            this.xsltTransformer = factory.newTransformer(xslSource);
            if (this.encoding != null) {
               this.xsltTransformer.setOutputProperty("encoding", this.encoding);
            }
         } catch (TransformerConfigurationException e) {
            Util.printStackTrace(trace, e);
            throw new XDSParameterException("Error creating XSLT transformer:" + e.getMessage());
         }
      }
   }

   @Override
   public void openFile(File initialFile) throws ReadException {
      try {
         File targetFile;
         if (this.xsltTransformer != null) {
            targetFile = this.transformFile(initialFile);
         } else {
            targetFile = initialFile;
         }

         final InputSource is = this.getEncodedInputSource(targetFile);
         final XMLReader xr = XMLReaderFactory.createXMLReader();
         this.handler = new SaxHandler(this.useTagNames, this.tagNames);
         xr.setContentHandler(this.handler);
         xr.setErrorHandler(this.handler);
         this.queue = this.handler.getQueue();
         this.parsingThread = new Thread() {
            @Override
            public void run() {
               try {
                  xr.parse(is);
               } catch (Exception e) {
                  Util.printStackTrace(XMLFileReader.this.trace, e);
                  XMLFileReader.this.queue.setFinishedInError(e);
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

   private File transformFile(File initialFile) throws TransformerException, IOException {
      Source source;
      if (this.encoding != null) {
         InputStreamReader fis = new InputStreamReader(new FileInputStream(initialFile), this.encoding);
         source = new StreamSource(fis);
      } else {
         source = new StreamSource(initialFile);
      }

      File targetFile = new File(initialFile.getParent(), initialFile.getName() + ".transformed");
      if (targetFile.exists()) {
         targetFile.delete();
      }

      if (this.encoding != null) {
         OutputStreamWriter fis = new OutputStreamWriter(new FileOutputStream(targetFile), this.encoding);
         Result result = new StreamResult(fis);
         this.xsltTransformer.transform(source, result);
         fis.close();
      } else {
         Result result = new StreamResult(new FileOutputStream(targetFile));
         this.xsltTransformer.transform(source, result);
      }

      return targetFile;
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
      this.handler = null;
   }

   @Override
   public String[] getActualSchema() {
      return this.handler.getCurrentSchema();
   }

   protected enum Parameters implements AbstractStrategy.IStrategyParameters {
      USE_TAG_NAMES("xmlReader_useTagNames", "true", DataType.BOOLEAN),
      PRE_XSLT("xmlReader_preXslt", "", DataType.STRING),
      FORCED_ENCODING("xmlReader_forcedEncoding", null, DataType.STRING);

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
