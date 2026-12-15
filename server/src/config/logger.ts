import pino, { type DestinationStream, type Logger } from 'pino';

/**
 * Structured Pino logger with strict privacy redaction (I-14, I-15).
 *
 * Request bodies, Authorization headers, tokens, secrets, and raw IDs are
 * NEVER logged.
 */
export function createLogger(level: string = 'info', destination?: DestinationStream): Logger {
  const options: pino.LoggerOptions = {
    level,
    base: { service: 'lirih-server' },
    redact: {
      paths: [
        'req.headers.authorization',
        'req.headers.cookie',
        'req.body',
        'body',
        'token',
        'jwt',
        'secret',
        'password',
        'sig',
        'nonce',
        'blob',
        'vaultId',
        'deviceId',
      ],
      censor: '[REDACTED]',
    },
  };
  return destination ? pino(options, destination) : pino(options);
}
