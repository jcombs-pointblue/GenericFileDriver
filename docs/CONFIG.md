# GenFile 2 Configuration (draft)

Parameters are DirXML init parameters (Designer GCVs). Aliases only — not Java class names.

## Driver (shared)

| Parameter | Default | Description |
|-----------|---------|-------------|
| `objectClass` | `User` | Application class name on XDS events |
| `schema` | `cn,givenName,sn,mail` | Comma-separated field names |
| `association-template` | _(empty)_ | Template for association (e.g. `${cn}` or `${fileNameSansExt}`) — full engine in later PR |
| `source-dn-template` | _(empty)_ | Template for publisher src-dn |
| `pub.format` | `disabled` | `csv` \| `jsonl` \| `json-array` \| `image` \| `disabled` |
| `sub.format` | `disabled` | `csv` \| `jsonl` \| `json-array` \| `disabled` |

## Publisher (implemented PR2)

| Parameter | Default | Description |
|-----------|---------|-------------|
| `pub.sourceDir` | `/var/tmp/genfile2/in` | Drop folder |
| `pub.filePattern` | `*` | Glob (or regex if `pub.filePatternIsRegex=true`) |
| `pub.filePatternIsRegex` | `false` | Treat pattern as Java regex on file name |
| `pub.workDir` | `/var/tmp/genfile2/work` | Claim copies (`work/<timestamp>/file`) |
| `pub.archiveDir` | _(empty)_ | On success move source here; empty = **delete** source |
| `pub.quarantineDir` | `/var/tmp/genfile2/quarantine` | On failure move source here (+ `.error.txt`) |
| `pub.pollSeconds` | `10` | Poll interval |
| `pub.stabilityPolls` | `2` | Consecutive size+mtime matches before claim |
| `pub.stabilityIntervalMs` | `1000` | Min spacing hint for stability observations |
| `pub.command` | `add` | `add` \| `modify` \| `delete` \| `dynamic` \| `dynamic_input` |
| `pub.commandField` | | Field for `dynamic_input` delete detection |
| `pub.commandDeleteRegexp` | | Regex on command field → delete |
| `pub.heartbeatMinutes` | `0` | Heartbeat (0 = off) |
| `pub.metaData` | `fileName,recordNumber` | `fileName`, `filePath`, `fileSize`, `recordNumber`, `isLastRecord` |
| `pub.sensitiveAttributes` | | Comma list → `is-sensitive` on values |
| `pub.maxRetries` | `3` | RETRY attempts per record |
| `pub.retryBackoffMs` | `5000` | Backoff between RETRY attempts |
| `pub.encoding` | `UTF-8` | Text charset for CSV/JSONL |

### CSV

| Parameter | Default | Description |
|-----------|---------|-------------|
| `csv.separator` | `,` | Or `{tab}` |
| `csv.hasHeader` | `true` | First row is header |
| `csv.skipEmptyLines` | `true` | Skip blank lines |

### Image

| Parameter | Intent |
|-----------|--------|
| `image.maxInputBytes` | Reject larger inputs |
| `image.maxPixels` | Decode guard |
| `image.resizeMode` | `NONE` \| `MAX_EDGE` \| `BOX` |
| `image.maxEdge` / `image.width` / `image.height` | Resize targets |
| `image.outputFormat` | `jpeg` \| `png` \| `keep` |
| `image.maxOutputBytes` | Encode budget |

### Subscriber

| Parameter | Intent |
|-----------|--------|
| `sub.workDir` | Open files here |
| `sub.destDir` | Final location after close |
| `sub.localCopyDir` | Optional second copy |
| `sub.roll.maxRecords` | Roll after N records (0 = off) |
| `sub.roll.maxAgeSeconds` | Roll by age |
| `sub.roll.idleSeconds` | Roll after idle |
| `sub.fileNamePattern` | Output name pattern |
