import { serve } from '@hono/node-server';
import { createApp } from './app.js';
import { S3BlobPresigner } from './blob/blobService.js';
import { loadConfig } from './config/env.js';
import { createLogger } from './config/logger.js';
import { PostgresServerStore } from './db/postgresStore.js';

const config = loadConfig();
const logger = createLogger(config.LOG_LEVEL);

if (!config.DATABASE_URL) {
  throw new Error('DATABASE_URL is required to start lirih-server');
}
if (!config.S3_ENDPOINT || !config.S3_ACCESS_KEY || !config.S3_SECRET_KEY) {
  throw new Error('S3_ENDPOINT, S3_ACCESS_KEY, and S3_SECRET_KEY are required');
}

const store = new PostgresServerStore(config.DATABASE_URL);
const blobPresigner = new S3BlobPresigner({
  endpoint: config.S3_ENDPOINT,
  region: config.S3_REGION,
  bucket: config.S3_BUCKET,
  accessKeyId: config.S3_ACCESS_KEY,
  secretAccessKey: config.S3_SECRET_KEY,
});

const app = createApp({ config, store, blobPresigner, logger });

serve({ fetch: app.fetch, port: config.PORT }, (info) => {
  logger.info({ event: 'server_started', port: info.port, minV: config.MIN_V });
});
