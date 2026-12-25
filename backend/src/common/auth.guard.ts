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
import { TokenPayload, verifyJwt } from './security.utils';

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
  canActivate(context: ExecutionContext): boolean {
    const req = context.switchToHttp().getRequest();
    const header = String(req.headers.authorization || '');
    if (!header.startsWith('Bearer ')) {
      throw new UnauthorizedException('يلزم تسجيل الدخول للوصول إلى هذا المسار.');
    }
    const token = header.slice('Bearer '.length).trim();
    const payload = verifyJwt(token, 'access');
    if (!payload) {
      throw new UnauthorizedException('الجلسة منتهية أو غير صالحة.');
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
