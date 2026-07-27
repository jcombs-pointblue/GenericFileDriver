package info.vancauwenberge.filedriver;

import java.io.File;
import java.net.JarURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.text.SimpleDateFormat;
import java.util.TimeZone;
import java.util.jar.Attributes;
import java.util.jar.Manifest;

public class Build {
   public static final String BUILD_NO;
   public static final String PRODUCT_VERSION;
   public static final String COMPANY_NAME;
   public static final String PRODUCT_NAME;

   static {
      Class<Build> clazz = Build.class;
      String className = clazz.getSimpleName() + ".class";
      Manifest manifest = null;

      try {
         URLConnection connection = clazz.getResource(className).openConnection();
         if (connection instanceof JarURLConnection) {
            manifest = ((JarURLConnection)connection).getManifest();
         } else {
            String classPath = clazz.getResource(className).toString();
            String packageName = clazz.getPackage().getName();
            String manifestPath = classPath.substring(0, classPath.length() - className.length() - packageName.length() - 1)
               + "META-INF"
               + File.separatorChar
               + "MANIFEST.MF";
            manifest = new Manifest(new URL(manifestPath).openStream());
         }
      } catch (Exception e1) {
         e1.printStackTrace();
      }

      Attributes attr = manifest == null ? null : manifest.getMainAttributes();
      BUILD_NO = getAttribute("Built-Date", attr);
      PRODUCT_VERSION = getProductVersion(BUILD_NO, getAttribute("Implementation-Version", attr));
      COMPANY_NAME = getAttribute("Implementation-Vendor", attr);
      PRODUCT_NAME = getAttribute("Implementation-Title", attr);
   }

   private static String getAttribute(String name, Attributes attr) {
      if (attr != null) {
         String value = attr.getValue(name);
         if (value != null) {
            return value;
         }
      }

      return "unknown";
   }

   private static String getProductVersion(String buildNo, String productVesion) {
      SimpleDateFormat fromDf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
      fromDf.setTimeZone(TimeZone.getTimeZone("UTC"));
      SimpleDateFormat toDf = new SimpleDateFormat("yyyyMMddHHmm");
      toDf.setTimeZone(TimeZone.getTimeZone("UTC"));

      try {
         return productVesion + "." + toDf.format(fromDf.parse(buildNo));
      } catch (Exception e) {
         e.printStackTrace();
         return productVesion;
      }
   }
}
