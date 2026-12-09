package de.tierschutzvereinpangea.dogvision.main;

import de.tierschutzvereinpangea.dogvision.DogBreedException;
import de.tierschutzvereinpangea.dogvision.backend.DogBreedDao;
import de.tierschutzvereinpangea.dogvision.backend.DogBreedImplFile;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Factory Design Pattern
 * Diese Klasse sorgt dafür, dass ein DAO Objekt erzeugt wird auf Basis von Argumenten die übergeben werden
 * Aktuell wird jedoch nur eine FileImplementierung unterstützt, daher wird als Argument nur der
 * Pfad zum Wurzelverzeichnis der Verzeichnisstruktur ausgewertet.
 * Zusätzlich könnte man z.B. eine Implementierung auf Basis einer Datenbank umsetzen und diese instanziieren,
 * oder einfach eine andere Implementierung des Filesystem Interfaces
 * z.B. ohne Persistierung der im Dateisystem gefundenen Objekte
 */
public class DogBreedDaoImplFactory {
    public static DogBreedDao createDogBreedDao(String[] args){
        if( 1 != args.length ){
            throw new DogBreedException("DobBreed Factory excepts only one argument");
        }
        Path basePath = Path.of(args[0]);
        if ( !Files.exists(basePath) || !Files.isDirectory(basePath) ){
            throw new DogBreedException("Basepath " + args[0] + " does not exist");
        }
        return new DogBreedImplFile(basePath);
    }
}
