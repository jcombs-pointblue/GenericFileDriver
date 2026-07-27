package info.vancauwenberge.filedriver.util;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.XmlDocument;
import com.novell.nds.dirxml.driver.xds.XDSParseException;
import com.novell.nds.dirxml.driver.xds.XDSQueryResultDocument;
import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class XDSInstanceDocument extends XDSQueryResultDocument {
   private static XmlDocument rename(XmlDocument xmlDoc, Trace trace) {
      Document doc = xmlDoc.getDocument();
      NodeList nodeList = doc.getFirstChild().getChildNodes();

      for (int j = 0; j < nodeList.getLength(); j++) {
         Node element = nodeList.item(j);
         if ("input".equals(element.getNodeName())) {
            trace.trace("Found node with name " + element.getNodeName());
            Element element2 = doc.createElement("output");
            NamedNodeMap attrs = element.getAttributes();

            for (int i = 0; i < attrs.getLength(); i++) {
               Attr attr2 = (Attr)doc.importNode(attrs.item(i), true);
               element2.getAttributes().setNamedItem(attr2);
            }

            while (element.hasChildNodes()) {
               element2.appendChild(element.getFirstChild());
            }

            element.getParentNode().replaceChild(element2, element);
         }
      }

      return new XmlDocument(doc);
   }

   public XDSInstanceDocument(XmlDocument xmlDoc, Trace trace) throws XDSParseException {
      super(rename(xmlDoc, trace));
   }
}
