# GENFILE2B — base package (stub)

**Status:** documentation stub for Designer package `GENFILE2B`.

## Shim

| Setting | Value |
|---------|--------|
| Class | `com.pointblue.idm.genfile.GenFileDriverShim` |
| Driver id | `GENFILE2` |
| Trace root | `GenFile2` |

## Required shared GCVs

| Parameter | Example |
|-----------|---------|
| `objectClass` | `User` |
| `schema` | `cn,givenName,sn,mail` |
| `association-template` | `${cn}` |
| `source-dn-template` | _(optional)_ |
| `pub.format` | `csv` \| `jsonl` \| `json-array` \| `image` \| `disabled` |
| `sub.format` | `csv` \| `jsonl` \| `json-array` \| `disabled` |

## Publisher folders (when `pub.format` ≠ disabled)

| Parameter | Example |
|-----------|---------|
| `pub.sourceDir` | `/var/opt/genfile2/in` |
| `pub.workDir` | `/var/opt/genfile2/work` |
| `pub.archiveDir` | `/var/opt/genfile2/archive` |
| `pub.quarantineDir` | `/var/opt/genfile2/quarantine` |
| `pub.filePattern` | `*.csv` |
| `pub.stabilityPolls` | `2` |
| `pub.command` | `add` |

## Subscriber folders (when `sub.format` ≠ disabled)

| Parameter | Example |
|-----------|---------|
| `sub.workDir` | `/var/opt/genfile2/sub-work` |
| `sub.destDir` | `/var/opt/genfile2/out` |
| `sub.fileNamePattern` | `out-${timestamp}.csv` |
| `sub.roll.maxRecords` | `100` |

Full table: [docs/CONFIG.md](../../docs/CONFIG.md).
