# Generic File Driver (Java 11)

NetIQ Identity Manager **Generic File Driver** shim (`info.vancauwenberge.filedriver`), ported to **Java 11** with **no intentional functional changes**.

| Item | Value |
|------|--------|
| Original binary | `GenFileDriver_1_2/GenFileDriverShim_1.2.jar` (1.2, Java 6 build) |
| Entry class | `info.vancauwenberge.filedriver.shim.driver.GenericFileDriverShim` |
| Source | Decompiled Vineflower sources under `src/main/java` |
| Target bytecode | Java **11** (`--release 11`) |

## Java 11 changes (compatibility only)

1. **`Class.newInstance()` → `getDeclaredConstructor().newInstance()`** (4 call sites: strategy loading + query reader clone). Same reflective instantiation; required after `Class.newInstance()` deprecation/removal path.
2. **Toolchain** set to `--release 11` via Maven.
3. **`SysoutTrace`** restored (used only by `ImageFileReader.main` test harness).
4. **Decompile cleanups required to compile on Java 11** (behavior-preserving):
   - raw `List` for-each loops cast to XDS element types (API returns raw lists)
   - switch-case duplicate local variable rename
   - POI `getCellNum()` → `getColumnIndex()` (same column index; POI 3.x API)
   - `ShutdownHook(null)` → `ShutdownHook()` (synthetic decompiler ctor)

No publisher/subscriber behavior, strategy contracts, or configuration parameters were intentionally altered.

Build product: `target/genfile-driver-shim-1.2.0-java11.jar` (class major version **55** = Java 11).

## Build

### Prerequisites

- JDK 11+ (build uses `--release 11`; JDK 11 recommended for parity)
- Maven 3.6+
- NetIQ DirXML API jars linked under `lib/provided/` (see below)

### Provide IDM API jars

```text
lib/provided/
  dirxml.jar
  dirxml_misc.jar
  nxsl.jar
  xp.jar
  XDS.jar               # XDS model (Parameter, EnumConstraint, …)
  CommonDriverShim.jar
  js.jar                # Novell Rhino (com.novell.soa.script.mozilla.javascript)
  quartz-2.2.1.jar      # optional; for cron file close
  slf4j-api-1.7.5.jar   # optional; with Quartz
```

Example (paths vary by machine):

```bash
mkdir -p lib/provided
IDM=/path/to/idm/jars
ln -sf "$IDM/dirxml.jar" "$IDM/dirxml_misc.jar" "$IDM/nxsl.jar" \
      "$IDM/js.jar" "$IDM/CommonDriverShim.jar" lib/provided/
ln -sf "$IDM/XDS.jar" lib/provided/   # or from IDM Driver Dependencies pack
ln -sf GenFileDriver_1_2/lib/quartz-2.2.1.jar GenFileDriver_1_2/lib/slf4j-api-1.7.5.jar lib/provided/
```

Override:

```bash
mvn -Didm.lib.dir=/path/to/idm/jars package
```

### Compile & package

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 11)
mvn -q clean package
```

Output: `target/genfile-driver-shim-1.2.0-java11.jar`

### Deploy

Copy the JAR to the eDirectory DirXML classes directory (or remote loader), same as the original shim. Keep optional POI/Quartz/SLF4J jars on the classpath when those features are used.

## Layout

```text
src/main/java/     # Driver sources (Java 11)
src/stubs/java/    # Compile-only Novell Rhino stubs (not packaged)
decompiled/        # Original decompile reference (vineflower)
GenFileDriver_1_2/ # Original distribution
DRIVER_DOCUMENTATION.md
pom.xml
```

## License

MPL-2.0 (original Generic File Driver by Stefaan Van Cauwenberge).
