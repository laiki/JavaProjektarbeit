package de.tierschutzvereinpangea.dogvision.main;

import de.tierschutzvereinpangea.dogvision.DogBreedException;
import de.tierschutzvereinpangea.dogvision.backend.DogBreedDao;
import de.tierschutzvereinpangea.dogvision.backend.DogBreedImplFile;
import de.tierschutzvereinpangea.dogvision.backend.DogBreedImplSQLite;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Factory Design Pattern
 * Diese Klasse sorgt dafür, dass ein DAO Objekt erzeugt wird auf Basis von Argumenten die übergeben werden
 * Es sind zwei Implementierungen für das DogBreedDAO vorhanden
 * - Dateisystem basierend
 * - SQLite basierend
 * Beide benötigen den Pfad zum Wurzelverzeichnis des Datasets.
 * Die SQLite Variante benötigt ausserdem, den Pfad zur Datenbank.
 * Wird also nur ein Parameter übergeben, erzeugt die Factory ein <i>DogBreedImplFile</i> Objekt.
 * Werden zwei Parameter übergeben erzeugt sie ein <i>DogBreedImplSQLite</i> Objekt.
 *
 */
public class DogBreedDaoImplFactory {
    public static DogBreedDao createDogBreedDao(String[] args){
        if( 0 == args.length || 2 < args.length){
            throw new DogBreedException("DobBreed Factory excepts only one or two arguments");
        }

        Path basePath = Path.of(args[0]);
        if ( !Files.exists(basePath) || !Files.isDirectory(basePath) ){
            throw new DogBreedException("Basepath " + args[0] + " does not exist");
        }
        DogBreedDao impl;
        switch(args.length){
            case 1 -> impl = new DogBreedImplFile(basePath);
            case 2 -> impl = new DogBreedImplSQLite(basePath, args[1]);
            default -> impl = null;
        }
        return impl;

    }
}
