package info.vancauwenberge.filedriver.api;

public interface ISubscriberFileListener {
   void afterFileOpened(ISubscriberFileListener.FileEvent var1);

   void afterFileClose(ISubscriberFileListener.FileEvent var1);

   void afterRecordAdded(ISubscriberFileListener.FileEvent var1);

   void beforeRecordAdded(ISubscriberFileListener.FileEvent var1);

   class FileEvent {
   }
}
