# Vendored: inf512-v1 reference library

Upstream repository: `InfinitumCorp/infinitum-crypto`, branch `feat/inf512-v1`
Upstream commit SHA: `6d7b7751354059ee594cf3635e9cdf07780da371`

Vendored files (byte-identical to upstream except for the `package` line, which
was changed to place them in this repo's module tree, and nothing else):

| Upstream | Here |
|---|---|
| `android/src/main/kotlin/com/infinitum/crypto/Inf5.kt` | `libs/throne-core/src/main/kotlin/com/infinitum/throne/core/crypto/Inf5.kt` |
| `android/src/main/kotlin/com/infinitum/crypto/Xts.kt` | `libs/throne-core/src/main/kotlin/com/infinitum/throne/core/crypto/Xts.kt` |
| `vectors/inf512-v1.json` | `third_party/inf512-v1/vectors/inf512-v1.json` |

The shared vectors are the contract. Envelope bytes are frozen; never edit
`vectors/inf512-v1.json` by hand. Regenerate only from the upstream scripts.
