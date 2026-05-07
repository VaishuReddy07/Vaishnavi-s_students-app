import { Injectable, NestMiddleware } from '@nestjs/common';
import { Request, Response, NextFunction } from 'express';

@Injectable()
export class LoggerMiddleware implements NestMiddleware {
  use(req: Request, res: Response, next: NextFunction) {
    const time = new Date().toLocaleTimeString('en-US', { hour12: false });
    console.log(`[PetsAPI] ${req.method} ${req.url} at ${time}`);
    next();
  }
}
