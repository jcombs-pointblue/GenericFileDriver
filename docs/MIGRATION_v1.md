# Migrating from Generic File Driver v1 to GenFile 2

## Not a jar swap

v2 uses a **new** shim class and driver id:

| | v1 | v2 |
|--|----|----|
| Class | `info.vancauwenberge.filedriver.shim.driver.GenericFileDriverShim` | `com.pointblue.idm.genfile.GenFileDriverShim` |
| Driver id | `SVCGENFILE` | `GENFILE2` |
| Packages | `SVCGENFILEB` / `SVCGENFILES` | `GENFILE2B` / `GENFILE2S` (stubs + samples in `package/`; manual setup for 2.0.0) |

Create a **new** driver instance for cutover; run in parallel if needed.

## Removed capabilities

- XLS (HSSF) read/write  
- Flat XML read/write and in-shim XSLT  
- Free-form strategy class names in GCVs  
- Move-first publisher (replaced by copy → process → archive)

## Rough GCV mapping

| v1 | v2 (planned) |
|----|----------------|
| `schema` | `schema` |
| `objectClass` | `objectClass` |
| `pub_fileReader` class | `pub.format` = `csv` / `jsonl` / `image` |
| `sub_FileWriteStrategy` class | `sub.format` = `csv` / `jsonl` |
| `regExp-sourceFolder` | `pub.sourceDir` |
| `regExp-regExp` | `pub.filePattern` |
| `pub_workDir` | `pub.workDir` + `pub.archiveDir` / `pub.quarantineDir` |
| `association-field-script` | `association-template` (template tokens; ECMA not in 2.0.0) |
| post-process / local copy | `sub.postProcess`, `sub.localCopyDir` |

## Claim semantics

v1: move source into work dir immediately.  
v2: **copy** to work; only archive/delete source after successful processing.

Update operational runbooks (monitoring work vs archive vs quarantine folders).
