package info.vancauwenberge.filedriver.filereader.csv;

import info.vancauwenberge.filedriver.filereader.RecordQueue;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.text.ParseException;
import java.util.HashMap;
import java.util.Map;

public class CSVFileParser {
   private static final char TOKEN_COMMENT = '#';
   private static final int LINE_BEGIN = 0;
   private static final int LINE_NORMAL = 1;
   private static final int LINE_COMMENT = 2;
   private static final int FIELD_BEGIN = 0;
   private static final int FIELD_QUOTED = 1;
   private static final int FIELD_NORMAL = 2;
   private static final int CHAR_NORMAL = 0;
   private static final int CHAR_ESCAPE = 1;
   private boolean fileHeaderprocessed = false;
   private final Object fileHeaderprocessedLock = new Object();
   private final boolean loadNodeNamesFromHeader;
   private final boolean skipEmptyLines;
   private int fieldStat = 0;
   private int charStat = 0;
   private int lineStat = 0;
   private HashMap<String, String> thisRecord = new HashMap<>();
   private int fieldIndex = 0;
   private char token_seperator = ';';
   private String[] currentRecordFields;
   private String[] dataRecordFields;
   private final String[] headerRecordFields;
   private RecordQueue queue;
   private final boolean hasHeader;

   public void resetParser() {
      synchronized (this.fileHeaderprocessedLock) {
         if (this.hasHeader) {
            this.fileHeaderprocessed = false;
         } else {
            this.fileHeaderprocessed = true;
         }

         this.fileHeaderprocessedLock.notifyAll();
      }

      this.fieldStat = 0;
      this.charStat = 0;
      this.lineStat = 0;
      this.thisRecord = new HashMap<>();
      this.fieldIndex = 0;
      this.queue = new RecordQueue();
      this.updateCurrentRecordMetaData();
   }

   public void doParse(Reader stream) throws ParseException, IOException {
      StringBuffer aPart = new StringBuffer();

      int currentCharAsInt;
      while ((currentCharAsInt = stream.read()) != -1) {
         char currentChar = (char)currentCharAsInt;
         if (this.lineStat == 0) {
            if (currentChar == '#') {
               this.lineStat = 2;
            } else {
               this.fieldIndex = 0;
               this.lineStat = this.doLineNormal(currentChar, aPart);
            }
         } else if (this.lineStat == 1) {
            this.lineStat = this.doLineNormal(currentChar, aPart);
         } else if (this.lineStat == 2) {
            if (currentChar == '\n') {
               this.saveCommentField(aPart);
            } else {
               aPart.append(currentChar);
            }
         }
      }

      if (this.lineStat == 1) {
         this.saveField(aPart);
         this.queue.addRecord(this.thisRecord);
      }

      this.closeFileHeaders();
      this.queue.setFinished();
   }

   private String getFieldName(int index) {
      return index >= this.currentRecordFields.length ? (this.fileHeaderprocessed ? "field" : "header") + index : this.currentRecordFields[index];
   }

   private void saveCommentField(StringBuffer aPart) {
      aPart.setLength(0);
      this.lineStat = 0;
   }

   private void saveHeaderName(String value, int fieldIndex) {
      if (this.dataRecordFields.length <= fieldIndex) {
         String[] newArray = new String[fieldIndex + 1];
         System.arraycopy(this.dataRecordFields, 0, newArray, 0, fieldIndex);
         this.dataRecordFields = newArray;
      }

      this.dataRecordFields[fieldIndex] = value;
   }

   private void saveField(StringBuffer aPart) {
      String value = aPart.toString();
      this.thisRecord.put(this.getFieldName(this.fieldIndex), value);
      if (this.loadNodeNamesFromHeader & !this.fileHeaderprocessed) {
         this.saveHeaderName(value, this.fieldIndex);
      }

      aPart.setLength(0);
      this.fieldIndex++;
      this.fieldStat = 0;
      this.charStat = 0;
   }

   private void updateCurrentRecordMetaData() {
      if (this.fileHeaderprocessed) {
         this.currentRecordFields = this.dataRecordFields;
      } else {
         this.currentRecordFields = this.headerRecordFields;
      }
   }

   public String[] getCurrentSchema() {
      synchronized (this.fileHeaderprocessedLock) {
         if (!this.fileHeaderprocessed) {
            try {
               this.fileHeaderprocessedLock.wait();
            } catch (InterruptedException e) {
               e.printStackTrace();
            }
         }
      }

      return this.dataRecordFields;
   }

   private int doLineNormal(char c, StringBuffer aPart) {
      if (c == this.token_seperator) {
         if (this.fieldStat == 2 || this.fieldStat == 0 || this.charStat == 1) {
            this.saveField(aPart);
            return 1;
         }
      } else if (c == '"') {
         if (this.fieldStat == 0) {
            this.fieldStat = 1;
            return 1;
         }

         if (this.charStat == 0) {
            this.charStat = 1;
            return 1;
         }
      } else if (c == '\n') {
         if (this.fieldStat != 1 || this.fieldStat == 1 && this.charStat == 1) {
            this.saveField(aPart);
            boolean toAdd = this.currentRecordNeedsAdded();
            if (toAdd) {
               if (!this.fileHeaderprocessed) {
                  this.closeFileHeaders();
                  this.updateCurrentRecordMetaData();
               } else {
                  this.queue.addRecord(this.thisRecord);
               }

               this.thisRecord = new HashMap<>();
            }

            return 0;
         }
      } else if (c == '\r') {
         return 1;
      }

      aPart.append(c);
      this.charStat = 0;
      return 1;
   }

   private void closeFileHeaders() {
      synchronized (this.fileHeaderprocessedLock) {
         this.fileHeaderprocessed = true;
         this.fileHeaderprocessedLock.notifyAll();
      }
   }

   private boolean currentRecordNeedsAdded() {
      boolean hasData = true;
      if (this.skipEmptyLines && this.thisRecord.size() == 1 && "".equals(this.thisRecord.values().iterator().next())) {
         hasData = false;
      }

      return hasData;
   }

   public CSVFileParser(char seperator, String[] dataRecordFields, boolean skipEmptyLines, boolean hasHeader, boolean loadNodeNamesFromHeader) {
      this.token_seperator = seperator;
      this.dataRecordFields = dataRecordFields;
      this.headerRecordFields = new String[0];
      this.skipEmptyLines = skipEmptyLines;
      this.hasHeader = hasHeader;
      this.loadNodeNamesFromHeader = loadNodeNamesFromHeader;
   }

   public static void main(String[] args) {
      boolean skipEmptyLines = true;
      boolean hasHeader = true;
      boolean loadNodeNamesFromHeader = true;
      CSVFileParser fr = new CSVFileParser(',', new String[]{"customField1", "customField2"}, true, true, true);

      try {
         StringReader sr = new StringReader("aCSVHeader1,aCSVHeader2\n\nvalue1.1,value1.2\n\n\n\nvalue2.1,value2.2\n\n\n\n\n\n\n");
         fr.resetParser();
         fr.doParse(sr);
         fr.queue.setFinished();

         Map<String, String> result;
         while ((result = fr.queue.getNextRecord()) != null) {
            System.out.println(result);
         }

         System.out.println();
         sr = new StringReader("secondHeader1,secondHeader2\n\nsecondvalue1.1,secondvalue1.2\n\n\n\nsecondvalue2.1,secondvalue2.2\n\n\n\n\n\n\n");
         fr.resetParser();
         fr.doParse(sr);
         fr.queue.setFinished();

         while ((result = fr.queue.getNextRecord()) != null) {
            System.out.println(result);
         }
      } catch (Exception e) {
         e.printStackTrace();
      }
   }

   public RecordQueue getQueue() {
      return this.queue;
   }
}
