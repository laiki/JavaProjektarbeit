package de.tierschutzvereinpangea.dogbreeds.protocol;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/** One response per ObjectStream request; unused result fields are empty or null. */
public record DogBreedsResponse(boolean ok, List<String> breeds, List<String> paths,
                                DogBreedsImage image, String error) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public DogBreedsResponse {
        breeds = breeds == null ? List.of() : List.copyOf(breeds);
        paths = paths == null ? List.of() : List.copyOf(paths);
    }

    public static DogBreedsResponse breeds(List<String> values) {
        return new DogBreedsResponse(true, values, null, null, null);
    }

    public static DogBreedsResponse paths(List<String> values) {
        return new DogBreedsResponse(true, null, values, null, null);
    }

    public static DogBreedsResponse image(DogBreedsImage value) {
        return new DogBreedsResponse(true, null, null, value, null);
    }

    public static DogBreedsResponse success() {
        return new DogBreedsResponse(true, null, null, null, null);
    }

    public static DogBreedsResponse error(String message) {
        return new DogBreedsResponse(false, null, null, null, message);
    }
}
