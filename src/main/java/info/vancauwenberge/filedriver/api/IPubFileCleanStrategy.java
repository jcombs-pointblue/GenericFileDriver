package info.vancauwenberge.filedriver.api;

import java.io.File;

public interface IPubFileCleanStrategy extends IPublisherStrategy {
   void onPreFile(File var1);

   void onPostFile(File var1);
}
