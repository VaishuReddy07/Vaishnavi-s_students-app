import { PipeTransform, Injectable, BadRequestException } from '@nestjs/common';

@Injectable()
export class SpeciesTransformPipe implements PipeTransform {
  transform(value: any) {
    if (!value || !value.species) {
      return value;
    }

    const species = String(value.species).toLowerCase();
    if (!['dog', 'cat', 'bird'].includes(species)) {
      throw new BadRequestException('Species must be "dog", "cat", or "bird"');
    }

    return { ...value, species };
  }
}
