package info.vancauwenberge.filedriver.api;

import info.vancauwenberge.filedriver.exception.WriteException;
import info.vancauwenberge.filedriver.shim.ConnectionInfo;

public interface ISubscriberShim {
   boolean finishFile() throws WriteException;

   Object getFileLock();

   int getCurrentFileRecordCount();

   boolean isFileOpen();

   void addFileListener(ISubscriberFileListener var1);

   void removeFileListener(ISubscriberFileListener var1);

   ConnectionInfo getConnectionInfo();
}
