package de.tierschutzvereinpangea.dogbreeds.service;

import de.tierschutzvereinpangea.dogbreeds.DogBreed;
import de.tierschutzvereinpangea.dogbreeds.dao.DogBreedDao;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** Validation and breed-selection logic shared by both server interfaces. */
public final class DogBreedsService {
    private static final long MAX_IMAGE_BYTES = 20L * 1024 * 1024;
    private final DogBreedDao dao;

    public DogBreedsService(DogBreedDao dao) {
        this.dao = Objects.requireNonNull(dao, "dao");
    }

    public List<String> listBreeds() {
        return dao.findAll().keySet().stream()
                .sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }

    public List<String> searchBreeds(String query) {
        if (query == null || query.isBlank()) throw new IllegalArgumentException("Suchbegriff fehlt");
        String needle = query.toLowerCase(Locale.ROOT);
        return listBreeds().stream()
                .filter(name -> name.toLowerCase(Locale.ROOT).contains(needle)).toList();
    }

    public DogBreed findBreed(String name) {
        if (name == null || name.isBlank()) return null;
        DogBreed exact = dao.findByName(name);
        if (exact != null) return exact;
        return dao.findAll().entrySet().stream()
                .filter(entry -> entry.getKey().equalsIgnoreCase(name))
                .map(Map.Entry::getValue).findFirst().orElse(null);
    }

    public ImageData readImage(String imagePath, String mediaType) throws IOException {
        Path path = Path.of(imagePath);
        if (dao.imageSize(path) > MAX_IMAGE_BYTES) {
            throw new ImageTooLargeException("Bild ist zu gross: " + imagePath);
        }
        byte[] bytes = dao.readImage(path);
        if (bytes.length > MAX_IMAGE_BYTES) {
            throw new ImageTooLargeException("Bild ist zu gross: " + imagePath);
        }
        return new ImageData(imagePath, mediaType, bytes);
    }

    public record ImageData(String path, String mediaType, byte[] bytes) { }

    public static final class ImageTooLargeException extends IOException {
        public ImageTooLargeException(String message) {
            super(message);
        }
    }
}
