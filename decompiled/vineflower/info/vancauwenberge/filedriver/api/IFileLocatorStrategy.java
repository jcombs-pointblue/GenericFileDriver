package info.vancauwenberge.filedriver.api;

import java.io.File;

public interface IFileLocatorStrategy extends IPublisherStrategy {
   File[] getFileList();
}
