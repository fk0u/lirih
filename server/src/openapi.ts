/** OpenAPI 3.1 specification for `lirih-server` MVP endpoints (§10 Phase 3). */
export function buildOpenApiSpec(minV: number): Record<string, unknown> {
  return {
    openapi: '3.1.0',
    info: {
      title: 'Lirih Sync Server API',
      version: '0.1.0',
      description:
        'Untrusted end-to-end encrypted ciphertext mailbox, device log store, 90-second pairing relay, and presigned blob storage API.',
      license: { name: 'AGPL-3.0-only' },
    },
    'x-lirih-min-v': minV,
    paths: {
      '/healthz': { get: { summary: 'Health check', responses: { '200': { description: 'OK' } } } },
      '/openapi.json': {
        get: {
          summary: 'OpenAPI 3.1 document',
          responses: { '200': { description: 'JSON spec' } },
        },
      },
      '/v1/vaults': {
        post: { summary: 'Create a new vault with genesis device & device log entry' },
      },
      '/v1/auth/challenge': {
        post: { summary: 'Request a single-use Ed25519 authentication challenge' },
      },
      '/v1/auth/verify': {
        post: { summary: 'Verify signed challenge and issue short-lived device-scoped JWT' },
      },
      '/v1/vaults/{vaultId}/ops': {
        post: { summary: 'Append one signed, encrypted op (enforces seq = last + 1 and min_v)' },
        get: { summary: 'Fetch encrypted ops after per-device sequence watermarks' },
      },
      '/v1/vaults/{vaultId}/ops/batch': {
        post: { summary: 'Append an ordered batch of ops (e.g. WhatsApp import)' },
      },
      '/v1/vaults/{vaultId}/device-log': {
        get: { summary: 'Fetch hash-chained device log entries' },
        post: { summary: 'Append signed device log entry (strict idx = last + 1)' },
      },
      '/v1/vaults/{vaultId}/recovery-blob': {
        get: { summary: 'Fetch encrypted recovery blob' },
        put: { summary: 'Update encrypted recovery blob' },
      },
      '/v1/vaults/{vaultId}/delete': {
        post: { summary: 'Request 7-day cancellable vault deletion and revoke all tokens' },
      },
      '/v1/vaults/{vaultId}/delete/cancel': {
        post: { summary: 'Cancel pending vault deletion within 7-day window' },
      },
      '/v1/vaults/{vaultId}/blobs/presign-upload': {
        post: { summary: 'Reserve quota and issue presigned S3 upload URL' },
      },
      '/v1/vaults/{vaultId}/blobs/{blobId}/presign-download': {
        get: { summary: 'Issue presigned S3 download URL' },
      },
      '/v1/vaults/{vaultId}/events': {
        get: { summary: 'SSE stream of content-free new_op pings' },
      },
      '/v1/relay': { post: { summary: 'Create a 90-second single-use pairing relay channel' } },
      '/v1/relay/{relayId}/messages': {
        post: { summary: 'Post ciphertext message to pairing relay (max 5, single joiner)' },
        get: { summary: 'Poll ciphertext messages from pairing relay' },
      },
      '/v1/relay/{relayId}': { delete: { summary: 'Close and delete pairing relay channel' } },
    },
  };
}
