package de.tierschutzvereinpangea.dogbreeds;

import java.io.Serial;
import java.io.Serializable;
import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/** A breed and the paths to its original images and thumbnails. */
public final class DogBreed implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final String name;
    private final String[] imagePaths;
    private final String[] thumbnailPaths;

    public DogBreed(String name, String[] imagePaths, String[] thumbnailPaths) {
        this.name = Objects.requireNonNull(name, "name");
        this.imagePaths = Objects.requireNonNull(imagePaths, "imagePaths").clone();
        this.thumbnailPaths = Objects.requireNonNull(thumbnailPaths, "thumbnailPaths").clone();
    }

    public String getName() {
        return name;
    }

    public String[] getImagePaths() {
        return imagePaths.clone();
    }

    public String[] getThumbnailPaths() {
        return thumbnailPaths.clone();
    }

    /** Returns a randomly selected original image path, or null for an empty breed. */
    public String getPrimary() {
        if (imagePaths.length == 0) {
            return null;
        }
        return imagePaths[ThreadLocalRandom.current().nextInt(imagePaths.length)];
    }

    public String[] getSortedThumbnails() {
        String[] sorted = thumbnailPaths.clone();
        Arrays.sort(sorted);
        return sorted;
    }
}
