# lirih_core

Pure Kotlin Multiplatform module (`commonMain`, zero UI/Compose/Android imports) implementing the Lirih protocol: op encoding, signatures, device log verification, key hierarchy, and sync logic. Built on libsodium (I-3, ADR-0009). Every change must pass the frozen golden vectors in `spec/test-vectors/`.
