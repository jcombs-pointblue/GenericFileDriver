package info.vancauwenberge.filedriver.filewriter;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.Constraint;
import com.novell.nds.dirxml.driver.xds.DataType;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.XDSParameterException;
import info.vancauwenberge.filedriver.api.AbstractStrategy;
import info.vancauwenberge.filedriver.api.IDriver;
import info.vancauwenberge.filedriver.api.IFileWriteStrategy;
import info.vancauwenberge.filedriver.exception.WriteException;
import info.vancauwenberge.filedriver.shim.driver.GenericFileDriverShim;
import info.vancauwenberge.filedriver.util.Util;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.StringReader;
import java.nio.charset.Charset;
import java.util.Map;
import javax.xml.transform.Result;
import javax.xml.transform.Source;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerConfigurationException;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;

public class XMLFileWriter extends AbstractStrategy implements IFileWriteStrategy {
   private String encoding;
   private String rootElement;
   private String recordElement;
   private String xslt;
   private String[] schema;
   private BufferedWriter bos;
   private File theFile;
   private static final String[][] replaceString = new String[][]{{"&amp;", "&"}, {"&quot;", "\""}, {"&lt;", "<"}, {"&gt;", ">"}, {"&apos;", "'"}};
   private Transformer xsltTransformer;
   private Trace trace;

   @Override
   public void init(Trace trace, Map<String, Parameter> driverParams, IDriver driver) throws XDSParameterException {
      this.trace = trace;
      trace.trace(" Initialization.", 3);
      this.encoding = getStringValueFor(XMLFileWriter.Parameters.XML_FILE_WRITE_ENCODING, driverParams);

      try {
         Charset.forName(this.encoding);
      } catch (Exception e) {
         throw new XDSParameterException("Encoding not supported:" + e.getClass().getName() + "-" + e.getMessage());
      }

      this.rootElement = getStringValueFor(XMLFileWriter.Parameters.XML_FILE_WRITE_ROOT_ELEMENT, driverParams);
      this.recordElement = getStringValueFor(XMLFileWriter.Parameters.XML_FILE_WRITE_RECORD_ELEMENT, driverParams);
      this.xslt = getStringValueFor(XMLFileWriter.Parameters.XML_FILE_WRITE_XSL, driverParams);
      if ("".equals(this.encoding) || this.encoding == null) {
         this.encoding = Util.getSystemDefaultEncoding();
         trace.trace("No encoding given. Using system default of " + this.encoding, 1);
      }

      this.schema = GenericFileDriverShim.getSchemaAsArray(driverParams);
      if (!"".equals(this.xslt)) {
         TransformerFactory factory = TransformerFactory.newInstance();
         StreamSource xslSource = new StreamSource(new StringReader(this.xslt));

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

      trace.trace(" Initialization completed", 3);
      trace.trace(" Encoding:" + this.encoding, 3);
      trace.trace(" RootElement:" + this.rootElement, 3);
      trace.trace(" RecordElement:" + this.recordElement, 3);
      trace.trace(" Xslt:" + this.xslt, 3);
      trace.trace(" Xslt:" + this.xslt, 3);
      trace.trace(" XsltTransformer:" + this.xsltTransformer, 3);
   }

   @Override
   public void openFile(File f) throws WriteException {
      this.trace.trace(" Initializing new file:" + f.getName(), 3);

      try {
         FileOutputStream fos = new FileOutputStream(f);
         OutputStreamWriter osw = new OutputStreamWriter(fos, this.encoding);
         this.bos = new BufferedWriter(osw);
         this.theFile = f;
         this.bos.write("<?xml version=\"1.0\" encoding=\"" + this.encoding + "\"?>");
         this.bos.newLine();
         this.bos.write("<");
         this.bos.write(this.rootElement);
         this.bos.write(">");
         this.bos.newLine();
      } catch (Exception e) {
         Util.printStackTrace(this.trace, e);
         throw new WriteException(e);
      }

      this.trace.trace(" Initializing new file completed.", 3);
   }

   private String escapeXML(String input) {
      String tmp = input;

      for (int i = 0; i < replaceString.length; i++) {
         String[] replacer = replaceString[i];
         tmp = tmp.replaceAll(replacer[1], replacer[0]);
      }

      return tmp;
   }

   @Override
   public void writeRecord(Map<String, String> m) throws WriteException {
      this.trace.trace(" Writing record to file.", 3);

      try {
         this.bos.write("<");
         this.bos.write(this.recordElement);
         this.bos.write(">");
         this.bos.newLine();

         for (int i = 0; i < this.schema.length; i++) {
            String fieldName = this.schema[i];
            String value = m.get(fieldName);
            if (value == null) {
               this.writeEmptyValue(fieldName);
            } else {
               this.writeValue(fieldName, value);
            }
         }

         this.bos.write("</");
         this.bos.write(this.recordElement);
         this.bos.write(">");
         this.bos.newLine();
      } catch (IOException e) {
         Util.printStackTrace(this.trace, e);
         throw new WriteException(e);
      }

      this.trace.trace(" Writing record to file completed.", 3);
   }

   private void writeValue(String fieldName, String value) throws IOException {
      this.bos.write("<");
      this.bos.write(fieldName);
      this.bos.write(">");
      this.bos.write(this.escapeXML(value));
      this.bos.write("</");
      this.bos.write(fieldName);
      this.bos.write(">");
      this.bos.newLine();
   }

   private void writeEmptyValue(String fieldName) throws IOException {
      this.bos.write("<");
      this.bos.write(fieldName);
      this.bos.write("/>");
      this.bos.newLine();
   }

   private File transformFile(File initialFile) throws TransformerException, IOException {
      InputStreamReader isr = new InputStreamReader(new FileInputStream(initialFile), this.encoding);
      Source source = new StreamSource(isr);
      File targetFile = new File(initialFile.getParent(), initialFile.getName() + ".transformed");
      OutputStreamWriter fis = new OutputStreamWriter(new FileOutputStream(targetFile), this.encoding);
      Result result = new StreamResult(fis);
      this.xsltTransformer.transform(source, result);
      fis.close();
      return targetFile;
   }

   @Override
   public File close() throws WriteException {
      this.trace.trace(" Closing file.", 3);

      try {
         this.bos.write("</");
         this.bos.write(this.rootElement);
         this.bos.write(">");
         this.bos.newLine();
         this.bos.close();
         if (!"".equals(this.xslt) && this.xslt != null) {
            try {
               return this.transformFile(this.theFile);
            } catch (TransformerException e1) {
               Util.printStackTrace(this.trace, e1);
               throw new WriteException(e1);
            }
         } else {
            return this.theFile;
         }
      } catch (IOException e) {
         Util.printStackTrace(this.trace, e);
         throw new WriteException(e);
      } finally {
         this.trace.trace(" Closing file completed.", 3);
      }
   }

   @Override
   public <E extends Enum<?> & AbstractStrategy.IStrategyParameters> Class<E> getParametersEnum() {
      return (Class<E>)XMLFileWriter.Parameters.class;
   }

   enum Parameters implements AbstractStrategy.IStrategyParameters {
      XML_FILE_WRITE_ROOT_ELEMENT {
         @Override
         public String getParameterName() {
            return "xmlWriter_RootName";
         }

         @Override
         public String getDefaultValue() {
            return "root";
         }
      },
      XML_FILE_WRITE_RECORD_ELEMENT {
         @Override
         public String getParameterName() {
            return "xmlWriter_RecordName";
         }

         @Override
         public String getDefaultValue() {
            return "record";
         }
      },
      XML_FILE_WRITE_ENCODING {
         @Override
         public String getParameterName() {
            return "xmlWriter_ForcedEncoding";
         }

         @Override
         public String getDefaultValue() {
            return Charset.defaultCharset().name();
         }
      },
      XML_FILE_WRITE_XSL {
         @Override
         public String getParameterName() {
            return "xmlWriter_PostXSL";
         }

         @Override
         public String getDefaultValue() {
            return "";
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
         return DataType.STRING;
      }

      @Override
      public Constraint[] getConstraints() {
         return null;
      }
   }
}
