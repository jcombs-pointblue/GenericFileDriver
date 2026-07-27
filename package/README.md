# Designer packages (GENFILE2*)

Full NetIQ Designer package binaries for GenFile 2 are **not shipped** in this repository for v2.0.0.
Use **manual driver configuration** (or import GCVs from the samples below) until `GENFILE2B` / `GENFILE2S` package jars are published.

| Package id (planned) | Role |
|----------------------|------|
| `GENFILE2B` | Base driver config (shim class, shared GCVs) |
| `GENFILE2S` | Sample policies / prompt sets for CSV and image drops |

## Manual driver setup (v2.0.0)

1. Deploy the shaded jar to the remote loader or eDirectory DirXML classes folder:
   - Artifact: `target/genfile-driver-2.0.0.jar` (includes Jackson)
2. Create a **new** driver (do not jar-swap v1):
   - **Java class name:** `com.pointblue.idm.genfile.GenFileDriverShim`
   - **Driver id:** `GENFILE2`
3. Set GCVs using [docs/CONFIG.md](../docs/CONFIG.md) or the samples under this directory.
4. Import or create empty/minimal policies as needed for your vault filter.

See:

- [GENFILE2B/README.md](GENFILE2B/README.md) — base parameter checklist  
- [GENFILE2S/samples/](GENFILE2S/samples/) — operational sample parameter sets  

## Why stubs only

Designer package format is product-specific and version-coupled. Shipping hand-maintained XML/GCV samples avoids broken package binaries and keeps the shim release independent of Designer package tooling.
