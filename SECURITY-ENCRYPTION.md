# Security: encryption at rest in THRONE][OS (inf512-v1)

**There is no "AES-512".** inf512-v1 means *512-bit key material*: a 512-bit master key,
AES-256-GCM, AES-256-XTS (which consumes a 512-bit key as two 256-bit halves), HKDF-SHA-512,
HMAC-SHA-512 and SHA-512. The reference implementation is vendored unmodified from
`InfinitumCorp/infinitum-crypto` (see `third_party/UPSTREAM.md` for the upstream commit);
the frozen envelope is `"INF5" | v=1 | alg | kdf=1 | flags=0 | salt(32) | nonce(12) | ct | tag(16)`
for GCM. The shared known-answer vectors live at `third_party/inf512-v1/vectors/inf512-v1.json`
and are enforced by unit tests in `libs/throne-core`.

## What is covered

| Data | Where | Scheme |
|---|---|---|
| Notebook (contacts, notes, saved ciphers) — `apps/throne-vault-notes` | `filesDir/notebook.bin` | inf512-v1 AES-256-GCM (`Inf5.sealGcm`), master from `Inf512RecordStore`, info binds product/purpose/record id |
| Eidetic enrollment subjects + receipts — `apps/eidetic-cam` | `noBackupFilesDir/eidetic/{subjects,receipts}/*.bin` | inf512-v1 AES-256-GCM, per-record id in the info string |
| HRVST silo meta, packet records and JPEG blobs — `apps/hrvst-cam` | `noBackupFilesDir/hrvst/**` | inf512-v1 AES-256-GCM, per-record id (and `blob:<id>`) in the info string |
| Identity private key (X25519, when not in keystore) — `apps/throne-vault-notes` | `identity.bin` (`TVID`/`S` branch) | AndroidKeyStore AES-256-GCM via `VaultSealer` (pre-inf512 path, still encrypted; migration to inf512 not required since the wrapping key never leaves the keystore) |

Code map:

- `libs/throne-core/src/main/kotlin/com/infinitum/throne/core/crypto/Inf5.kt`,
  `Xts.kt` — vendored reference primitives (GCM path exercised; XTS available for
  future volume/file use, covered by vectors).
- `libs/throne-core/src/main/kotlin/com/infinitum/throne/core/crypto/Inf512Store.kt` —
  `Inf512RecordStore`: wraps the 64-byte device master with the platform keystore key,
  seals records with `Inf5.sealGcm`, exposes `migrate`/`isMigrated`.
- `libs/throne-core/src/main/kotlin/com/infinitum/throne/core/crypto/SecretKeyWrap.kt` —
  adapter that uses the existing AndroidKeyStore AES keys (through `VaultSealer`) as the
  wrapping key for the 64-byte master.
- Tests: `libs/throne-core/src/test/kotlin/com/infinitum/throne/core/Inf512Test.kt`
  (known-answer vectors, tamper, wrong-key, wrong-info, XTS minimum length) and
  `Inf512IntegrationTest.kt` (round-trip through the real codec -> seal -> open call shapes).

## Master key handling

- One 64-byte master per app is generated with a cryptographically secure random generator
  (`Inf5.randomMaster()`), wrapped by that app's existing AndroidKeyStore AES key
  (`throne_vault_aes` / `eidetic_cam_aes` / `hrvst_cam_aes`) and stored under
  `<app files>/inf512/inf512.master`. The wrap AAD
  (`THRONE][OS inf512 master wrap v1`) prevents replaying a wrapped master across purposes.
- Subkeys come from HKDF-SHA-512 with a fresh 32-byte salt per envelope, so every record has
  its own AES-256-GCM subkey.
- The info string is `infoString("throne-os", "<purpose>", "<record-id>")`; each sealed record
  binds its own id, so envelopes cannot be silently swapped between records or purposes.
- Rotation: re-wrap `inf512.master` under a new keystore key (the file format length-parses the
  wrapped blob, so replacing it atomically is sufficient). Re-sealing all records under a new
  master is a deliberate operation performed by writing new envelopes; nothing depends on the old
  bytes afterwards.

## Migration

On read, stores check the INF5 header (`Inf512RecordStore.isMigrated`). Legacy envelopes
(sealed under the older keystore-GCM scheme via `VaultSealer`/`KeystoreAes`) open through the
legacy path and are rewritten as inf512 envelopes on the next save or immediately after a
successful legacy read (notebook). Records already carrying an INF5 header are opened directly.
Only data known to be legacy goes through migration — the header check can misclassify plaintext
that happens to begin with a valid INF5 magic, so arbitrary user text is never passed to `migrate`.

## What is deliberately NOT covered

- Transport/TLS and network traffic — out of scope here.
- Nether's password vault (`app.infinitum.nether`, `libs/nether-core`) keeps its own
  Argon2id-based vault format; it was not converted to inf512 in this change because its
  envelope is already authenticated and password-derived (its threat model differs: no
  device keystore involvement by design).
- Searchable/indexed fields: record ids, filenames and file sizes remain readable metadata.
- Derived login hashes and third-party library internals.
- Data inside a compromised running process, and key material while unwrapped in memory.
- XTS mode is vendored and vector-tested but not yet used by any store: there is no raw
  block-device volume or full local database in this repo today. AndroidKeystore-backed
  envelopes cover the current storage surfaces.
- Not FIPS validated. Browser/Worker builds do not exist for this repo, so the WebCrypto
  GCM-only variant does not apply here.

## Honest limits

- Random 96-bit GCM nonces are safe up to ~2^32 messages per subkey; fresh salts give each
  envelope its own subkey, which keeps this far below the bound for these apps' write rates.
- Per-envelope MAC does not stop an attacker who can replace a whole envelope with an older
  valid one (rollback); bind externally if that matters.
