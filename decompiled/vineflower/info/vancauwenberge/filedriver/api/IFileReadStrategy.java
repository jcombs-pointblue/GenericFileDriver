package info.vancauwenberge.filedriver.api;

import info.vancauwenberge.filedriver.exception.ReadException;
import java.io.File;
import java.util.Map;

public interface IFileReadStrategy extends IPublisherStrategy {
   void openFile(File var1) throws ReadException;

   Map<String, String> readRecord() throws ReadException;

   void close() throws ReadException;

   String[] getActualSchema();
}
