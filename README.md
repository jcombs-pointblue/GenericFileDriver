# Generic File Driver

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
| **`release/2.x`** | **2.x** | GenFile 2 reimplementation: new shim class, allowlisted formats, copy-claim publisher, and other behavior/config changes. | `v2.0.0` (released); `2.0.1-SNAPSHOT` on the branch |

### Rules of thumb

- **1.x** stays a drop-in modernization of upstream 1.2 semantics.
- **2.x** is a new driver (new package, driver id, and GCV model). Document breaking changes in that line’s release notes. See [2.x enhancements](#2x-enhancements-vs-1x) below.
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

## 2.x enhancements (vs 1.x)

**Intent: a new file driver, not a jar swap.** Sources, GCVs, and docs for this line live on [`release/2.x`](https://github.com/jcombs-pointblue/GenericFileDriver/tree/release/2.x). Latest 2.x release: **[v2.0.0](https://github.com/jcombs-pointblue/GenericFileDriver/releases/tag/v2.0.0)**.

| | 1.x (`master`) | 2.x (`release/2.x`) |
|--|----------------|---------------------|
| Shim class | `info.vancauwenberge.filedriver.shim.driver.GenericFileDriverShim` | `com.pointblue.idm.genfile.GenFileDriverShim` |
| Driver id | `SVCGENFILE` | `GENFILE2` |
| Trace root | `GenFileDrv` | `GenFile2` |
| Artifact | `genfile-driver-shim-1.3.0.jar` | `genfile-driver-2.0.0.jar` (Jackson shaded in) |
| JDK | 11 (`--release 11`) | 11 only (`--release 11`) |
| Formats | CSV, XML, XLS, image, raw | CSV, JSON Lines, JSON array, image (publisher) |
| Config | Strategy class names in GCVs | Allowlisted format aliases |
| Publisher claim | Move source into the work dir first | Copy to work; archive or delete source only after success |

Create a **new** driver instance for cutover. v2 is not compatible with v1 GCVs, packages (`SVCGENFILEB` / `SVCGENFILES`), or the v1 shim class.

### What 2.0.0 adds

- **Full reimplementation** under `com.pointblue.idm.genfile` (v1 `info.vancauwenberge` sources are not on this branch).
- **Allowlisted formats** via `pub.format` / `sub.format`. Unknown aliases fail init. Free-form `Class.forName` strategies are not supported.
- **Typed records** (`Record` / `FieldValue`): text or binary fields. Publisher image `content` is emitted as an XDS octet value.
- **Copy-claim publisher:** discover → wait until size and mtime are stable → copy into `pub.workDir/<utc-timestamp>/` → decode → submit XDS → on success archive or delete the **source**; on failure move the source to quarantine and write `<name>.error.txt`. The source is never moved before processing.
- **JSON** as a first-class peer of CSV: JSON Lines and a top-level JSON array, on both channels.
- **Image publisher** with input-byte and pixel budgets, resize modes, JPEG/PNG/`keep` output, and a JPEG quality ladder for `image.maxOutputBytes`. Default sensitive attributes: `content`, `contentBase64`, `imageBytes`.
- **Template association / src-dn** (`${field}`, `${fileName}`, `${fileNameSansExt}`, `${filePath}`) in place of v1 ECMAScript. `src-dn` replaces `+=,.\` with `-`.
- **Subscriber** still handles `add` / `modify` / `instance`, query-back of missing schema attributes on modify, and an empty instance for an associated query. File names use `${timestamp}`, `${uuid}`, and `${field.x}`. Roll by max records, age, and idle. Optional local copy and a no-shell post-process command.
- **Shaded Jackson** in the deploy jar so JSON works from the eDirectory / remote-loader class folder without extra JSON libraries.
- **RETRY handling:** on engine `RETRY`, wait `pub.retryBackoffMs` and resubmit, up to `pub.maxRetries` retries. `SUCCESS` and `WARNING` continue; other statuses fail the file.

### Formats (2.0.0)

| Format | `pub.format` | `sub.format` |
|--------|--------------|--------------|
| CSV | yes | yes |
| JSON Lines | yes | yes |
| JSON array | yes | yes |
| Image | yes | no |
| Disabled | `disabled` (default) | `disabled` (default) |

**Not in 2.0.0 (present on 1.x):** XLS/HSSF, flat XML and in-shim XSLT, raw binary reader, Quartz cron file close, ECMA association/naming scripts, publisher CSV status logger, age-based publisher cleaning, free-form strategy class names.

### Publisher pipeline (2.x)

Each poll lists regular files in `pub.sourceDir` whose names match `pub.filePattern` (glob, or Java regex when `pub.filePatternIsRegex=true`). A missing source directory is treated as empty. A file is claimed only after `pub.stabilityPolls` consecutive observations with the same size and mtime (default `2`). All currently stable matches are processed in that poll (sorted by path).

| Outcome | Source file | Work copy |
|---------|-------------|-----------|
| Success, `pub.archiveDir` set | Moved to archive (`.1`, `.2`, … on name collision) | Left under the timestamped work dir |
| Success, `pub.archiveDir` empty | Deleted | Left under the timestamped work dir |
| Decode / engine failure | Moved to `pub.quarantineDir` plus `.error.txt` | Retained |
| Header-only / empty record set | Treated as success (archive or delete) | Left under the work dir |

`pub.command` accepts `add` (default), `modify`, `delete`, `dynamic`, and `dynamic_input`. `dynamic` queries the vault by association and modifies when exactly one instance is found, otherwise adds. `dynamic_input` deletes when `pub.commandField` matches `pub.commandDeleteRegexp`, otherwise behaves as `dynamic`.

CSV publisher options: `csv.separator` (`,` or `{tab}`), `csv.hasHeader` (header names become field names), `csv.skipEmptyLines`, `pub.encoding`. JSON Lines uses `pub.encoding`. JSON array decoding uses Jackson’s default charset detection.

Metadata keys for `pub.metaData`: `fileName`, `filePath`, `fileSize`, `recordNumber`, `isLastRecord`. Driver default: `fileName,recordNumber`.

### Image publisher (2.x)

Set `pub.format=image`. One file produces one record.

| Field | Meaning |
|-------|---------|
| `content` | Output image bytes (binary / octet) |
| `contentBase64` | Base64 of the output image |
| `mediaType` | `image/jpeg` or `image/png` |
| `width` / `height` | Dimensions after resize |
| `sourceWidth` / `sourceHeight` / `sourceFormat` | Original image |
| `outputFormat` | Encoded format (`jpg` or `png`) |
| `fileName` / `fileSize` | Source file name and byte size |

v1-style schema aliases: `imageBytes` → base64, `imageWidth` / `imageHeight`, `srcWidth` / `srcHeight`, `srcFormat`, `imageFormat`.

Resize: `NONE`, `MAX_EDGE` (longest edge `image.maxEdge`, default `96`), or `BOX` (`image.width` × `image.height`, default `96`×`96`, may distort). `image.outputFormat`: `jpeg` (default), `png`, or `keep` (re-encode JPEG/PNG sources as such; other sources become JPEG). For JPEG, if the encoded size exceeds `image.maxOutputBytes`, quality steps down by `0.1` from `image.jpegQuality` until the budget is met or encoding fails. PNG that exceeds the budget fails. Set a budget to `0` to disable that guard.

On a headless remote loader, prefer `-Djava.awt.headless=true`.

### Subscriber pipeline (2.x)

When `sub.format` is not `disabled`, records are written in `sub.workDir`, then moved to `sub.destDir` on close. Optional `sub.localCopyDir` receives a second copy. `sub.fileNamePattern` default is `out-${timestamp}.csv` (`timestamp` is UTC `yyyyMMddHHmmssSSS`). `${uuid}` is a 32-character hex UUID. `${field.cn}` (or `${cn}`) inserts a text field from the record that opened the file.

Roll defaults: close after `sub.roll.maxRecords=100` records; `sub.roll.maxAgeSeconds` and `sub.roll.idleSeconds` default to `0` (off). `sub.postProcess` is a whitespace-separated command (no shell) run after the dest move, with `${filePath}` and `${fileName}` substituted; it is killed after `sub.postProcessTimeoutSeconds` (default `60`). CSV output uses `csv.separator` and `csv.writeHeader` (default `true`). Binary field values are Base64-encoded in CSV; JSON encoders write binary as JSON binary.

### Configuration defaults (2.x)

Parameters are DirXML init / Designer GCVs. Full tables: [`docs/CONFIG.md` on `release/2.x`](https://github.com/jcombs-pointblue/GenericFileDriver/blob/release/2.x/docs/CONFIG.md). Defaults below match `DriverConfig` on that branch.

**Shared**

| Parameter | Default |
|-----------|---------|
| `objectClass` | `User` |
| `schema` | `cn,givenName,sn,mail` |
| `association-template` | _(empty)_ |
| `source-dn-template` | _(empty)_ |
| `pub.format` | `disabled` |
| `sub.format` | `disabled` |

**Publisher**

| Parameter | Default |
|-----------|---------|
| `pub.sourceDir` | `/var/tmp/genfile2/in` |
| `pub.workDir` | `/var/tmp/genfile2/work` |
| `pub.archiveDir` | _(empty)_ — delete source on success |
| `pub.quarantineDir` | `/var/tmp/genfile2/quarantine` |
| `pub.filePattern` | `*` |
| `pub.filePatternIsRegex` | `false` |
| `pub.pollSeconds` | `10` |
| `pub.stabilityPolls` | `2` |
| `pub.stabilityIntervalMs` | `1000` |
| `pub.command` | `add` |
| `pub.commandField` | _(empty)_ |
| `pub.commandDeleteRegexp` | _(empty)_ |
| `pub.heartbeatMinutes` | `0` (off) |
| `pub.maxRetries` | `3` |
| `pub.retryBackoffMs` | `5000` |
| `pub.metaData` | `fileName,recordNumber` |
| `pub.sensitiveAttributes` | _(empty)_; image format uses `content,contentBase64,imageBytes` when this is empty |
| `pub.encoding` | `UTF-8` |
| `csv.separator` | `,` |
| `csv.hasHeader` | `true` |
| `csv.skipEmptyLines` | `true` |

**Image**

| Parameter | Default |
|-----------|---------|
| `image.maxInputBytes` | `20000000` (`0` = off) |
| `image.maxPixels` | `40000000` (`0` = off) |
| `image.resizeMode` | `MAX_EDGE` |
| `image.maxEdge` | `96` |
| `image.width` / `image.height` | `96` |
| `image.outputFormat` | `jpeg` |
| `image.maxOutputBytes` | `100000` (`0` = off) |
| `image.jpegQuality` | `0.85` (clamped to `0.05`–`1.0`) |

**Subscriber**

| Parameter | Default |
|-----------|---------|
| `sub.workDir` | `/var/tmp/genfile2/sub-work` |
| `sub.destDir` | `/var/tmp/genfile2/out` |
| `sub.localCopyDir` | _(empty)_ |
| `sub.fileNamePattern` | `out-${timestamp}.csv` |
| `sub.encoding` | `UTF-8` |
| `sub.roll.maxRecords` | `100` (`0` = off) |
| `sub.roll.maxAgeSeconds` | `0` (off) |
| `sub.roll.idleSeconds` | `0` (off) |
| `sub.postProcess` | _(empty)_ |
| `sub.postProcessTimeoutSeconds` | `60` |
| `csv.writeHeader` | `true` |

### 2.x docs and samples

On branch `release/2.x`:

- [Architecture](https://github.com/jcombs-pointblue/GenericFileDriver/blob/release/2.x/docs/ARCHITECTURE.md)
- [Configuration](https://github.com/jcombs-pointblue/GenericFileDriver/blob/release/2.x/docs/CONFIG.md)
- [Migration from v1](https://github.com/jcombs-pointblue/GenericFileDriver/blob/release/2.x/docs/MIGRATION_v1.md)
- [Release notes 2.0.0](https://github.com/jcombs-pointblue/GenericFileDriver/blob/release/2.x/docs/RELEASE_NOTES_2.0.0.md)
- [Manual driver setup](https://github.com/jcombs-pointblue/GenericFileDriver/blob/release/2.x/package/README.md) (`GENFILE2B` / `GENFILE2S` are documentation stubs plus sample GCVs; Designer package jars are not shipped in 2.0.0)
- Samples: [CSV publisher](https://github.com/jcombs-pointblue/GenericFileDriver/blob/release/2.x/package/GENFILE2S/samples/csv-publisher.properties), [image publisher](https://github.com/jcombs-pointblue/GenericFileDriver/blob/release/2.x/package/GENFILE2S/samples/image-publisher.properties), [JSON Lines subscriber](https://github.com/jcombs-pointblue/GenericFileDriver/blob/release/2.x/package/GENFILE2S/samples/jsonl-subscriber.properties)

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

2.x layout (on `release/2.x` only): `src/main/java/com/pointblue/idm/genfile/`, `docs/`, `package/GENFILE2B/`, `package/GENFILE2S/`.

## Build

### Prerequisites

- JDK 11+ (1.x targets 11; 2.x is **11 only**)
- Maven 3.6+
- NetIQ DirXML API jars under `lib/provided/` (gitignored)

1.x also needs `js.jar`. Quartz / SLF4J are optional on 1.x. 2.x does not use Rhino, POI, or Quartz; Jackson is a Maven dependency and is shaded into the jar.

```text
lib/provided/
  dirxml.jar
  dirxml_misc.jar
  nxsl.jar
  xp.jar
  XDS.jar
  CommonDriverShim.jar
  js.jar                   # 1.x
  quartz-2.2.1.jar         # optional, 1.x
  slf4j-api-1.7.5.jar      # optional, 1.x
```

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 11)   # macOS example
mvn clean package -DskipTests
# 1.x (master):     target/genfile-driver-shim-1.3.0.jar
# 2.x (release/2.x): target/genfile-driver-2.0.0.jar   (released)
#                    target/genfile-driver-2.0.1-SNAPSHOT.jar  (branch tip)
```

## Syncing with upstream

```bash
git fetch upstream
git checkout master
git log --oneline HEAD..upstream/master
# merge or cherry-pick; keep 1.x Java compatibility patches
```

## Deploy

**1.x:** Place the shim JAR on the eDirectory DirXML classes path or remote loader. Add POI / Quartz / SLF4J when those features are used.

**2.x:** Place `genfile-driver-2.0.0.jar` on that same class path. Create a **new** driver with class `com.pointblue.idm.genfile.GenFileDriverShim` and driver id `GENFILE2`. Set GCVs from the 2.x configuration docs or the sample `.properties` files. Do not replace a v1 shim jar in place.
