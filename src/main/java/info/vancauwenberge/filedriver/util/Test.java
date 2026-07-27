package info.vancauwenberge.filedriver.util;

import info.vancauwenberge.filedriver.Build;

public class Test {
   static final String initDocStr = "<nds dtdversion=\"4.0\" ndsversion=\"8.x\">  <source>    <product edition=\"Standard\" version=\"4.5.3.0\">DirXML</product>    <contact>NetIQ Corporation</contact>  </source>  <input>    <init-params src-dn=\"\\IDVDS\\system\\driverset1\\DrvProfilesCSV\">      <driver-filter>        <allow-class class-name=\"User\">          <allow-attr attr-name=\"action\"/>          <allow-attr attr-name=\"emailAddress\"/>          <allow-attr attr-name=\"managerEmail\"/>          <allow-attr attr-name=\"managerUid\"/>          <allow-attr attr-name=\"MobileNumber\"/>          <allow-attr attr-name=\"telephoneNumber\"/>          <allow-attr attr-name=\"isManager\"/>        </allow-class>      </driver-filter>      <subscriber-options>        <sub_FileStartStrategy display-name=\"File Start Strategy:\">info.vancauwenberge.filedriver.filestart.BasicNewFileDecider</sub_FileStartStrategy>        <newFile_MaxRecords display-name=\"Maximum number of data records in a file:\">100</newFile_MaxRecords>        <newFile_MaxFileAge display-name=\"Maximum 'age' of a file (in seconds):\">2147483</newFile_MaxFileAge>        <newFile_InactiveSaveInterval display-name=\"Close file after nnn seconds of inactivity:\">60</newFile_InactiveSaveInterval>      </subscriber-options>      <subscriber-state>        <addCount>1564</addCount>      </subscriber-state>    </init-params>  </input></nds>";

   public static void main(String[] args) {
      try {
         System.out.println(Build.BUILD_NO);
         System.out.println(Build.COMPANY_NAME);
         System.out.println(Build.PRODUCT_NAME);
         System.out.println(Build.PRODUCT_VERSION);
      } catch (Exception e) {
         e.printStackTrace();
      }
   }
}
