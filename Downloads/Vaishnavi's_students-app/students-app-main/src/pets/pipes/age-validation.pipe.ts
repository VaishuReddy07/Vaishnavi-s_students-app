import { PipeTransform, Injectable, BadRequestException } from '@nestjs/common';

@Injectable()
export class AgeValidationPipe implements PipeTransform {
  transform(value: any) {
    if (!value || value.age === undefined) {
      return value;
    }

    const age = Number(value.age);
    if (isNaN(age) || age < 0 || age > 30) {
      throw new BadRequestException('Age must be a number between 0 and 30');
    }

    return { ...value, age };
  }
}
