# Generic File Driver 2 (GenFile 2)

Reimagined NetIQ Identity Manager file driver: **CSV**, **JSON**, and **images** as first-class peers, with a safe **copy-claim** publisher.

| | |
|--|--|
| **Branch** | `release/2.x` |
| **Version** | `2.0.0-SNAPSHOT` |
| **Shim class** | `com.pointblue.idm.genfile.GenFileDriverShim` |
| **Driver id** | `GENFILE2` |
| **JDK** | **11 only** (`--release 11`) for eDirectory / remote loader compatibility |
| **1.x line** | Branch `master` — upstream-compatible Java 11 port of v1.2 |

## Why v2

- Full reimplementation (not a bug fix layer on v1)
- Drop outdated formats (XLS, flat XML)
- Copy → process → archive/quarantine (never move-first)
- Allowlisted formats (no `Class.forName` strategies from config)
- Typed records (text + binary fields)
- Image pipeline with size budgets
- Shaded Jackson in the deploy jar

## Provenance

Inspired by [scauwe/Generic-File-Driver-for-IDM](https://github.com/scauwe/Generic-File-Driver-for-IDM) (MPL-2.0). See [NOTICE](NOTICE) and [LICENSE](LICENSE).

## Docs

- [Architecture](docs/ARCHITECTURE.md)
- [Configuration](docs/CONFIG.md)
- [Migration from v1](docs/MIGRATION_v1.md)
- [Release notes 2.0.0](docs/RELEASE_NOTES_2.0.0.md)
- [Designer package stubs / manual setup](package/README.md)

## Build

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 11)   # macOS example
# lib/provided/ must contain DirXML API jars (gitignored)
mvn clean test package
# target/genfile-driver-2.0.0-SNAPSHOT.jar  (includes Jackson)
```

## Deploy (summary)

1. Copy the jar to the remote loader or eDirectory DirXML classes folder.
2. Create a **new** driver with class `com.pointblue.idm.genfile.GenFileDriverShim`.
3. Configure GCVs from [docs/CONFIG.md](docs/CONFIG.md) or [package/GENFILE2S/samples](package/GENFILE2S/samples).
4. For image processing on headless hosts, ensure the JVM has AWT headless mode if required (`-Djava.awt.headless=true`).

## Roadmap

| PR | Scope | Status |
|----|--------|--------|
| **1** | Skeleton | done |
| **2** | Publisher core | done |
| **3** | Subscriber core | done |
| **4** | Image pipeline | done |
| **5** | Hardening, package stubs, release prep | done (tag `v2.0.0` when ready) |

## 1.x vs 2.x

| | 1.x (`master`) | 2.x (`release/2.x`) |
|--|----------------|---------------------|
| Code | Upstream 1.2 + Java 11 patches | New package / reimplementation |
| Formats | v1 set (CSV/XML/XLS/image/raw) | CSV, JSON, image |
| Behavior | Upstream-compatible | New claim model and config |
