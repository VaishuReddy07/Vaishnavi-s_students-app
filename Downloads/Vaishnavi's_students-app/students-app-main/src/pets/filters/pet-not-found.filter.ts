import { ExceptionFilter, Catch, ArgumentsHost, NotFoundException } from '@nestjs/common';
import { Request, Response } from 'express';

@Catch(NotFoundException)
export class PetNotFoundFilter implements ExceptionFilter {
  catch(exception: NotFoundException, host: ArgumentsHost) {
    const ctx = host.switchToHttp();
    const response = ctx.getResponse<Response>();
    const request = ctx.getRequest<Request>();

    if (exception.message === 'Pet not found') {
      response.status(404).json({
        error: 'Pet Not Found',
        timestamp: new Date().toISOString(),
        path: request.url,
      });
    } else {
      response.status(404).json(exception.getResponse());
    }
  }
}
