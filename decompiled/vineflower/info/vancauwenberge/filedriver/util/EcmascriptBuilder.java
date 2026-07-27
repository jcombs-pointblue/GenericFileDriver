package info.vancauwenberge.filedriver.util;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.soa.script.mozilla.javascript.Context;
import com.novell.soa.script.mozilla.javascript.ImporterTopLevel;
import com.novell.soa.script.mozilla.javascript.Scriptable;
import com.novell.soa.script.mozilla.javascript.ScriptableObject;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class EcmascriptBuilder {
   private ScriptableObject sharedScope = null;
   private EcmascriptBuilder.JsProcessing jsProcessingMode = null;
   private String jsIdentifierReplacement = null;
   private static final String javascriptIdentifierRegExpStartStr = "^[^\\p{Lu}\\p{Ll}\\p{Lt}\\p{Lm}\\p{Lo}\\p{Nl}_$]";
   private static final String javascriptIdentifierRegExpStr = "^[^\\p{Lu}\\p{Ll}\\p{Lt}\\p{Lm}\\p{Lo}\\p{Nl}\\p{Mn}\\p{Mc}\\p{Nd}\\p{Pc}\u200c\u200d_$]";
   private static final Pattern javascriptIdentifierRegexp = Pattern.compile(
      "^[^\\p{Lu}\\p{Ll}\\p{Lt}\\p{Lm}\\p{Lo}\\p{Nl}\\p{Mn}\\p{Mc}\\p{Nd}\\p{Pc}\u200c\u200d_$]"
   );
   private static final Pattern javascriptIdentifierRegexpStart = Pattern.compile("^[^\\p{Lu}\\p{Ll}\\p{Lt}\\p{Lm}\\p{Lo}\\p{Nl}_$]");

   public EcmascriptBuilder(EcmascriptBuilder.JsProcessing jsProcessingMode, String jsIdentifierReplacement) {
      this.jsProcessingMode = jsProcessingMode;
      this.jsIdentifierReplacement = jsIdentifierReplacement;
      Context cx = Context.enter();
      this.sharedScope = new ImporterTopLevel(cx);
      Context.exit();
   }

   public void addSharedLibrary(String libContent, String libName) {
      Context cx = Context.enter();
      cx.evaluateString(this.sharedScope, libContent, libName, 1, null);
      Context.exit();
   }

   private String convert2JavascriptIdentifier(Trace trace, String name) {
      if (this.jsProcessingMode == EcmascriptBuilder.JsProcessing.NOPROCESSING) {
         return name;
      }

      Matcher matcher = javascriptIdentifierRegexpStart.matcher(name);
      String resultName = matcher.replaceAll(this.jsIdentifierReplacement);
      matcher = javascriptIdentifierRegexp.matcher(resultName);
      resultName = matcher.replaceAll(this.jsIdentifierReplacement);
      if (trace.getTraceLevel() >= 2 && !resultName.equals(name)) {
         trace.trace("Converted field " + name + " to javascript field " + resultName);
      }

      return resultName;
   }

   public Object evaluateEcmaWithParams(Trace trace, Map<String, String> paramMap, String ecmaScript, String scriptName) {
      Context cx = Context.enter();

      Object result;
      try {
         Scriptable scope = this.getScope(cx);

         for (String key : paramMap.keySet()) {
            scope.put(this.convert2JavascriptIdentifier(trace, key), scope, paramMap.get(key));
         }

         result = cx.evaluateString(scope, ecmaScript, scriptName, 1, null);
      } finally {
         Context.exit();
      }

      return result;
   }

   private Scriptable getScope(Context cx) {
      Scriptable newScope = cx.newObject(this.sharedScope);
      newScope.setPrototype(this.sharedScope);
      newScope.setParentScope(null);
      return newScope;
   }

   public enum JsProcessing {
      NOPROCESSING,
      REPLACE;
   }
}
