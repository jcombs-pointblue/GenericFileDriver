package info.vancauwenberge.filedriver.filepublisher;

class PublisherStateMeta {
   private int recordNumber;
   private String fileName;

   protected String getFileName() {
      return this.fileName;
   }

   protected int getRecordNumber() {
      return this.recordNumber;
   }

   protected PublisherStateMeta(int recordNumber, String fileName) {
      this.recordNumber = recordNumber;
      this.fileName = fileName;
   }
}
