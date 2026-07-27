# GenFile 2 Configuration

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

## Image publisher (implemented PR4)

Set `pub.format=image`. Default sensitive attrs: `content,contentBase64,imageBytes`.

| Parameter | Default | Description |
|-----------|---------|-------------|
| `image.maxInputBytes` | `20000000` | Reject larger files (0 = off) |
| `image.maxPixels` | `40000000` | Reject larger decoded dimensions (0 = off) |
| `image.resizeMode` | `MAX_EDGE` | `NONE` \| `MAX_EDGE` \| `BOX` |
| `image.maxEdge` | `96` | Longest edge for `MAX_EDGE` |
| `image.width` / `image.height` | `96` | Target for `BOX` (may distort) |
| `image.outputFormat` | `jpeg` | `jpeg` \| `png` \| `keep` |
| `image.maxOutputBytes` | `100000` | Encode budget; JPEG quality ladder (0 = off) |
| `image.jpegQuality` | `0.85` | Initial JPEG quality (0.05–1.0) |
| `image.failOnDecodeError` | `true` | Fail claim on decode errors |

### Standard image fields

`content` (binary), `contentBase64`, `mediaType`, `width`, `height`, `sourceWidth`, `sourceHeight`, `sourceFormat`, `outputFormat`, `fileName`, `fileSize`

Schema aliases: `imageBytes`→base64, `imageWidth`/`imageHeight`, `srcWidth`/`srcHeight`, `srcFormat`, `imageFormat`.

## Subscriber (implemented PR3)

| Parameter | Default | Description |
|-----------|---------|-------------|
| `sub.workDir` | `/var/tmp/genfile2/sub-work` | Open/write location |
| `sub.destDir` | `/var/tmp/genfile2/out` | Final location after close |
| `sub.localCopyDir` | _(empty)_ | Optional second copy of closed files |
| `sub.fileNamePattern` | `out-${timestamp}.csv` | `${timestamp}`, `${uuid}`, `${field.x}` |
| `sub.encoding` | `UTF-8` | Output charset |
| `sub.roll.maxRecords` | `100` | Close after N records (0 = off) |
| `sub.roll.maxAgeSeconds` | `0` | Close by age (0 = off) |
| `sub.roll.idleSeconds` | `0` | Close after idle (0 = off) |
| `sub.postProcess` | _(empty)_ | Optional command after close to dest: whitespace-separated tokens (no shell). Placeholders `${filePath}`, `${fileName}` |
| `sub.postProcessTimeoutSeconds` | `60` | Kill post-process if it exceeds this duration |
| `csv.writeHeader` | `true` | Write header row on new CSV files |

## Edge cases (ops)

| Situation | Behavior |
|-----------|----------|
| Empty CSV (header only) | Archived/deleted as success; no XDS commands |
| Malformed JSON / decode failure | Source moved to quarantine + `.error.txt`; work copy retained |
| Missing source directory after start | Poll returns empty (no fatal) |
| Engine ERROR / FATAL on record | After retries, file quarantined |
| Archive name collision | Unique suffix `.1`, `.2`, … |
| Image on headless JVM | Prefer `-Djava.awt.headless=true` on remote loader |
