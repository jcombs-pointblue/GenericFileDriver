package info.vancauwenberge.filedriver.api;

import java.io.File;

public interface IFileSorterStrategy extends IPublisherStrategy {
   File getFirstFile(File[] var1);
}
