package de.tierschutzvereinpangea.dogvision;

/**
 * Der über https://cg.cs.tsinghua.edu.cn/ThuDogs/ heruntergeladenen Datensatz besteht aus über 70.000 Bildern,
 * welche im unterverzeichnis "low-resolution" abgelegt wurden.
 * In einem manuellen Prozess wurden diese zu Thumbnails verarbeitet, also herunterskaliert,
 * und in dem Verzeichnis "thumbnails" gespeichert, in einer Verzeichnisstruktur analog zu ihren originalen.
 * Um eine Softwareseitige Unterscheidung zwischen Original und Thumbnail zu haben dient dieses enum.
 * Es hat weder eine eigene Logik, noch werden Daten in den ENUMS gespeichert.
 * Es dient lediglich der differenzierung von logischen Bild-Typen.
 */
public enum DogBreedReferenceType {
    ORIGINAL_IMAGE,
    THUMBNAIL_IMAGE;
}
