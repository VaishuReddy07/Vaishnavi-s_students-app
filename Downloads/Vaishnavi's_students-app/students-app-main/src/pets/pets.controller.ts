import { Controller, Get, Post, Body, Patch, Param, Delete, UseGuards, UseInterceptors, UsePipes, UseFilters } from '@nestjs/common';
import { PetsService } from './pets.service';
import { CreatePetDto } from './dto/create-pet.dto';
import { UpdatePetDto } from './dto/update-pet.dto';
import { StaffGuard } from './guards/staff.guard';
import { AgeValidationPipe } from './pipes/age-validation.pipe';
import { SpeciesTransformPipe } from './pipes/species-transform.pipe';
import { TimingInterceptor } from './interceptors/timing.interceptor';
import { PetNotFoundFilter } from './filters/pet-not-found.filter';
import { UppercasePipe } from './pipes/uppercase.pipe';
@Controller('pets')
@UseInterceptors(TimingInterceptor)
export class PetsController {
  constructor(private readonly petsService: PetsService) { }

  @Get()
  findAll() {
    return this.petsService.findAll();
  }


  @Get('uppercase/:name')
  getName(
    @Param('name', UppercasePipe) name: string,
  ) {
    return {
      name,
    };
  }

  @Get(':id')
  @UseFilters(PetNotFoundFilter)
  findOne(@Param('id') id: string) {
    return this.petsService.findOne(+id);
  }

  @Post()
  @UseGuards(StaffGuard)
  @UsePipes(SpeciesTransformPipe, AgeValidationPipe)
  create(@Body() createPetDto: CreatePetDto) {
    return this.petsService.create(createPetDto);
  }

  @Patch(':id')
  @UseGuards(StaffGuard)
  @UseFilters(PetNotFoundFilter)
  @UsePipes(SpeciesTransformPipe, AgeValidationPipe)
  update(@Param('id') id: string, @Body() updatePetDto: UpdatePetDto) {
    return this.petsService.update(+id, updatePetDto);
  }

  @Delete(':id')
  @UseGuards(StaffGuard)
  @UseFilters(PetNotFoundFilter)
  remove(@Param('id') id: string) {
    return this.petsService.remove(+id);
  }
}
