import { z } from 'zod';

export const ServerConfigSchema = z.object({
  PORT: z.coerce.number().int().min(1).max(65535).default(8080),
  DATABASE_URL: z.string().min(1).optional(),
  JWT_SECRET: z.string().min(32),
  JWT_TTL_SECONDS: z.coerce.number().int().min(60).max(3600).default(900),
  MIN_V: z.coerce.number().int().min(1).default(1),
  PAIRING_RELAY_TTL_SECONDS: z.coerce.number().int().min(10).max(300).default(90),
  FREE_QUOTA_BYTES: z.coerce.number().int().min(0).default(1_073_741_824),
  MAX_DEVICES_FREE: z.coerce.number().int().min(1).default(3),
  LOG_IP_RETENTION_DAYS: z.coerce.number().int().min(1).max(30).default(7),
  S3_ENDPOINT: z.url().optional(),
  S3_REGION: z.string().default('us-east-1'),
  S3_BUCKET: z.string().default('lirih-blobs'),
  S3_ACCESS_KEY: z.string().optional(),
  S3_SECRET_KEY: z.string().optional(),
  LOG_LEVEL: z.enum(['fatal', 'error', 'warn', 'info', 'debug', 'silent']).default('info'),
});

export type ServerConfig = z.infer<typeof ServerConfigSchema>;

export function loadConfig(env: Record<string, string | undefined> = process.env): ServerConfig {
  return ServerConfigSchema.parse(env);
}
