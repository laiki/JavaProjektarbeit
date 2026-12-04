package de.tierschutzvereinpangea.dogbreeds.protocol;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

/** Request sent through the ObjectStream socket mode. */
public record DogBreedsRequest(Command command, String argument, int index) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public enum Command { LIST, SEARCH, PRIMARY, THUMBNAILS, THUMBNAIL, QUIT }

    public DogBreedsRequest {
        Objects.requireNonNull(command, "command");
    }

    public static DogBreedsRequest list() {
        return new DogBreedsRequest(Command.LIST, null, -1);
    }

    public static DogBreedsRequest search(String query) {
        return new DogBreedsRequest(Command.SEARCH, query, -1);
    }

    public static DogBreedsRequest primary(String breed) {
        return new DogBreedsRequest(Command.PRIMARY, breed, -1);
    }

    public static DogBreedsRequest thumbnails(String breed) {
        return new DogBreedsRequest(Command.THUMBNAILS, breed, -1);
    }

    public static DogBreedsRequest thumbnail(String breed, int index) {
        return new DogBreedsRequest(Command.THUMBNAIL, breed, index);
    }

    public static DogBreedsRequest quit() {
        return new DogBreedsRequest(Command.QUIT, null, -1);
    }
}
