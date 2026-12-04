package de.tierschutzvereinpangea.dogbreeds.protocol;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

/** Image metadata and bytes, independent of the server's filesystem. */
public record DogBreedsImage(String path, String mediaType, byte[] bytes) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public DogBreedsImage {
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(mediaType, "mediaType");
        bytes = Objects.requireNonNull(bytes, "bytes").clone();
    }

    @Override
    public byte[] bytes() {
        return bytes.clone();
    }
}
