package info.vancauwenberge.filedriver.util;

import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

public class MetaDataManager {
   private static final String META_RECORDNUMBER = "recordNumber";
   private static final String META_ISLASTRECORD = "isLastRecord";
   private static final String META_FILEPATH = "filePath";
   private static final String META_FILENAME = "fileName";
   private static final String META_FILESIZE = "fileSize";
   private boolean requiresFileSize;
   private boolean requiresFileName;
   private boolean requiresFilePath;
   private boolean requiresLastRecordFlag;
   private boolean requiresRecordNumber;

   public MetaDataManager(String paramMetaData) {
      List<String> metaData = Arrays.asList(paramMetaData.split(","));
      this.requiresFileSize = metaData.contains("fileSize");
      this.requiresFileName = metaData.contains("fileName");
      this.requiresFilePath = metaData.contains("filePath");
      this.requiresLastRecordFlag = metaData.contains("isLastRecord");
      this.requiresRecordNumber = metaData.contains("recordNumber");
   }

   public Map<String, String> getStaticMetaData(File workFile) {
      Map<String, String> metaDataMap = new HashMap<>();
      if (this.requiresFileSize) {
         metaDataMap.put("fileSize", String.valueOf(workFile.length()));
      }

      if (this.requiresFileName) {
         metaDataMap.put("fileName", workFile.getName());
      }

      if (this.requiresFilePath) {
         metaDataMap.put("filePath", workFile.getPath());
      }

      if (this.requiresLastRecordFlag) {
         metaDataMap.put("isLastRecord", "false");
      }

      return metaDataMap;
   }

   public List<String> getSchemaFields() {
      List<String> fields = new LinkedList<>();
      if (this.requiresFileSize) {
         fields.add("fileSize");
      }

      if (this.requiresFileName) {
         fields.add("fileName");
      }

      if (this.requiresFilePath) {
         fields.add("filePath");
      }

      if (this.requiresLastRecordFlag) {
         fields.add("isLastRecord");
      }

      if (this.requiresRecordNumber) {
         fields.add("recordNumber");
      }

      return fields;
   }

   public void addDynamicMetaData(Map<String, String> metaDataMap, Map<String, String> thisRecord, Map<String, String> nextRecord, int recordNumber) {
      thisRecord.putAll(metaDataMap);
      if (this.requiresRecordNumber) {
         thisRecord.put("recordNumber", String.valueOf(recordNumber));
      }

      if (nextRecord == null && this.requiresLastRecordFlag) {
         thisRecord.put("isLastRecord", "true");
      }
   }

   @Override
   public String toString() {
      StringBuilder builder = new StringBuilder();
      builder.append("MetaDataManager [requiresFileSize=")
         .append(this.requiresFileSize)
         .append(", requiresFileName=")
         .append(this.requiresFileName)
         .append(", requiresFilePath=")
         .append(this.requiresFilePath)
         .append(", requiresLastRecordFlag=")
         .append(this.requiresLastRecordFlag)
         .append(", requiresRecordNumber=")
         .append(this.requiresRecordNumber)
         .append("]");
      return builder.toString();
   }
}
