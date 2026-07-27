package info.vancauwenberge.filedriver.init;

import com.novell.nds.dirxml.driver.XmlDocument;
import com.novell.nds.dirxml.driver.xds.DataType;
import com.novell.nds.dirxml.driver.xds.MultiRequiredConstraint;
import com.novell.nds.dirxml.driver.xds.MultiValueConstraint;
import com.novell.nds.dirxml.driver.xds.NonXDSElement;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.XDSInitDocument;
import com.novell.nds.dirxml.driver.xds.XDSParameterException;
import com.novell.nds.dirxml.driver.xds.XDSParseException;
import com.novell.nds.dirxml.driver.xds.XDSSubscriberOptionsElement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class XDSInitParser {
   private static final String inputDoc = "<nds dtdversion=\"1.1\" ndsversion=\"8.6\">        <source>            <product version=\"1.1a\">DirXML</product>            <contact>Novell, Inc.</contact>        </source>        <input>            <init-params src-dn=\"\\NEW_DELL_TREE\\NOVELL\\Driver Set\\Skeleton Driver (Java, XDS)\\Subscriber\">                <authentication-info>                    <server>server.app:400</server>                    <user>User1</user>                </authentication-info>                <driver-filter>                    <allow-class class-name=\"User\">                        <allow-attr attr-name=\"Surname\"/>                        <allow-attr attr-name=\"Telephone Number\"/>                        <allow-attr attr-name=\"Given Name\"/>                    </allow-class>                </driver-filter>                <subscriber-options>            \t\t<sub-1 display-name=\"Sample Subscriber option\">String for Subscriber<sub-1-sub>aSubSubVal</sub-1-sub></sub-1>        \t\t  </subscriber-options>            </init-params>        </input>    </nds>";
   final XmlDocument initXML;

   public XDSInitParser(XmlDocument initXML) throws XDSParseException, XDSParameterException {
      this.initXML = initXML;
      XDSInitDocument initDocument = new XDSInitDocument(initXML);
      System.out.println("server:" + initDocument.extractInitParamsElement().extractAuthenticationInfoElement().extractServerElement().extractText());
      Map<String, Parameter> subParams = this.getParameterDefs();
      XDSSubscriberOptionsElement subscriberOptions = initDocument.extractInitParamsElement().extractSubscriberOptionsElement();
      List paramNodes = subscriberOptions.childElements();
      subscriberOptions.parameters(subParams);

      for (Object object : paramNodes) {
         System.out.println(object);
         if (object instanceof NonXDSElement) {
            NonXDSElement element = (NonXDSElement)object;
            System.out.println("  localName:" + element.localName());
            System.out.println("  tagName:" + element.tagName());
            System.out.println("  position:" + element.position());
            System.out.println("  extractText:" + element.extractText());
         }
      }
   }

   private Map<String, Parameter> getParameterDefs() {
      Map<String, Parameter> map = new HashMap<>();
      Parameter param = new Parameter("sub-1", null, DataType.STRUCT);
      param.add(new Parameter("sub-1-sub", "default", DataType.STRING));
      param.add(MultiValueConstraint.MULTI_VALUE);
      param.add(new MultiRequiredConstraint());
      map.put("sub-1", param);
      return map;
   }

   public static void main(String[] args) {
      try {
         new XDSInitParser(
            new XmlDocument(
               "<nds dtdversion=\"1.1\" ndsversion=\"8.6\">        <source>            <product version=\"1.1a\">DirXML</product>            <contact>Novell, Inc.</contact>        </source>        <input>            <init-params src-dn=\"\\NEW_DELL_TREE\\NOVELL\\Driver Set\\Skeleton Driver (Java, XDS)\\Subscriber\">                <authentication-info>                    <server>server.app:400</server>                    <user>User1</user>                </authentication-info>                <driver-filter>                    <allow-class class-name=\"User\">                        <allow-attr attr-name=\"Surname\"/>                        <allow-attr attr-name=\"Telephone Number\"/>                        <allow-attr attr-name=\"Given Name\"/>                    </allow-class>                </driver-filter>                <subscriber-options>            \t\t<sub-1 display-name=\"Sample Subscriber option\">String for Subscriber<sub-1-sub>aSubSubVal</sub-1-sub></sub-1>        \t\t  </subscriber-options>            </init-params>        </input>    </nds>"
            )
         );
      } catch (XDSParseException e) {
         e.printStackTrace();
      } catch (XDSParameterException e) {
         e.printStackTrace();
      }
   }
}
