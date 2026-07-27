package info.vancauwenberge.filedriver.api;

import com.novell.nds.dirxml.driver.xds.XDSResultDocument;

public interface IShutdown {
   void onShutdown(XDSResultDocument var1);
}
