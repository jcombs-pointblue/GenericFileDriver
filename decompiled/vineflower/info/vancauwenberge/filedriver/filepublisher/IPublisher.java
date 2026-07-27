package info.vancauwenberge.filedriver.filepublisher;

import java.io.File;

public interface IPublisher {
   String getWorkDir();

   File getCurrentFile();
}
