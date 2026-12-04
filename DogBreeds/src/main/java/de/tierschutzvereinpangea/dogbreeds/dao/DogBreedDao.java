package de.tierschutzvereinpangea.dogbreeds.dao;

import de.tierschutzvereinpangea.dogbreeds.DogBreed;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;

/** Access to the stored breed index and image files. */
public interface DogBreedDao {
    Map<String, DogBreed> findAll();

    DogBreed findByName(String name);

    long imageSize(Path path) throws IOException;

    byte[] readImage(Path path) throws IOException;
}
