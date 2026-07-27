package info.vancauwenberge.filedriver.api;

import java.util.Map;

public interface IFileStartStrategy extends ISubscriberStrategy {
   boolean requiresNewFile(Map<String, String> var1);
}
