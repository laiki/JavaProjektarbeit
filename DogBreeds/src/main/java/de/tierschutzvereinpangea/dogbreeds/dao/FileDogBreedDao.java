package de.tierschutzvereinpangea.dogbreeds.dao;

import de.tierschutzvereinpangea.dogbreeds.DatasetStore;
import de.tierschutzvereinpangea.dogbreeds.DogBreed;
import de.tierschutzvereinpangea.dogbreeds.DogBreedsWrapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/** File-backed DAO: images on disk and a serialized breed index. */
public final class FileDogBreedDao implements DogBreedDao {
    private final DogBreedsWrapper index;

    public FileDogBreedDao(Path dataDirectory) throws IOException {
        index = new DatasetStore(dataDirectory).load();
    }

    public DogBreedsWrapper getIndex() {
        return index;
    }

    @Override
    public Map<String, DogBreed> findAll() {
        return index.getBreeds();
    }

    @Override
    public DogBreed findByName(String name) {
        return index.getBreed(name);
    }

    @Override
    public long imageSize(Path path) throws IOException {
        return Files.size(path);
    }

    @Override
    public byte[] readImage(Path path) throws IOException {
        return Files.readAllBytes(path);
    }
}
