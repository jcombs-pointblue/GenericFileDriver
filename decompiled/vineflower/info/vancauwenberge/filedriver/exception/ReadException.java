package info.vancauwenberge.filedriver.exception;

public class ReadException extends Exception {
   private static final long serialVersionUID = 1L;

   public ReadException(String message, Exception cause) {
      super(message, cause);
   }

   public ReadException(Exception cause) {
      super(cause);
   }

   public ReadException(String message) {
      super(message);
   }
}
