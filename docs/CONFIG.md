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

## Planned (not yet parsed in skeleton)

### Publisher

| Parameter | Intent |
|-----------|--------|
| `pub.sourceDir` | Drop folder |
| `pub.filePattern` | Glob or regex |
| `pub.workDir` | Claim/work copies |
| `pub.archiveDir` | Success archive (empty = delete source) |
| `pub.quarantineDir` | Failure quarantine |
| `pub.pollSeconds` | Poll interval |
| `pub.stabilityPolls` | Consecutive stable observations before claim |
| `pub.command` | `add` \| `modify` \| `delete` \| `dynamic` \| `dynamic_input` |
| `pub.heartbeatMinutes` | Heartbeat interval (0 = off) |
| `pub.metaData` | Metadata fields to attach |
| `pub.sensitiveAttributes` | Mark values is-sensitive |
| `pub.maxRetries` | RETRY attempts per record |

### CSV / JSON

| Parameter | Intent |
|-----------|--------|
| `csv.separator` | Field separator |
| `csv.hasHeader` | Header row |
| `csv.encoding` | Charset |
| `json.encoding` | Charset |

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
