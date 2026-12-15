import { GetObjectCommand, PutObjectCommand, S3Client } from '@aws-sdk/client-s3';
import { getSignedUrl } from '@aws-sdk/s3-request-presigner';

export interface BlobPresigner {
  presignUpload(vaultId: string, blobId: string, bucketBytes: number): Promise<string>;
  presignDownload(vaultId: string, blobId: string): Promise<string>;
}

/** S3-compatible presigned URL generator (MinIO self-host / R2 / S3 hosted). */
export class S3BlobPresigner implements BlobPresigner {
  private readonly client: S3Client;
  private readonly bucket: string;

  public constructor(params: {
    endpoint: string;
    region: string;
    bucket: string;
    accessKeyId: string;
    secretAccessKey: string;
  }) {
    this.bucket = params.bucket;
    this.client = new S3Client({
      endpoint: params.endpoint,
      region: params.region,
      forcePathStyle: true,
      credentials: {
        accessKeyId: params.accessKeyId,
        secretAccessKey: params.secretAccessKey,
      },
    });
  }

  private objectKey(vaultId: string, blobId: string): string {
    return `${vaultId}/${blobId}`;
  }

  public async presignUpload(
    vaultId: string,
    blobId: string,
    bucketBytes: number,
  ): Promise<string> {
    const cmd = new PutObjectCommand({
      Bucket: this.bucket,
      Key: this.objectKey(vaultId, blobId),
      ContentLength: bucketBytes,
      ContentType: 'application/octet-stream',
    });
    return getSignedUrl(this.client, cmd, { expiresIn: 300 });
  }

  public async presignDownload(vaultId: string, blobId: string): Promise<string> {
    const cmd = new GetObjectCommand({
      Bucket: this.bucket,
      Key: this.objectKey(vaultId, blobId),
    });
    return getSignedUrl(this.client, cmd, { expiresIn: 300 });
  }
}
