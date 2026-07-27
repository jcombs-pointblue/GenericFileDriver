package info.vancauwenberge.filedriver.filereader.xml;

import info.vancauwenberge.filedriver.filereader.RecordQueue;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.XMLReader;
import org.xml.sax.helpers.DefaultHandler;
import org.xml.sax.helpers.XMLReaderFactory;

public class SaxHandler extends DefaultHandler {
   private RecordQueue queue = new RecordQueue();
   private int level = 0;
   private StringBuffer currentValue;
   private HashMap<String, String> currentRecord;
   private HashMap<String, String> queuedRecord;
   private String[] alternateTags;
   private List<String> actualFirstRecordTags = new ArrayList<>();
   private boolean firstRecordRead = false;
   private int currentTagIndex = 0;
   private boolean useTagNames;

   private String getFieldName(String xmlTag) {
      if (this.useTagNames) {
         return xmlTag;
      } else {
         return this.currentTagIndex > this.alternateTags.length - 1 ? xmlTag : this.alternateTags[this.currentTagIndex];
      }
   }

   @Override
   public void startDocument() {
      System.out.println("Start document");
      this.level++;
   }

   @Override
   public void endDocument() {
      System.out.println("End document");
      this.level--;
      this.queue.setFinished();
      synchronized (this.actualFirstRecordTags) {
         this.actualFirstRecordTags.notifyAll();
      }
   }

   @Override
   public void startElement(String uri, String localName, String qName, Attributes atts) {
      this.level++;
      this.currentValue = new StringBuffer();
      if (this.level == 3) {
         this.currentTagIndex = 0;
         this.currentRecord = new HashMap<>();
      }
   }

   public String[] getCurrentSchema() {
      synchronized (this.actualFirstRecordTags) {
         if (!this.firstRecordRead) {
            try {
               this.actualFirstRecordTags.wait();
            } catch (InterruptedException e) {
               e.printStackTrace();
            }
         }
      }

      return this.actualFirstRecordTags.toArray(new String[this.actualFirstRecordTags.size()]);
   }

   @Override
   public void endElement(String uri, String localName, String qName) {
      if (this.level == 4) {
         String fieldName = this.getFieldName(localName);
         this.currentRecord.put(fieldName, this.currentValue.toString());
         this.currentValue = new StringBuffer();
         this.currentTagIndex++;
         if (!this.firstRecordRead) {
            this.actualFirstRecordTags.add(fieldName);
         }
      } else if (this.level == 3) {
         synchronized (this.actualFirstRecordTags) {
            this.firstRecordRead = true;
            this.actualFirstRecordTags.notifyAll();
         }

         if (this.queuedRecord == null) {
            this.queuedRecord = this.currentRecord;
         }

         this.queue.addRecord(this.currentRecord);
      }

      this.level--;
   }

   @Override
   public void characters(char[] ch, int start, int length) {
      this.currentValue.append(ch, start, length);
   }

   public RecordQueue getQueue() {
      return this.queue;
   }

   public static void main(String[] args) throws Exception {
      System.setProperty("org.xml.sax.driver", "org.apache.xerces.parsers.SAXParser");
      final XMLReader xr = XMLReaderFactory.createXMLReader();
      SaxHandler handler = new SaxHandler(true, new String[]{"first"});
      xr.setContentHandler(handler);
      xr.setErrorHandler(handler);
      Thread th = new Thread() {
         @Override
         public void run() {
            try {
               FileReader r = new FileReader("C:\\workspace\\DirXMLDriver\\testinput.xml");
               xr.parse(new InputSource(r));
            } catch (Exception e) {
               e.printStackTrace();
            }
         }
      };
      th.start();
      RecordQueue queue = handler.getQueue();

      Map<String, String> aRecord;
      while ((aRecord = queue.getNextRecord()) != null) {
         System.out.println(aRecord);
      }

      System.out.println("DONE");
   }

   protected SaxHandler(boolean useTagNames, String[] alternateTags) {
      this.useTagNames = useTagNames;
      this.alternateTags = alternateTags;
      if (!useTagNames && alternateTags == null) {
         this.useTagNames = true;
      }
   }
}
