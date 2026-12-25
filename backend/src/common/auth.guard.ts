// Copyright (c) 2026 SANAD | سَنَد Educational Platform. All rights reserved.
import {
  CanActivate,
  ExecutionContext,
  ForbiddenException,
  Injectable,
  SetMetadata,
  UnauthorizedException,
  createParamDecorator,
} from '@nestjs/common';
import { Reflector } from '@nestjs/core';
import { DatabaseService } from './database.service';
import { TokenPayload, isUuid, verifyJwt } from './security.utils';

export const ROLES_KEY = 'sanad_roles';
export const Roles = (...roles: TokenPayload['role'][]) => SetMetadata(ROLES_KEY, roles);

export const CurrentUser = createParamDecorator(
  (_data: unknown, ctx: ExecutionContext): TokenPayload => {
    const req = ctx.switchToHttp().getRequest();
    return req.user as TokenPayload;
  },
);

@Injectable()
export class JwtAuthGuard implements CanActivate {
  constructor(private readonly db: DatabaseService) {}

  async canActivate(context: ExecutionContext): Promise<boolean> {
    const req = context.switchToHttp().getRequest();
    const header = String(req.headers.authorization || '');
    if (!header.startsWith('Bearer ')) {
      throw new UnauthorizedException('يلزم تسجيل الدخول للوصول إلى هذا المسار.');
    }
    const token = header.slice('Bearer '.length).trim();
    const payload = verifyJwt(token, 'access');
    if (!payload || !isUuid(payload.sub)) {
      throw new UnauthorizedException('الجلسة منتهية أو غير صالحة.');
    }

    // Verify user is still active in PostgreSQL so suspended/deleted accounts lose access immediately.
    const userRes = await this.db.query<{ status: string; role: TokenPayload['role'] }>(
      `SELECT status, role FROM users WHERE id = $1 LIMIT 1`,
      [payload.sub],
    );
    const user = userRes.rows[0];
    if (!user || user.status !== 'active') {
      throw new UnauthorizedException('تم إيقاف هذا الحساب أو حذفه.');
    }

    // Always trust the current DB role, never a stale claim inside the JWT.
    payload.role = user.role;

    // For device-bound student tokens, verify the device has not been revoked.
    if (payload.deviceId) {
      if (!isUuid(payload.deviceId)) {
        throw new UnauthorizedException('معرّف الجهاز غير صالح.');
      }
      const devRes = await this.db.query<{ revoked_at: string | null }>(
        `SELECT revoked_at FROM devices WHERE id = $1 AND user_id = $2 LIMIT 1`,
        [payload.deviceId, payload.sub],
      );
      if (!devRes.rows[0] || devRes.rows[0].revoked_at) {
        throw new UnauthorizedException('تم إلغاء تفعيل هذا الجهاز من الإدارة.');
      }
    }

    req.user = payload;
    return true;
  }
}

@Injectable()
export class RolesGuard implements CanActivate {
  constructor(private readonly reflector: Reflector) {}

  canActivate(context: ExecutionContext): boolean {
    const requiredRoles = this.reflector.getAllAndOverride<TokenPayload['role'][]>(ROLES_KEY, [
      context.getHandler(),
      context.getClass(),
    ]);
    if (!requiredRoles || requiredRoles.length === 0) return true;
    const req = context.switchToHttp().getRequest();
    const user = req.user as TokenPayload | undefined;
    if (!user || !requiredRoles.includes(user.role)) {
      throw new ForbiddenException('ليس لديك صلاحية تنفيذ هذا الإجراء.');
    }
    return true;
  }
}
