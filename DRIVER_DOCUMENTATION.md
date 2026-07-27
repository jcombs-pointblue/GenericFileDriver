# Generic File Driver for NetIQ Identity Manager

**Full functional documentation from decompiled shim sources and vendor materials**

| Field | Value |
|-------|-------|
| Product | Generic File Driver |
| Vendor / Author | Stefaan Van Cauwenberge (`VanCauwenberge.info`) |
| Shim JAR | `GenFileDriverShim_1.2.jar` |
| Implementation version | **1.2** (Manifest `Implementation-Version`) |
| Built | 2018-12-11 22:12:13 UTC (Java 1.6 / Ant 1.8.2) |
| License | Mozilla Public License 2.0 |
| Entry class | `info.vancauwenberge.filedriver.shim.driver.GenericFileDriverShim` |
| Driver identity ID | `SVCGENFILE` |
| Trace suffix | `GenFileDrv` (driver), `ST` (subscriber), `PT` (publisher) |

> **Note:** The included PDF is labeled “shim version 1.1 / January 2018”. The binary here is **1.2** (December 2018). Behavior below is derived from the decompiled **1.2** code, with package docs and PDF used as secondary references.

---

## 1. What this driver is

This is a **Java DirXML/IDM driver shim** that exchanges identity data with the Identity Vault through **files on disk**, not a live application protocol.

It is a more capable alternative to NetIQ’s built-in **Delimited Text** driver:

| Capability | Delimited Text (typical) | Generic File Driver |
|------------|--------------------------|---------------------|
| Formats | CSV-like | CSV, XML, XLS (POI), images, raw binary/text |
| Event shape | Often needs XSLT | Native XDS `add` / `modify` / `delete` / `instance` |
| Subscriber events | Limited | Full `add`, `modify`, `instance` |
| Modify completeness | Policy/XSLT | Auto **query-back** for missing schema attributes |
| Associations / src-dn | Policies | Optional **ECMAScript** in driver parameters |
| Publisher buffering | Varies | Streaming with max **20** records prefetched |
| Interruptible file read | Limited | Honors driver stop mid-file |
| Metadata | Limited | recordNumber, isLastRecord, file path/name/size |
| Publisher logging | N/A | Optional CSV status log per record |
| Extensibility | Fixed | **Strategy pattern** — plug-in class names for locate/read/write/etc. |

**Not** supported by NetIQ TAC (Cool Solutions style). Use at your own risk.

---

## 2. Distribution layout

```
GenFileDriver_1_2/
├── GenFileDriverShim_1.2.jar          # Runtime driver shim (deploy to eDir classes or remote loader)
├── SVCGENFILEB_1.0.0.20181004231854.jar   # Designer base package (config UI / driver params)
├── SVCGENFILES_0.0.1.20151212232629.jar   # Designer sample package (policies + sample config)
├── Generic File driver for IDM.pdf    # Vendor user guide (21 pages)
└── lib/                               # Optional Quartz + SLF4J for cron file close
    ├── quartz-2.2.1.jar
    ├── slf4j-api-1.7.5.jar
    ├── slf4j-idmTrace.jar             # Routes Quartz logs into IDM trace
    └── slf4j-idmTrace.properties
```

### Deployment

1. Copy `GenFileDriverShim_1.2.jar` to the eDirectory DirXML classes folder (or remote loader).
2. For **XLS**, also deploy Apache POI (not bundled).
3. For **Quartz cron** subscriber file close, also deploy the three `lib/` JARs.
4. Restart eDirectory / remote loader.
5. In Designer: start from **Tools → Delimited Text**, select **Generic File Base** (`SVCGENFILEB`), optionally add **Sample** (`SVCGENFILES`).

### Package symbolic names

| Package | Symbolic name | Role |
|---------|---------------|------|
| SVCGENFILEB | `com.vancauwenberge.svcgenfileb` | Base configuration / GCV UI for shim parameters |
| SVCGENFILES | `com.vancauwenberge.svcgenfiles` | Sample policies and sample field mapping |

---

## 3. Decompiled sources (this workspace)

Decompilation was performed with tools already on this machine:

| Tool | Path | Output |
|------|------|--------|
| **CFR 0.152** | `~/DesignerModernPlatform/lib/cfr-0.152.jar` | `decompiled/cfr/` |
| **Vineflower 1.12.0** | `~/DesignerModernPlatform/lib/vineflower-1.12.0.jar` | `decompiled/vineflower/` |

Also available: `~/Documents/Clients/Aalborg/WARs/cfr-0.150.jar`.

**76 Java source files** under `info.vancauwenberge.filedriver.*` from both decompilers.

Extracted Designer packages: `decompiled/packages/SVCGENFILEB/`, `decompiled/packages/SVCGENFILES/`.

```bash
# Re-decompile if needed
java -jar ~/DesignerModernPlatform/lib/cfr-0.152.jar \
  GenFileDriver_1_2/GenFileDriverShim_1.2.jar \
  --outputdir decompiled/cfr --caseinsensitivefs true

java -jar ~/DesignerModernPlatform/lib/vineflower-1.12.0.jar \
  GenFileDriver_1_2/GenFileDriverShim_1.2.jar decompiled/vineflower
```

---

## 4. High-level architecture

```
                    ┌─────────────────────────────────────────┐
                    │     GenericFileDriverShim               │
                    │  implements DriverShim, IDriver         │
                    │  - schema, objectClass                  │
                    │  - ECMA association / src-dn scripts    │
                    │  - getSchema / init / shutdown          │
                    └───────────────┬─────────────────────────┘
                                    │
              ┌─────────────────────┴─────────────────────┐
              ▼                                           ▼
┌─────────────────────────────┐           ┌──────────────────────────────────┐
│ FileDriverSubscriptionShim  │           │ FileDriverPublicationShim        │
│ (SubscriptionShim)          │           │ (PublicationShim + Query)        │
│ Trace: ...\ST               │           │ Trace: ...\PT                    │
└──────────────┬──────────────┘           └────────────────┬─────────────────┘
               │ strategies                                │ loads impl class
               ▼                                           ▼
  IFileStartStrategy          IPublisherImplStrategy:
  IFileNameStrategy           ├─ FileDriverPublicationShimImpl  (default)
  IFileWriteStrategy          └─ DisabledPublicationShimImpl
  IPostProcessStrategy                     │ strategies
                                           ▼
                              IFileLocatorStrategy
                              IFileSorterStrategy
                              IFileReadStrategy
                              IPubFileCleanStrategy
                              IPublisherLoggerStrategy
```

### Design principles

1. **Strategy pattern** — Almost every I/O behavior is a class name in driver config, loaded via `Class.forName(...).newInstance()`.
2. **Flat record model** — Every record is `Map<String, String>` (field → single string value). Multi-value / structured XDS values are flattened on the subscriber.
3. **Native XDS** — Publisher emits real `add`/`modify`/`delete` documents; subscriber consumes the same.
4. **Channel shims** wrap optional/disabled implementations and common parameter plumbing.

---

## 5. Package map (all classes)

```
info.vancauwenberge.filedriver
├── Build                          # Manifest-derived version strings
├── api/                           # Strategy interfaces + AbstractStrategy
│   ├── IDriver, IStrategy, IShutdown
│   ├── IPublisherStrategy, ISubscriberStrategy
│   ├── IFileLocatorStrategy, IFileSorterStrategy, IFileReadStrategy
│   ├── IFileNameStrategy, IFileStartStrategy, IFileWriteStrategy
│   ├── IPostProcessStrategy, IPubFileCleanStrategy
│   ├── IPublisherLoggerStrategy, ISubscriberFileListener
│   └── AbstractStrategy           # Enum → IDM Parameter map helpers
├── shim/
│   ├── AbstractShim, ChannelShim, ConnectionInfo
│   ├── FileDriverSubscriptionShim
│   ├── FileDriverPublicationShim
│   └── driver/
│       ├── AbstractDriverShim
│       └── GenericFileDriverShim  # DriverShim entry point
├── filepublisher/
│   ├── FileDriverPublicationShimImpl   # Main publisher loop
│   ├── DisabledPublicationShimImpl
│   ├── PublisherStateMeta
│   └── IPublisher, IPublisherImplStrategy
├── filelocator/     RegExpFileLocator
├── filesorter/      FilePropertySorter, NoSortSorter
├── filereader/
│   ├── RecordQueue, DummyFileReader
│   ├── csv/   CSVFileReader, CSVFileParser, UnicodeReader
│   ├── xml/   XMLFileReader, XPathXMLFileReader, SaxHandler
│   ├── xls/   XlsFileReader
│   ├── image/ ImageFileReader
│   └── raw/   RawFileReader
├── filelogger/      PublisherCSVLogger, PublisherNoLogger
├── filepubclean/    AgePubCleaningStrategy, NoPubCleaningStrategy
├── filename/        GUID*, SimpleDateFormat*, EcmaScript*, RandomGUID
├── filestart/       BasicNewFileDecider, ForceCloseJob, QuartzUtil
├── filewriter/      CSV*, XML*, Xls*, DummyFileWriter
├── filepostprocess/ ExternalExec
├── query/           QueryMatcher, AndMatcher, AttributeMatcher,
│                    AssociationMatcher, NullMatcher   # publisher query-back (beta)
├── init/            XDSInitParser
├── exception/       ReadException, WriteException
└── util/            EcmascriptBuilder, MetaDataManager, Util,
                     XDSInstanceDocument, Errors, TraceLevel, Test*
```

---

## 6. Driver lifecycle

### 6.1 `init(XmlDocument)`

`GenericFileDriverShim.init`:

1. Parse `XDSInitDocument`; set RDN / src-dn / trace name.
2. Load **driver-level** parameters (`DriverParam` enum).
3. Construct `FileDriverSubscriptionShim` and `FileDriverPublicationShim`.
4. Return success status with echoed parameters.

Driver-level parameters:

| Param | Default | Purpose |
|-------|---------|---------|
| `schema` | `LastName,FirstName,Title,Email,WorkPhone,Fax,WirelessPhone,Description` | Comma-separated application field names (single class schema) |
| `objectClass` | `User` | Application class name used on all events |
| `association-field-script` | (empty) | ECMAScript expression for association value |
| `source-field-script` | (empty) | ECMAScript for publisher `src-dn` |
| `js-processing` | `NOPROCESSING` | How to sanitize field names used as JS identifiers |
| `js-replacement-char` | `_` | Replacement char when mode is Replace |
| `include-ecma-libraries` | `false` | Load driver-linked ECMA libraries into shim |

### 6.2 `getSchema`

Builds a flat hierarchical schema: one class (`objectClass`), one single-valued attribute per schema field. Publisher may **extend** schema with metadata fields (`recordNumber`, `fileName`, …) via `extendSchema`.

### 6.3 Publisher `start` / Subscriber `execute`

- **Publisher** is long-running: poll loop + optional heartbeats until shutdown.
- **Subscriber** is command-driven: each vault-to-app document is handled in `execute`.

### 6.4 `onStart` (when publisher starts)

Optionally loads linked DirXML ECMAScript libraries (`DirXML-Policies` level path `"3"`) into `EcmascriptBuilder` for association / naming scripts.

### 6.5 `shutdown`

Closes open subscriber files, notifies strategies implementing `IShutdown`, stops publisher poll loop.

---

## 7. Publisher channel (app → vault)

### 7.1 Facade vs implementation

`FileDriverPublicationShim` only exposes:

- `pub_heartbeatInterval` (minutes, default `0` = off)
- `pub_impl_class` (default `FileDriverPublicationShimImpl`)

Set `pub_impl_class` to  
`info.vancauwenberge.filedriver.filepublisher.DisabledPublicationShimImpl`  
to disable publishing.

### 7.2 Implementation parameters (`FileDriverPublicationShimImpl`)

| Param | Default | Purpose |
|-------|---------|---------|
| `pub_fileLocator` | `RegExpFileLocator` | Find input files |
| `pub_FileSorter` | `NoSortSorter` | Order of processing |
| `pub_fileReader` | `CSVFileReader` | Parse records |
| `pub_fileClean` | `NoPubCleaningStrategy` | Cleanup after process |
| `pub_FileLogger` | `PublisherNoLogger` | Status logging strategy |
| `pub_pollingInterval` | `10` (seconds) | Poll frequency |
| `pub_workDir` | `/var/opt` | Temp work root; files moved under timestamped subdirs |
| `pub_metaData` | empty | Comma list: `recordNumber`, `isLastRecord`, `filePath`, `fileName`, `fileSize` |
| `pub_sensitiveAttributes` | empty | Comma list; values get `is-sensitive="true"` |
| `pub_command` | `add` | `add` \| `modify` \| `dynamic` \| `dynamic_input` \| `delete` |
| `pub_command_fieldName` | empty | Field for DYNAMIC_INPUT delete detection |
| `pub_command_delete_regexp` | empty | Regexp matching delete |
| `pub_IsLogging` | `false` | Enable logger strategy |
| `pub_logFieldStatus` / `StatusMessage` / `RecordNumber` / `EventID` | empty | CSV log column mapping |

### 7.3 Main poll loop

```
start():
  if publisher-state says incomplete file → resume after last recordNumber
  loop until shutdown:
    if poll interval elapsed:
      locate files → sort → pick first
      onPreFile cleanup hook
      move file into workDir/yyyy.MM.dd_HH.mm.ss/<name>
      processFile(workFile, skip=0)
      onPostFile cleanup hook
    else if heartbeat due:
      send heartbeat document
    sleep min(remaining poll, remaining heartbeat)
```

**Move-before-read** is intentional: source drop folder is drained so the same file is not picked twice; recovery uses **publisher state** embedded in status documents.

### 7.4 `processFile` (streaming)

1. Open file via `IFileReadStrategy`.
2. Open optional log file: `<name>.log.<ext>` next to work file.
3. Prefetch two records (`this` + `next`) so `isLastRecord` can be set when `next == null`.
4. For each record:
   - Attach static metadata (file size/name/path) + dynamic (record #, last flag).
   - Build XDS command (`add`/`modify`/`delete`).
   - Attach publisher state (`recordNumber`, `filePath`, `fileReader` class).
   - `processor.execute` into the engine.
   - On status **RETRY**, wait 30s and re-execute same command (until success or shutdown).
   - Log status to CSV logger if enabled.
5. On clean finish, send state with `recordNumber = -1` (“file finished nicely”).
6. Close reader and logger.

`RecordQueue` (used by CSV/XML streaming parsers) caps prefetch at **20** records and blocks the parser thread when full.

### 7.5 Command generation

| Mode | Behavior |
|------|----------|
| `ADD` | Always `XDSAddElement` with all record fields |
| `MODIFY` | Always `XDSModifyElement` with remove-all + add-value per field (**can force merge / query-back in engine — expensive**) |
| `DYNAMIC` | Query vault by association; if exactly one instance → modify (with dest-dn), else add |
| `DYNAMIC_INPUT` | If `command_field` matches `delete_regexp` → delete; else same as DYNAMIC |
| `DELETE` | Always `XDSDeleteElement` with association |

Association / src-dn come from ECMA scripts on the driver when configured. `src-dn` sanitizes `+=,.\` to `-`.

Sensitive attributes mark the value element `is-sensitive="true"` (useful for base64 images / PII in traces).

### 7.6 Publisher state / crash recovery

Publisher state attributes on documents:

- `recordNumber` — last successfully processed record; `-1` = file complete
- `filePath` — work file path
- `fileReader` — reader class name (must match on resume)

On re-init, if last state was incomplete and reader class unchanged, the shim reopens that work file and **skips** already-processed records.

### 7.7 Publisher query-back (beta)

`FileDriverPublicationShimImpl.query` supports limited queries while a file is open (matchers under `query/`). Intended for merge/filter scenarios. Marked beta in code and docs.

### 7.8 File reader strategies

#### CSV — `CSVFileReader`

Background parse thread → `RecordQueue`. Options: separator (`,`, `{tab}`, `{space}`), header present, use header names vs driver schema, skip empty lines, forced encoding (BOM-aware `UnicodeReader`).

#### XML — `XMLFileReader`

Expects “flat” structure:

```xml
<root>
  <aRecord>
    <aField>avalue</aField>
    <anotherField>anotherValue</anotherField>
  </aRecord>
  ...
</root>
```

Optional pre-XSLT, tag names vs schema, forced encoding. SAX-based streaming via `SaxHandler`.  
Also present: `XPathXMLFileReader` (XPath-oriented variant).

#### XLS — `XlsFileReader`

Reads one sheet via Apache POI; **loads sheet into memory**. Sheet name + header options. Author notes code is old (circa 2006 POI era).

#### Image — `ImageFileReader`

One image per file → synthetic fields:

| Field | Meaning |
|-------|---------|
| `imageBytes` | Base64 of output image |
| `imageHeight` / `imageWidth` / `imageFormat` | After resize/transcode |
| `srcHeight` / `srcWidth` / `srcFormat` | Original |

Options: resize (Exact vs Max dimensions + padding color), transcode format (`png`, `jpeg`, …). Memory-heavy.

#### Raw — `RawFileReader`

Whole file → `rawData` (base64 binary or text string). Max size guard; encoding for text mode.

#### Dummy — `DummyFileReader`

No-op / test placeholder.

### 7.9 Locator, sorter, cleaner, logger

| Role | Class | Behavior |
|------|-------|----------|
| Locator | `RegExpFileLocator` | Scan folder; `FileFilter` on regex (`(?i).*\.csv`) |
| Sorter | `FilePropertySorter` | Sort by Java `File` property method (`getName`, `lastModified`, …) asc/desc |
| Sorter | `NoSortSorter` | First file as returned by locator |
| Clean | `NoPubCleaningStrategy` | Keep everything |
| Clean | `AgePubCleaningStrategy` | Periodically delete aged files matching regex |
| Logger | `PublisherCSVLogger` | CSV of status / message / record # / event id |
| Logger | `PublisherNoLogger` | Disabled |

---

## 8. Subscriber channel (vault → app)

### 8.1 Parameters

| Param | Default | Purpose |
|-------|---------|---------|
| `sub_FileNameStrategy` | `SimpleDateFormatFileNameStrategy` | How to name new files |
| `sub_FileStartStrategy` | `BasicNewFileDecider` | When to roll files |
| `sub_FileWriteStrategy` | `DummyFileWriter` (code default) | Format of output |
| `sub_PostProcessStrategy` | `ExternalExec` | After file closed |
| `sub_WorkDir` | `/var/opt/temp` | Open/write location |
| `sub_DestFolder` | `/var/opt` | Final location after close |
| `sub_LocalCopyPath` | empty | Optional second copy of closed files |

Authentication (`XDSAuthenticationInfo`) is captured into `ConnectionInfo` (user/password/server) for post-process triggers.

### 8.2 Command dispatch

Only the configured `objectClass` is handled:

| Command | Handler | Query-back? |
|---------|---------|-------------|
| `add` | Extract attrs → `addRecord` → optional `add-association` in result | No |
| `instance` | Same as full record write | No |
| `modify` | Collect present attrs; **query vault for missing schema attrs**; then write | Yes (unless “close-only”) |
| `query` with association | Return **empty instance** (supports sync/merge without real app data) | N/A |
| other | Trace “unhandled” | — |

**Close-only optimize:** if modify is missing **all** schema attributes *and* `IFileStartStrategy.requiresNewFile(data)` is true, the shim only closes the current file — no query-back (used to force file roll from policy).

### 8.3 Write pipeline (`addRecord`)

```
synchronized(fileLock):
  if !open OR fileStarter.requiresNewFile(data):
    finishFile()
    startFile(data)   // name strategy → open writer in workDir
  fireBeforeRecordAdded
  writer.writeRecord(data)
  increment counters
fireAfterRecordAdded
```

`finishFile`:

1. `fileWriter.close()` → temp file handle
2. Move to `sub_DestFolder`
3. Optional copy to `sub_LocalCopyPath`
4. `IPostProcessStrategy` (e.g. external command)
5. Fire file-closed listeners
6. Persist subscriber state `addCount` (total records ever written)

A **JVM shutdown hook** attempts `finishFile()` on abrupt process death.

### 8.4 File start strategy — `BasicNewFileDecider`

`requiresNewFile` becomes true when any enabled condition hits:

| Option | Effect |
|--------|--------|
| `newFile_MaxRecords` | Close after N records (0 = disabled) |
| `newFile_MaxFileAge` | Seconds since first write |
| `newFile_InactiveSaveInterval` | Close after idle seconds |
| `newFile_FieldName` | If field value is `"true"`, force new file for this record (overrides max-record when present) |
| `newFile_CronExpression` | Quartz cron to force close (`ForceCloseJob`) — needs Quartz + SLF4J jars |

Implements `ISubscriberFileListener` + `IShutdown` to manage monitors/scheduler.

### 8.5 File name strategies

| Class | Pattern |
|-------|---------|
| `GUIDFileNameStrategy` | `<prefix><GUID><postfix>` |
| `SimpleDateFormatFileNameStrategy` | `SimpleDateFormat` string + timezone |
| `EcmaScriptFileNameStrategy` | ECMA over record fields, e.g. `Email + ".csv"` |

### 8.6 File write strategies

| Class | Notes |
|-------|-------|
| `CSVFileWriter` | Separator, header, encoding, optional always-quote (1.1+ feature) |
| `XMLFileWriter` | Root/record element names, encoding, optional post-XSLT |
| `XlsFileWriter` | One sheet; header row option; POI; legacy |
| `DummyFileWriter` | No real output (placeholder default in code) |

### 8.7 Post-process — `ExternalExec`

After close, can run an external process:

- Command line tokenized with space-separated CSV parser
- Optional working directory
- Max wait seconds
- Optional stdin trigger lines for username / password / connect URL (from `ConnectionInfo`)
- Captures stdout into IDM trace via `LineScanner`

---

## 9. ECMAScript integration

`EcmascriptBuilder` uses Mozilla Rhino (`com.novell.soa.script.mozilla.javascript.Context`) — the same engine DirXML policies use.

**Uses:**

1. Driver `association-field-script` — publisher associations; subscriber add-association responses  
2. Driver `source-field-script` — publisher `src-dn`  
3. `EcmaScriptFileNameStrategy` — subscriber file names  

Record fields are injected as script variables. `js-processing` controls illegal identifier handling (`NoProcessing` vs `Replace`). Optional shared libraries from the driver’s linked ECMA policies when `include-ecma-libraries=true`.

---

## 10. Sample package policies (SVCGENFILES)

From the vendor PDF; policies are package XML, not Java:

| Policy | Purpose |
|--------|---------|
| `SVCGENFILES-itp-InitPubLogMessage` | Init `pubLogMessage` on add/modify |
| `SVCGENFILES-pub-etp-StripInitParams` | Strip publisher state after schema map (avoids extra status → extra log lines) |
| `SVCGENFILES-pub-mp` | Match on Internet Email Address |
| `SVCGENFILES-pub-cp` | Require Surname + Internet Email Address; set log message on veto |
| `SVCGENFILES-pub-pp` | Placement under driverset GCV `idv.dit.data.users` |
| `SVCGENFILES-otp-PubLogMessage` | Append `pubLogMessage` to status text |

---

## 11. Operational data flows

### Publisher (file drop → Identity Vault)

```
Source folder (regex match)
        │
        ▼  poll every N seconds
   Move into workDir/timestamp/
        │
        ▼
   Reader strategy → Map fields (+ metadata)
        │
        ▼
   Build XDS add/modify/delete (+ association ECMA)
        │
        ▼
   engine execute → policies → eDirectory
        │
        ▼
   Status → optional CSV logger; RETRY re-waits 30s
        │
        ▼
   State recordNumber=-1 when file done
   Cleaner strategy may age-delete work files
```

### Subscriber (Identity Vault → file)

```
eDirectory event → policies → XDS add/modify/instance
        │
        ▼
   SubscriberShim.extract Map
   (modify: query-back missing attrs)
        │
        ▼
   FileStartStrategy: roll file?
        │ yes
        ▼
   NameStrategy → open Writer in workDir
        │
        ▼
   writeRecord
        │
        ▼  on roll / shutdown / max age / cron / idle
   close → move DestFolder → optional local copy
        → ExternalExec post-process
```

---

## 12. Dependencies

| Dependency | Required? | Role |
|------------|-----------|------|
| NetIQ DirXML Java API (`com.novell.nds.dirxml.driver.*`) | Always | Shim contracts, XDS model |
| Rhino / Novell ECMA (`com.novell.soa.script.mozilla.javascript`) | For ECMA params | Association / naming scripts |
| Apache POI | XLS only | Excel read/write |
| Quartz 2.2.1 | Cron file close only | Subscriber scheduler |
| SLF4J + `slf4j-idmTrace` | With Quartz | Quartz logging → IDM trace |
| Java image I/O SPI | Image reader | PNG/GIF/JPEG/BMP by default |

Compiled against **Java 6**. File move uses Java 6–compatible logic (per version history; later also `Files.move` appears in subscriber).

---

## 13. Extensibility guide

To add a custom format:

1. Implement the right interface (`IFileReadStrategy` or `IFileWriteStrategy`, etc.).
2. Optionally extend `AbstractStrategy` and define a `Parameters` enum implementing `IStrategyParameters`.
3. Deploy your class on the classpath with the shim.
4. Put the fully qualified class name in the corresponding driver parameter (`pub_fileReader`, `sub_FileWriteStrategy`, …).

Optional: implement `IShutdown` for clean teardown; implement `ISubscriberFileListener` to react to open/close/record events (as `BasicNewFileDecider` does).

---

## 14. Notable behaviors and caveats

1. **Single object class** — Schema is one flat class; not a multi-class application model.
2. **Single-valued fields** — Multi-value XDS collapses to first / concatenated structured components.
3. **Publisher `modify` is costly** — Can force engine merge/query-back; docs recommend prefer `add` or `dynamic`.
4. **XLS path is legacy** — Needs external POI; not recently revalidated by author.
5. **Images and raw files are memory-bound** — Full content (and resize intermediates) in heap.
6. **Publisher state stripping** — Sample policies remove state after schema map so logging does not double-count status documents.
7. **Driver ID** hard-coded in identity response as `SVCGENFILE` with reported version string `3.5.2` (DirXML activation compatibility, not product 1.2).
8. **Not NetIQ-supported** — Cool Solutions disclaimer applies.

---

## 15. Version highlights (from PDF + binary)

| Version | Highlights |
|---------|------------|
| 1.2 (this JAR) | Dec 2018 binary; supersedes PDF 1.1 labeling |
| 1.1 | Sensitive attrs; Image + Raw readers; CSV always-quote |
| 1.0 | Uncompressed JAR for Windows discovery |
| 0.9 | Package split base/sample; pub logging; local copy; file-close after Nth record |
| 0.8 | Pub clean; disable publisher; dynamic_input/delete; ECMA identifier sanitize; ECMA libraries |
| 0.6 | Quartz cron close; IShutdown; empty instance on associated query |
| 0.4–0.3 | Query-back beta; ECMA association/src-dn; modify auto-query |

---

## 16. Quick reference — strategy class names

### Publisher

```
info.vancauwenberge.filedriver.filepublisher.FileDriverPublicationShimImpl
info.vancauwenberge.filedriver.filepublisher.DisabledPublicationShimImpl

info.vancauwenberge.filedriver.filelocator.RegExpFileLocator
info.vancauwenberge.filedriver.filesorter.FilePropertySorter
info.vancauwenberge.filedriver.filesorter.NoSortSorter

info.vancauwenberge.filedriver.filereader.csv.CSVFileReader
info.vancauwenberge.filedriver.filereader.xml.XMLFileReader
info.vancauwenberge.filedriver.filereader.xml.XPathXMLFileReader
info.vancauwenberge.filedriver.filereader.xls.XlsFileReader
info.vancauwenberge.filedriver.filereader.image.ImageFileReader
info.vancauwenberge.filedriver.filereader.raw.RawFileReader

info.vancauwenberge.filedriver.filepubclean.NoPubCleaningStrategy
info.vancauwenberge.filedriver.filepubclean.AgePubCleaningStrategy
info.vancauwenberge.filedriver.filelogger.PublisherCSVLogger
info.vancauwenberge.filedriver.filelogger.PublisherNoLogger
```

### Subscriber

```
info.vancauwenberge.filedriver.filename.GUIDFileNameStrategy
info.vancauwenberge.filedriver.filename.SimpleDateFormatFileNameStrategy
info.vancauwenberge.filedriver.filename.EcmaScriptFileNameStrategy

info.vancauwenberge.filedriver.filestart.BasicNewFileDecider

info.vancauwenberge.filedriver.filewriter.CSVFileWriter
info.vancauwenberge.filedriver.filewriter.XMLFileWriter
info.vancauwenberge.filedriver.filewriter.XlsFileWriter
info.vancauwenberge.filedriver.filewriter.DummyFileWriter

info.vancauwenberge.filedriver.filepostprocess.ExternalExec
```

---

## 17. Where to read the code first

| Goal | Start here |
|------|------------|
| Driver entry / schema / ECMA | `decompiled/cfr/.../GenericFileDriverShim.java` |
| Subscriber write path | `.../FileDriverSubscriptionShim.java` |
| Publisher poll / records | `.../FileDriverPublicationShimImpl.java` |
| Strategy contracts | `decompiled/cfr/.../api/*.java` |
| Metadata fields | `.../util/MetaDataManager.java` |
| Streaming buffer | `.../filereader/RecordQueue.java` |
| Designer defaults | `decompiled/packages/SVCGENFILEB/package_import.xml` |
| Sample policies | `decompiled/packages/SVCGENFILES/package_import.xml` |
| Vendor UI guide | `GenFileDriver_1_2/Generic File driver for IDM.pdf` |

---

---

## 18. Troubleshooting: publisher / “modified files” (verified against MIT PhotoImport traces)

### 18.1 Design fact

The publisher is a **drop-folder processor**, not an mtime watcher.

1. `RegExpFileLocator` lists names in `regExp-sourceFolder` that match the regex.
2. Each accepted file is **moved** into `pub_workDir/<timestamp>/` and then read.
3. Reprocessing the same logical photo requires a **new drop** into the source folder (same or new filename).

### 18.2 Code path that *can* skip files: exclusive lock in `RegExpFileLocator`

```java
// RegExpFileFilter.accept()
new RandomAccessFile(actualFile, "rw");
channel.tryLock();
// tryLock()==null or FileNotFoundException → "File is locked, ignored"
```

Trace marker: **`File is locked, ignored:`** (level 2).

### 18.3 MIT PhotoImport traces — theory check (July 2026 logs)

Location analyzed: client photo driver traces (`photoImport.trace` … `_9`).

| Hypothesis | Evidence in traces | Verdict |
|------------|--------------------|---------|
| NFS `tryLock` skips modified files | **0** hits for `File is locked` across **all** rotated logs (~1 GB) | **Refuted for this environment** |
| Move failures on NFS | **0** `Move failed` / `failed to delete` / `Non-atomic move` | **Not observed** |
| Drop path is NFS | Config: `regExp-sourceFolder=/var/tmp/photoImport/in`, work=`/var/tmp/GenFileDriver/photowork` | Driver sees **local `/var/tmp`**, not an NFS path |
| Regex rejects non-JPG | Pattern `(?i).*\.jpg`; e.g. `50005912.png` → **40×** `File does not match regexp, ignored` over ~3 minutes | **Confirmed** |
| Re-drop / content change not processed | Same name `50005912.jpg` processed **3×** (14:01, 14:05, 14:09); sizes **1915040 → 1915040 → 2407625**; each `processFile: status == 'success'`; XDS `<modify class-name="User">`; user resolve `workforceID=50005912` → `\LLVAULT\MITLL\MA14597` | **Refuted** — modified JPG **is** picked up when re-landed as `.jpg` |
| New files work | Daily ~07:00 batches of new `*.jpg` all move + process with success | **Confirmed** |

**Conclusion for PhotoImport:** the lock/NFS theory does **not** explain the reported symptom. When a qualifying `.jpg` appears (including a **changed** same-name file), the shim moves it, reads it, emits **modify**, and policies complete successfully.

What the traces **do** show as a real skip path:

1. **Extension filter** — only `(?i).*\.jpg`. PNG (and any other extension) is listed every poll and ignored.
2. **Policy name parsing** assumes `.jpg`: `replace-all("\.jpg","", fileName)` → `workforceID`. A `.jpeg`/`.png` name would also break association even if the regex were widened.
3. **If “modified photos on NFS” never appear under `/var/tmp/photoImport/in`**, the driver never sees them. That is **upstream of the shim** (copy/rsync/job that feeds the drop folder). Traces only list files once they exist in that local path.

### 18.4 Trace markers to use

| Trace text | Meaning |
|------------|---------|
| `File matches regexp:…` | Name passed regex (lock probe also succeeded if you then see process) |
| `File is locked, ignored:…` | Lock/`rw` open failed — **not seen on MIT PhotoImport** |
| `File does not match regexp, ignored:…` | Extension/name not matching `regExp-regExp` — **seen for `.png`** |
| `File to process:` / `Moving file from` / `processFile: start` | Accepted into publisher pipeline |
| `processFile: status == 'success'` | Engine returned success for that record |

### 18.5 Practical guidance for this photo driver

1. Land **only** `*.jpg` (case-insensitive) in `/var/tmp/photoImport/in`.
2. For photo updates: **re-drop** the file into that folder after the previous run moved it away (traces prove same name + new bytes works).
3. If source of truth is NFS: fix the **staging job** so updates are copied/renamed into `/var/tmp/photoImport/in`, not only first-time creates.
4. Optionally widen regex + policy strip for other extensions if required (`(?i).*\.(jpg|jpeg|png)` and matching strip rules).
5. Keep the lock-on-NFS theory in reserve for deployments where source **is** an NFS mount and traces show `File is locked, ignored`.

---

*Documentation generated from CFR/Vineflower decompilation of `GenFileDriverShim_1.2.jar`, extracted package XML, and the bundled PDF.*
