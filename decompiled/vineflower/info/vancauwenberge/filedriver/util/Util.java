package info.vancauwenberge.filedriver.util;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.XmlDocument;
import com.novell.nds.dirxml.driver.xds.DocumentImpl;
import com.novell.nds.dirxml.driver.xds.ExceptionElement;
import com.novell.nds.dirxml.driver.xds.QueryScope;
import com.novell.nds.dirxml.driver.xds.StatusDocument;
import com.novell.nds.dirxml.driver.xds.StatusLevel;
import com.novell.nds.dirxml.driver.xds.XDSParameterException;
import com.novell.nds.dirxml.driver.xds.XDSQueryDocument;
import com.novell.nds.dirxml.driver.xds.XDSQueryElement;
import com.novell.nds.dirxml.driver.xds.XDSReadAttrElement;
import com.novell.nds.dirxml.driver.xds.XDSSearchAttrElement;
import com.novell.nds.dirxml.driver.xds.XDSStatusElement;
import com.novell.nds.dirxml.driver.xds.util.StatusAttributes;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.Map;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class Util {
   public static StatusLevel getStatusLevel(String level) {
      if (StatusLevel.FATAL.equals(level)) {
         return StatusLevel.FATAL;
      } else if (StatusLevel.ERROR.equals(level)) {
         return StatusLevel.ERROR;
      } else if (StatusLevel.WARNING.equals(level)) {
         return StatusLevel.WARNING;
      } else if (StatusLevel.SUCCESS.equals(level)) {
         return StatusLevel.SUCCESS;
      } else {
         return StatusLevel.RETRY.equals(level) ? StatusLevel.RETRY : null;
      }
   }

   public static StatusLevel getFirstStatus(XmlDocument xmlDoc) {
      StatusLevel level = null;
      NodeList statusFields = xmlDoc.getDocument().getElementsByTagName("status");
      if (statusFields.getLength() > 0) {
         Node aStatus = statusFields.item(0);
         Node levelNode = aStatus.getAttributes().getNamedItem("level");
         if (levelNode != null) {
            level = getStatusLevel(levelNode.getNodeValue());
         }
      }

      return level;
   }

   public static String getFirstStatusDescription(XmlDocument xmlDoc) {
      String descr = null;
      NodeList statusFields = xmlDoc.getDocument().getElementsByTagName("status");
      if (statusFields.getLength() > 0) {
         Node aStatus = statusFields.item(0);
         NodeList statusChilds = aStatus.getChildNodes();
         int size = statusChilds.getLength();

         for (int i = 0; i < size; i++) {
            Node aChild = statusChilds.item(i);
            if (aChild.getLocalName().equals("description")) {
               descr = aChild.getFirstChild().getNodeValue();
               break;
            }
         }
      }

      return descr;
   }

   public static StatusLevel getWorstStatus(XmlDocument xmlDoc) {
      StatusLevel level = StatusLevel.SUCCESS;
      NodeList statusFields = xmlDoc.getDocument().getElementsByTagName("status");
      int length = statusFields.getLength();

      for (int i = 0; i < length; i++) {
         Node aStatus = statusFields.item(i);
         Node levelNode = aStatus.getAttributes().getNamedItem("level");
         if (levelNode != null) {
            StatusLevel thisLevel = getStatusLevel(levelNode.getNodeValue());
            if (thisLevel.compareTo(level) < 0) {
               level = thisLevel;
            }
         }
      }

      return level;
   }

   public static void main(String[] args) {
      System.out.println(StatusLevel.ERROR.compareTo(StatusLevel.WARNING));
      System.out.println(getSystemDefaultEncoding());
   }

   public static void printStackTrace(Trace trace, Throwable e) {
      StringWriter sw = new StringWriter();
      PrintWriter pw = new PrintWriter(sw);
      e.printStackTrace(pw);
      pw.close();
      trace.trace(sw.toString(), 0);
   }

   public static String getSystemDefaultEncoding() {
      return new OutputStreamWriter(new ByteArrayOutputStream()).getEncoding();
   }

   private static FileLock getFileLock(Trace trace, FileChannel fileChannel, int counter) {
      FileLock lock = null;

      try {
         lock = fileChannel.tryLock();
      } catch (IOException e1) {
         printStackTrace(trace, e1);
      }

      if (lock == null) {
         if (counter <= 0) {
            trace.trace("Unable to get lock on file. Giving up.", 1);
            return null;
         }

         trace.trace("Failed to get write lock on file before copy. Will try again in 1 seconds", 1);

         try {
            Thread.sleep(1000L);
         } catch (InterruptedException var5) {
         }

         return getFileLock(trace, fileChannel, counter - 1);
      } else {
         trace.trace("File locked.", 3);
         return lock;
      }
   }

   private static boolean copyFile(Trace trace, File from, File to) {
      FileInputStream fis = null;
      FileOutputStream fos = null;
      FileLock lock = null;

      try {
         fis = new FileInputStream(from);
         fos = new FileOutputStream(to);
         lock = getFileLock(trace, fos.getChannel(), 10);
         if (lock == null) {
            return false;
         }

         byte[] buffer = new byte[1024];
         int noOfBytes = 0;

         while ((noOfBytes = fis.read(buffer)) != -1) {
            fos.write(buffer, 0, noOfBytes);
         }
      } catch (Exception e) {
         trace.trace("Exception while copying the file:", 1);
         printStackTrace(trace, e);
         return false;
      } finally {
         try {
            if (fos != null) {
               fos.close();
            }
         } catch (Exception ioe) {
            trace.trace("Error while closing copy output stream: ", 1);
            printStackTrace(trace, ioe);
         }

         try {
            if (fis != null) {
               fis.close();
            }
         } catch (Exception ioe) {
            trace.trace("Error while closing copy input stream: ", 1);
            printStackTrace(trace, ioe);
         }

         try {
            if (lock != null && lock.isValid()) {
               lock.release();
            }
         } catch (Exception ioe) {
            trace.trace("Error while releasing file lock: ", 1);
            printStackTrace(trace, ioe);
         }
      }

      return true;
   }

   private static boolean moveFileJava7(Trace trace, File sourceFile, File destFile) {
      try {
         trace.trace("Moving file from " + sourceFile.getAbsolutePath() + " to " + destFile.getAbsolutePath(), 3);
         Files.move(sourceFile.toPath(), destFile.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
         return true;
      } catch (Exception e) {
         try {
            trace.trace("Non-atomic move from " + sourceFile.getAbsolutePath() + " to " + destFile.getAbsolutePath(), 3);
            Files.move(sourceFile.toPath(), destFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            return true;
         } catch (Exception e2) {
            printStackTrace(trace, e2);
            return false;
         }
      }
   }

   private static boolean moveFileJava6(Trace trace, File sourceFile, File destFile) {
      if (sourceFile.renameTo(destFile)) {
         trace.trace("Moved via java native.", 3);
         return true;
      }

      trace.trace("Trying to move via copy-delete sequence.", 3);
      if (copyFile(trace, sourceFile, destFile)) {
         if (!sourceFile.delete()) {
            trace.trace("File was copied, but failed to delete the original file.", 1);
         }

         trace.trace("Copy-delete sequence done.", 3);
         return true;
      } else {
         trace.trace("Failed to move or copy the file to the destiantion.", 1);
         return false;
      }
   }

   public static boolean moveFile(Trace trace, File sourceFile, File destFile) {
      return !moveFileJava7(trace, sourceFile, destFile) ? moveFileJava6(trace, sourceFile, destFile) : true;
   }

   static void appendCause(XDSStatusElement statusElem, Throwable paramThrowable, boolean printStackTrace) {
      if (paramThrowable != null) {
         Throwable cause = paramThrowable.getCause();
         if (cause != null) {
            DocumentImpl paramDocumentImpl = statusElem.documentImpl();
            Element paramElement = statusElem.domElement();
            ExceptionElement exceptionElem = new ExceptionElement(paramDocumentImpl, paramElement);
            exceptionElem.attributeValueSet("class-name", cause.getClass().getName());
            exceptionElem.messageAppend(cause);
            if (printStackTrace) {
               exceptionElem.stackTraceAppend(cause);
            }
         }
      }
   }

   public static XDSStatusElement appendStatus(StatusDocument statusDoc, StatusAttributes statusAttr, String description) {
      XDSStatusElement statusElem = statusDoc.appendStatusElement();
      if (statusAttr != null) {
         statusElem.setLevel(statusAttr.getLevel());
         statusElem.setType(statusAttr.getType());
         statusElem.setEventID(statusAttr.getEventID());
      }

      statusElem.descriptionAppend(description);
      return statusElem;
   }

   public static XDSStatusElement appendStatus(
      StatusDocument statusDoc,
      StatusAttributes statusAttr,
      String description,
      Throwable paramException,
      boolean printStackTrace,
      XmlDocument paramXmlDocument
   ) {
      if (statusDoc == null) {
         return null;
      }

      XDSStatusElement statusElem = null;
      if (paramException instanceof XDSParameterException) {
         for (XDSParameterException localXDSParameterException = (XDSParameterException)paramException;
            localXDSParameterException != null;
            localXDSParameterException = localXDSParameterException.getNext()
         ) {
            statusElem = appendStatus(statusDoc, statusAttr, localXDSParameterException.getMessage());
         }

         if (statusElem != null && paramXmlDocument != null) {
            statusElem.documentAppend(paramXmlDocument);
         }
      } else {
         if (description == null) {
            description = paramException == null ? null : paramException.toString();
         }

         statusElem = appendStatus(statusDoc, statusAttr, description);
         statusElem.exceptionAppend(paramException, printStackTrace);
         appendCause(statusElem, paramException, printStackTrace);
         statusElem.documentAppend(paramXmlDocument);
      }

      return statusElem;
   }

   public static XDSQueryDocument createQueryDoc(
      String className, String destDN, String association, QueryScope scope, Collection<String> readAttr, Map<String, String> matchAttributes
   ) {
      XDSQueryDocument query = new XDSQueryDocument();
      XDSQueryElement queryElem = query.appendQueryElement();
      if (className != null) {
         queryElem.setClassName(className);
      }

      if (destDN != null) {
         queryElem.setDestDN(destDN);
      }

      if (scope != null) {
         queryElem.setScope(scope);
      }

      if (association != null) {
         queryElem.appendAssociationElement(association);
      }

      if (readAttr != null) {
         for (String string : readAttr) {
            XDSReadAttrElement readAttrs = queryElem.appendReadAttrElement();
            readAttrs.setAttrName(string);
         }
      } else {
         queryElem.appendReadAttrElement();
      }

      if (matchAttributes != null) {
         for (String string : matchAttributes.keySet()) {
            String aFieldName = string;
            String value = matchAttributes.get(aFieldName);
            XDSSearchAttrElement search = queryElem.appendSearchAttrElement();
            search.setAttrName(aFieldName);
            search.appendValueElement(value);
         }
      }

      return query;
   }

   public static String toLiteral(String string) {
      return string == null ? null : "'" + string + "'";
   }
}
