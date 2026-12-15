import type { ContentfulStatusCode } from 'hono/utils/http-status';

/**
 * RFC 9457 Problem Details error class (§9).
 *
 * Messages MUST NEVER include note content, keys, tokens, or real vault/device
 * IDs (I-14, I-15).
 */
export class HttpProblemError extends Error {
  public readonly status: ContentfulStatusCode;
  public readonly type: string;
  public readonly title: string;
  public readonly detail: string;

  public constructor(status: ContentfulStatusCode, code: string, title: string, detail: string) {
    super(detail);
    this.name = 'HttpProblemError';
    this.status = status;
    this.type = `urn:lirih:problem:${code}`;
    this.title = title;
    this.detail = detail;
  }

  public toProblemJson(): {
    type: string;
    title: string;
    status: number;
    detail: string;
  } {
    return {
      type: this.type,
      title: this.title,
      status: this.status,
      detail: this.detail,
    };
  }
}
