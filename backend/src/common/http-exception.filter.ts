// Copyright (c) 2026 SANAD | سَنَد Educational Platform. All rights reserved.
import { ArgumentsHost, Catch, ExceptionFilter, HttpException, HttpStatus } from '@nestjs/common';
import { Request, Response } from 'express';

/**
 * Standardized JSON error envelope across all /v1/* endpoints.
 * Logs concise server-side diagnostics without leaking tokens, passwords, or stack traces to clients.
 */
@Catch()
export class AllExceptionsFilter implements ExceptionFilter {
  catch(exception: unknown, host: ArgumentsHost) {
    const ctx = host.switchToHttp();
    const res = ctx.getResponse<Response>();
    const req = ctx.getRequest<Request>();

    let status = HttpStatus.INTERNAL_SERVER_ERROR;
    let message: string | string[] = 'حدث خطأ غير متوقع في الخادم. يرجى المحاولة لاحقًا.';

    if (exception instanceof HttpException) {
      status = exception.getStatus();
      const body = exception.getResponse();
      if (typeof body === 'string') {
        message = body;
      } else if (body && typeof body === 'object' && 'message' in body) {
        message = (body as { message: string | string[] }).message;
      }
    } else if (exception instanceof Error) {
      // Never leak raw DB/internal errors to external callers
      console.error(
        `[SANAD][HTTP ${status}] ${req.method} ${req.url} -> ${exception.name}: ${exception.message}`,
      );
    }

    res.status(status).json({
      ok: false,
      statusCode: status,
      message,
      timestamp: new Date().toISOString(),
      path: req.url,
    });
  }
}
