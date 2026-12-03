package de.tierschutzvereinpangea.dogbreeds;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Serializable index of breeds by name. */
public final class DogBreedsWrapper implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final HashMap<String, DogBreed> breeds;

    public DogBreedsWrapper(Map<String, DogBreed> breeds) {
        this.breeds = new HashMap<>(Objects.requireNonNull(breeds, "breeds"));
    }

    public HashMap<String, DogBreed> getBreeds() {
        return new HashMap<>(breeds);
    }

    public DogBreed getBreed(String name) {
        return breeds.get(name);
    }
}
