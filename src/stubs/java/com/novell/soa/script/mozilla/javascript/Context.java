package com.novell.soa.script.mozilla.javascript;

/** Compile-time stub. Runtime uses IDM-bundled Rhino. */
public class Context {
   public static Context enter() {
      return new Context();
   }

   public static void exit() {
   }

   public static String toString(Object obj) {
      return obj == null ? "null" : obj.toString();
   }

   public Object evaluateString(Scriptable scope, String source, String sourceName, int lineno, Object securityDomain) {
      return null;
   }

   public Scriptable newObject(Scriptable scope) {
      return new ScriptableObject();
   }
}
