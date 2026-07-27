# Generic File Driver

> **Branch `release/2.x` — version line 2.x**  
> Functional modifications and enhancements. Do not cut 1.x releases from this branch.  
> Baseline for 1.x: `master` (latest `v1.3.0`).


NetIQ Identity Manager **Generic File Driver** shim by Stefaan Van Cauwenberge. This repository maintains modern builds and a separate line for functional enhancements.

## Provenance

| | |
|--|--|
| **Upstream** | [scauwe/Generic-File-Driver-for-IDM](https://github.com/scauwe/Generic-File-Driver-for-IDM) |
| **License** | [MPL-2.0](LICENSE) |
| **Upstream baseline** | Tag / lineage **1.2** |
| **This repository** | [jcombs-pointblue/GenericFileDriver](https://github.com/jcombs-pointblue/GenericFileDriver) |

Remote `upstream` tracks the author’s public repository. Product docs: [vancauwenberge.info](https://vancauwenberge.info/).

## Release lines (branches)

GitHub supports multiple long-lived release branches. This repo uses two:

| Branch | Line | Purpose | Version / tags |
|--------|------|---------|----------------|
| **`master`** | **1.x** | Current upstream-compatible code. Java 11+ toolchain modernization only; no intentional driver behavior changes. Future JDK bumps (17, 21, …) stay on this line when they are compatibility-only. | `v1.3.0`, `v1.3.1`, … |
| **`release/2.x`** | **2.x** | Modifications and new features that may change runtime behavior, configuration, or contracts. | `v2.0.0-SNAPSHOT` → `v2.0.0`, `v2.1.0`, … |

### Rules of thumb

- **1.x** stays a drop-in modernization of upstream 1.2 semantics.
- **2.x** is for deliberate product changes (new options, different file handling, etc.). Document breaking changes in that line’s release notes.
- Tag and cut GitHub Releases **from the branch that owns the line** (`master` for 1.x, `release/2.x` for 2.x).
- Do not reuse the same version number on both lines.

### Workflow

```bash
# 1.x maintenance / JDK bumps
git checkout master
# … change, bump pom to 1.x.y, build, tag v1.x.y, gh release create …

# 2.x feature work
git checkout release/2.x
# … implement modifications, bump toward 2.x.y, tag v2.x.y when ready …
```

Optionally merge selected 1.x fixes into 2.x:

```bash
git checkout release/2.x
git merge master   # or cherry-pick specific commits
```

## 1.x changes (vs upstream 1.2)

**Intent: toolchain only.**

| Change | Why |
|--------|-----|
| Maven project, `--release 11` | Modern build (upstream Eclipse / Java 6) |
| `Class.newInstance()` → `getDeclaredConstructor().newInstance()` | Java 9+ API |
| POI `getCellNum()` → `getColumnIndex()` | POI 3.17 API |
| `TraceInterface` helpers | Match current DirXML API |
| `SysoutTrace` on main path | `ImageFileReader.main` reference |

Latest 1.x release: **[v1.3.0](https://github.com/jcombs-pointblue/GenericFileDriver/releases/tag/v1.3.0)**

## Layout

```text
src/main/java/     # Shim sources
src/test/java/     # Unit tests
package/           # Designer packages (upstream)
site/              # Upstream site materials
GenFileDriver_1_2/ # Reference binary distribution (1.2)
pom.xml
DRIVER_DOCUMENTATION.md
UPSTREAM_README.md
LICENSE
```

## Build

### Prerequisites

- JDK 11+ (1.x targets 11; 2.x may raise the bar later)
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
  js.jar
  quartz-2.2.1.jar       # optional
  slf4j-api-1.7.5.jar    # optional
```

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 11)   # macOS example
mvn clean package -DskipTests
# 1.x: target/genfile-driver-shim-1.3.0.jar
# 2.x: target/genfile-driver-shim-2.0.0-SNAPSHOT.jar
```

## Syncing with upstream

```bash
git fetch upstream
git checkout master
git log --oneline HEAD..upstream/master
# merge or cherry-pick; keep 1.x Java compatibility patches
```

## Deploy

Place the shim JAR on the eDirectory DirXML classes path or remote loader. Add POI / Quartz / SLF4J when those features are used.
