package info.vancauwenberge.filedriver.shim;

public class ConnectionInfo {
   private final String password;
   private final String userName;
   private final String connectURL;

   public ConnectionInfo(String password, String userName, String connectURL) {
      this.password = password;
      this.userName = userName;
      this.connectURL = connectURL;
   }

   public String getPassword() {
      return this.password;
   }

   public String getUserName() {
      return this.userName;
   }

   public String getConnectURL() {
      return this.connectURL;
   }
}
