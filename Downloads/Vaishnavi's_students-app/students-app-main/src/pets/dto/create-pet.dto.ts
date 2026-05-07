import { MinLength, IsString, IsNumber } from 'class-validator';

export class CreatePetDto {
  @IsString()
  @MinLength(2)
  name: string;

  @IsString()
  species: string;

  @IsNumber()
  age: number;
}
