package info.vancauwenberge.filedriver.api;

import info.vancauwenberge.filedriver.exception.WriteException;
import java.io.File;
import java.util.Map;

public interface IFileWriteStrategy extends ISubscriberStrategy {
   void openFile(File var1) throws WriteException;

   void writeRecord(Map<String, String> var1) throws WriteException;

   File close() throws WriteException;
}
