# Generic File Driver (Java 11 fork)

NetIQ Identity Manager **Generic File Driver** shim by Stefaan Van Cauwenberge, maintained here with a **Java 11** toolchain.

## Provenance

| | |
|--|--|
| **Upstream (authoritative source)** | [scauwe/Generic-File-Driver-for-IDM](https://github.com/scauwe/Generic-File-Driver-for-IDM) |
| **License** | [MPL-2.0](LICENSE) |
| **Upstream tag aligned** | `1.2` (`fea0769` / release 1.2 lineage) |
| **This fork release** | **1.3.0** (Java 11 modernization of upstream 1.2) |
| **This fork** | [jcombs-pointblue/GenericFileDriver](https://github.com/jcombs-pointblue/GenericFileDriver) (private) |

Git remote `upstream` tracks the public author repository. Product documentation: [vancauwenberge.info](https://vancauwenberge.info/).

Original Cool Solutions / NetIQ community releases are historical binaries; **use the GitHub sources as the code base**, not decompiled JARs.

## What this fork changes

**Intent: Java 11 only — no functional driver behavior changes.**

| Change | Why |
|--------|-----|
| Maven project, `--release 11` | Modern build (upstream is Eclipse / Java 6 target) |
| `Class.newInstance()` → `getDeclaredConstructor().newInstance()` | Java 9+ deprecation; same reflective instantiation |
| POI `getCellNum()` → `getColumnIndex()` | Compatible with POI 3.17 used at compile time |
| `TraceInterface.trace(int,int,String)` on test helpers | Match current DirXML API |
| `SysoutTrace` available on main compile path | Upstream kept it under `test/`; `ImageFileReader.main` references it |

## Layout

```text
src/main/java/     # Shim sources (from upstream + Java 11 patches)
src/test/java/     # Upstream unit tests
package/           # Designer packages (from upstream)
site/              # Upstream site materials
GenFileDriver_1_2/ # Reference binary distribution (1.2 jar + packages + PDF)
pom.xml
DRIVER_DOCUMENTATION.md   # Operational analysis notes for this fork
UPSTREAM_README.md        # Copy of upstream README
LICENSE                   # MPL-2.0 (from upstream)
```

## Build

### Prerequisites

- JDK 11+
- Maven 3.6+
- NetIQ DirXML API jars under `lib/provided/` (gitignored)

```text
lib/provided/
  dirxml.jar
  dirxml_misc.jar
  nxsl.jar
  xp.jar
  XDS.jar
  CommonDriverShim.jar
  js.jar                 # Novell Rhino
  quartz-2.2.1.jar       # optional
  slf4j-api-1.7.5.jar    # optional
```

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 11)   # macOS
mvn clean package -DskipTests
# artifact: target/genfile-driver-shim-1.3.0.jar  (class major 55)
```

Upstream tests need JUnit 4 + Mockito (declared in `pom.xml`). Many tests assume IDM mocks/environment; use `-DskipTests` for a production jar, or `mvn test` when filling out `lib/provided` fully.

## Syncing with upstream

```bash
git fetch upstream
git log --oneline HEAD..upstream/master   # review
# merge or cherry-pick as appropriate, re-apply Java 11 patches if needed
```

## Deploy

Same as original: place the shim JAR on the eDirectory DirXML classes path or remote loader; add POI/Quartz/SLF4J when those features are used.
