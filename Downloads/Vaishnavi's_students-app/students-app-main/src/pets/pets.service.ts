import { Injectable, NotFoundException } from '@nestjs/common';
import { InjectRepository } from '@nestjs/typeorm';
import { Repository } from 'typeorm';
import { Pet } from './entities/pet.entity';
import { CreatePetDto } from './dto/create-pet.dto';
import { UpdatePetDto } from './dto/update-pet.dto';

@Injectable()
export class PetsService {
  constructor(
    @InjectRepository(Pet)
    private petRepository: Repository<Pet>,
  ) {}

  async findAll(): Promise<Pet[]> {
    return this.petRepository.find();
  }

  async findOne(id: number): Promise<Pet> {
    const pet = await this.petRepository.findOne({ where: { id } });
    if (!pet) {
      throw new NotFoundException('Pet not found');
    }
    return pet;
  }

  async create(createPetDto: CreatePetDto): Promise<Pet> {
    const newPet = this.petRepository.create(createPetDto);
    return this.petRepository.save(newPet);
  }

  async update(id: number, updatePetDto: UpdatePetDto): Promise<Pet> {
    const existingPet = await this.petRepository.preload({
      id: +id,
      ...updatePetDto,
    });
    
    if (!existingPet) {
      throw new NotFoundException('Pet not found');
    }
    return this.petRepository.save(existingPet);
  }

  async remove(id: number): Promise<Pet> {
    const petToRemove = await this.findOne(id);
    return this.petRepository.remove(petToRemove);
  }
}
