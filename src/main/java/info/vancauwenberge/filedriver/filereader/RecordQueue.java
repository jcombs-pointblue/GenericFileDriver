package info.vancauwenberge.filedriver.filereader;

import java.util.LinkedList;
import java.util.Map;

public class RecordQueue {
   private LinkedList<Map<String, String>> list = new LinkedList<>();
   private boolean isFinished = false;
   private static final int MAXQUEUESIZE = 20;
   private Exception exceptionToThrow = null;

   public void setFinished() {
      synchronized (this.list) {
         this.isFinished = true;
         this.list.notifyAll();
      }
   }

   public void addRecord(Map<String, String> record) {
      synchronized (this.list) {
         if (this.exceptionToThrow == null && !this.isFinished) {
            if (this.list.size() >= 20) {
               try {
                  System.out.println("..waiting before appending records to the queue.");
                  this.list.wait();
               } catch (InterruptedException e) {
                  e.printStackTrace();
               }
            }

            this.list.add(record);
         }

         this.list.notifyAll();
      }
   }

   public Map<String, String> getNextRecord() throws Exception {
      Map<String, String> result = null;
      synchronized (this.list) {
         if (this.list.size() == 0) {
            if (!this.isFinished && this.exceptionToThrow == null) {
               try {
                  System.out.println("..waiting for next record to get added.");
                  this.list.wait();
               } catch (InterruptedException e) {
                  e.printStackTrace();
               }
            }

            if (this.list.size() == 0) {
               if (this.exceptionToThrow != null) {
                  this.list.notifyAll();
                  throw this.exceptionToThrow;
               }

               return null;
            }

            result = this.list.removeFirst();
            this.list.notifyAll();
         } else {
            result = this.list.removeFirst();
            this.list.notifyAll();
         }

         return result;
      }
   }

   public void setFinishedInError(Exception e) {
      this.exceptionToThrow = e;
      synchronized (this.list) {
         this.list.notifyAll();
      }
   }
}
