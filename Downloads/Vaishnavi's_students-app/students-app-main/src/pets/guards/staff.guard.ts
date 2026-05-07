import { CanActivate, ExecutionContext, Injectable, UnauthorizedException } from '@nestjs/common';

@Injectable()
export class StaffGuard implements CanActivate {
  canActivate(context: ExecutionContext): boolean {
    const request = context.switchToHttp().getRequest();
    const isStaff = request.headers['x-staff'];

    if (isStaff !== 'true') {
      throw new UnauthorizedException('Staff access required');
    }

    return true;
  }
}
