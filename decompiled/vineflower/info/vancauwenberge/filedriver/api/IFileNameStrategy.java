package info.vancauwenberge.filedriver.api;

import java.util.Map;

public interface IFileNameStrategy extends ISubscriberStrategy {
   String getNewFileName(Map<String, String> var1);
}
