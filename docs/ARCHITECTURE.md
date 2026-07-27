# GenFile 2 Architecture

## Identity

| | |
|--|--|
| Entry class | `com.pointblue.idm.genfile.GenFileDriverShim` |
| Driver id | `GENFILE2` |
| Line | `release/2.x` / version `2.0.1-SNAPSHOT` (released `2.0.0`) |
| JDK | **11** (`--release 11`) only for engine compatibility |

## Principles

1. **Records and binaries are peers** — CSV/JSON identity rows and image attribute loads share discovery, claim, and command emission.
2. **Copy-claim publisher** — never move source first; archive/delete only after success; quarantine on failure.
3. **Allowlisted formats** — `csv`, `jsonl`, `json-array`, `image` (pub); no free-form `Class.forName` from GCVs.
4. **Stability before claim** — size + mtime unchanged across polls (implemented in publisher PR).
5. **Typed model** — `Record` / `FieldValue` (text or binary), not only `Map<String,String>`.

## Package layout

```text
com.pointblue.idm.genfile
├── GenFileDriverShim
├── BuildInfo
├── config/          DriverConfig, PublisherFormat, SubscriberFormat
├── model/           Record, FieldValue, Schema
├── publisher/       PublisherChannel, claim, stability, CommandFactory
├── subscriber/      SubscriberChannel, OutputFileSession, roll, post-process
├── format/          csv, json, image
├── association/     TemplateAssociationResolver
├── naming/          FileNameGenerator
├── spi/             discover / decode / encode / claim interfaces
└── util/            StatusDocs, PathMoves
```

## v2.0 formats

| Format | Publisher | Subscriber |
|--------|-----------|------------|
| CSV | yes | yes |
| JSON Lines | yes | yes |
| JSON array | yes | yes |
| Image | yes | no (v2.0) |

**Dropped vs v1:** XLS/HSSF, flat XML + in-shim XSLT, Class.forName strategies.

## Channel lifecycle (target)

### Publisher
Discover → stabilize → copy to work → decode → XDS commands → archive source / quarantine.

### Subscriber
Execute add/modify/instance → query-back missing attrs → encode into rolled files → dest + optional local copy + optional post-process.

## Implementation status

| Area | Status |
|------|--------|
| DriverShim init/schema/shutdown | Done (PR1) |
| Config allowlist | PR1–PR4 GCVs |
| Publisher loop | **Done (PR2)** — discover, stability, copy-claim, CSV/JSONL/JSON-array |
| Subscriber execute | **Done (PR3)** — add/modify/instance, query-back, CSV/JSON encode, roll |
| Image pipeline | **Done (PR4)** — budgets, resize, JPEG/PNG encode, publisher format=image |
| Hardening / integration tests | **Done (PR5)** — temp-dir pipeline + mock XmlCommandProcessor |
| Post-process hook | **Done (PR5)** — `sub.postProcess` token list (no shell) |
| Designer packages | **Stubs (PR5)** — manual setup + sample GCVs under `package/` |
| Deploy jar | **Shaded Jackson (PR5)** |
