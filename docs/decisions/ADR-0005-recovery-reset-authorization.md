# ADR-0005: Recovery Reset Authorization via Derived Ed25519 Key

- **Status:** Accepted
- **Date:** 2026-12-15
- **Deciders:** Ghani (`fk0u`)
- **Invariants touched:** I-2, I-3, I-6, I-9

## Context

When a user loses every trusted device and recovers their vault using the 24-word Recovery Key, the server must accept a new device log reset for that vault. However, the server never possesses the Recovery Key and cannot decrypt the recovery blob to verify ownership.

## Decision

1. At vault creation (and whenever the Recovery Key is rotated), deterministically derive an Ed25519 **Recovery Signing Keypair** from the 256-bit Recovery Key using a domain-separated KDF label (e.g. `"lirih/v1/recovery-sign-key"`).
2. Register the **Recovery Signing Public Key** on the server (and in the genesis/recovery device log entry).
3. A full-loss recovery reset request **MUST** be signed by the Recovery Signing Private Key. The server verifies this Ed25519 signature before allowing the new device to append the recovery entry and reset active membership.

## Consequences

- The server can authenticate a full-loss recovery request without ever learning the Recovery Key or Vault Key.
- Prevents unauthorized vault hijacking or log resets by an attacker who only knows the `vault_id`.
- Exact key derivation and reset transcript format will be specified and vector-tested in Phase 1.
