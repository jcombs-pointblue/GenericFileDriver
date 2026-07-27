# Generic File Driver 2 (GenFile 2)

Reimagined NetIQ Identity Manager file driver: **CSV**, **JSON**, and **images** as first-class peers, with a safe **copy-claim** publisher.

| | |
|--|--|
| **Branch** | `release/2.x` |
| **Version** | `2.0.0-SNAPSHOT` (skeleton) |
| **Shim class** | `com.pointblue.idm.genfile.GenFileDriverShim` |
| **JDK** | **11 only** (`--release 11`) for eDirectory / remote loader compatibility |
| **1.x line** | Branch `master` — upstream-compatible Java 11 port of v1.2 |

> **PR2 complete:** publisher core (discover → stability → copy-claim → CSV/JSONL → archive/quarantine).
> Subscriber execute and image pipeline still planned (PR3/PR4).

## Why v2

- Full reimplementation (not a bugfix layer on v1)
- Drop outdated formats (XLS, flat XML)
- Copy → process → archive/quarantine (never move-first)
- Allowlisted formats (no `Class.forName` strategies from config)
- Typed records (text + binary fields)
- Image pipeline with size budgets (PR4)

## Provenance

Inspired by [scauwe/Generic-File-Driver-for-IDM](https://github.com/scauwe/Generic-File-Driver-for-IDM) (MPL-2.0). See [NOTICE](NOTICE) and [LICENSE](LICENSE).

## Docs

- [Architecture](docs/ARCHITECTURE.md)
- [Configuration draft](docs/CONFIG.md)
- [Migration from v1](docs/MIGRATION_v1.md)

## Build

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 11)   # macOS example
# lib/provided/ must contain DirXML API jars (gitignored)
mvn clean package
# target/genfile-driver-2.0.0-SNAPSHOT.jar
```

## Roadmap

| PR | Scope |
|----|--------|
| **1** | Skeleton |
| **2** | Publisher core (**done**) |
| **3** | Subscriber: execute, query-back, encode, roll |
| **4** | Image pipeline |
| **5** | Hardening, Designer packages, 2.0.0 release |

## 1.x vs 2.x

| | 1.x (`master`) | 2.x (`release/2.x`) |
|--|----------------|---------------------|
| Code | Upstream 1.2 + Java 11 patches | New package / reimplementation |
| Formats | v1 set (CSV/XML/XLS/image/raw) | CSV, JSON, image |
| Behavior | Upstream-compatible | New claim model and config |
