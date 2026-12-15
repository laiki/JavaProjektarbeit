package de.tierschutzvereinpangea.dogvision;

/**
 * Exception Klasse für alle im Zusammenhang mit der Verarbeitung von DogBreed Daten auftretenden schwerwiegenden Fehlern.
 */
public class DogBreedException extends RuntimeException {
    public DogBreedException(String message) {
        super(message);
    }
}
