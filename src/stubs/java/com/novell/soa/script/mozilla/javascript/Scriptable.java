package com.novell.soa.script.mozilla.javascript;

/** Compile-time stub. Runtime uses IDM-bundled Rhino. */
public interface Scriptable {
   void put(String name, Scriptable start, Object value);

   void setPrototype(Scriptable prototype);

   void setParentScope(Scriptable parent);
}
