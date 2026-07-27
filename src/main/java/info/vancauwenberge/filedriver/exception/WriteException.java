package info.vancauwenberge.filedriver.exception;

public class WriteException extends Exception {
   private static final long serialVersionUID = 1L;

   public WriteException(String message, Exception cause) {
      super(message, cause);
   }

   public WriteException(Exception cause) {
      super(cause);
   }
}
