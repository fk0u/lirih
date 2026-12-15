import { describe, expect, it } from 'vitest';
import { PROTOCOL_MIN_V, SERVER_NAME } from '../../src/index.js';

describe('server foundation smoke test', () => {
  it('exports baseline server metadata', () => {
    expect(SERVER_NAME).toBe('lirih-server');
    expect(PROTOCOL_MIN_V).toBe(1);
  });
});
