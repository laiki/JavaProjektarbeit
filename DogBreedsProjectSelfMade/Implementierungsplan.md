# Implementierungsplan

Dieser Plan begleitet die **eigene Implementierung** von DogBreedsProjectSelfMade. Die Schritte führen vom Bilddatensatz über Persistenz und Socket-Kommunikation zur JavaFX-Clientanwendung. Zu jedem Schritt gehört ein überprüfbares Ergebnis.

## 1. Bilddaten herunterladen

- [x] Die Bildquelle [Tsinghua Dogs](https://cg.cs.tsinghua.edu.cn/ThuDogs/) und eine passende Download-Version festhalten; Nutzungsbedingungen für die geplante Verwendung und Weitergabe prüfen.
- [x] Bilddaten herunterladen und in ein lokales Datenverzeichnis entpacken.
- [x] Einen kleinen Beispieldatensatz mit mindestens zwei Rassen für die Entwicklung auswählen. Bilddaten nicht im Quellcode-Repository ablegen.

**Ergebnis:** Die Originalbilder liegen lokal vor, und ihre tatsächliche Ordnerstruktur ist bekannt.

## 2. Thumbnails erzeugen

- [x] Entscheiden, ob ein eigenes Java-Programm, ein Skript oder ein vorhandenes Werkzeug die Bilder verkleinert.
- [x] Alle unterstützten Originalbilder verarbeiten und die Thumbnails unter `thumbnails/` mit derselben relativen Verzeichnisstruktur ablegen.
- [x] Maximale Größe und Ausgabeformat festlegen; das Seitenverhältnis beibehalten.

**Ergebnis:** Zu jedem verarbeitbaren Originalbild gibt es ein passendes Thumbnail, ohne dass das Original verändert wurde.

## 3. Interface definieren

- [ ] Ein Service-Interface als fachlichen Vertrag zwischen Client und Server entwerfen.
- [ ] Operationen für Rassenliste, Suche, alle Thumbnails einer Rasse, Bilddaten eines angeforderten Thumbnails und ein zufälliges Originalbild festlegen.
- [ ] Rückgabewerte und Fehlerfälle definieren: unbekannte Rasse, leere Trefferliste, fehlendes Bild und ungültige Anfrage.
- [ ] Festlegen, welche Informationen der Client benötigt. Bilddateien bleiben auf dem Server; Bilddaten werden bei Bedarf übertragen.
- [ ] Rassenbezeichnungen so festlegen, dass eine spätere Zuordnung zu den von einer Rassenerkennung vorgeschlagenen Rassen möglich ist.

**Ergebnis:** Die Funktionalität ist unabhängig von Socket-Code und GUI durch ein Java-Interface beschrieben.

## 4. DTOs und Wrapper erstellen

- [ ] Datenübertragungsobjekte (DTOs) für Rassen, Bildinformationen und bei Bedarf Bildinhalt entwerfen.
- [ ] Serialisierbare Request- und Response-Wrapper mit Operation, Parametern, Ergebnis oder Fehlermeldung definieren.
- [ ] Die übertragenen Klassen `Serializable` implementieren lassen und ihre Versionierung festlegen.
- [ ] Client und Server dieselben Definitionen für Interface und Übertragungsobjekte verwenden lassen.
- [ ] Auch das Format des gespeicherten Rassen- und Bildindex als serialisierbares Objektmodell festlegen.

**Ergebnis:** Beispielanfragen und Antworten lassen sich serialisieren und wieder einlesen.

## 5. Index und Persistenz implementieren

- [ ] Ein Vorbereitungsprogramm liest die Rassenordner und baut einen Index aus Rassen und Bildpfaden auf. Pfade möglichst relativ zum Datenverzeichnis speichern.
- [ ] Den Index einmalig in einer Objektdatei ablegen.
- [ ] Ein DAO-Interface und eine Implementierung für das Laden des Index definieren.
- [ ] Der Server lädt die Objektdatei beim Start einmal und hält den Index für Abfragen im Speicher.
- [ ] Fehlende oder beschädigte Indexdateien verständlich melden. Ein regulärer Serverstart soll nicht alle Bildverzeichnisse erneut durchsuchen.

**Ergebnis:** Rassen und Bildpfade sind nach einem Neustart ohne erneutes Einlesen der Verzeichnisse verfügbar.

## 6. Geschäftslogik implementieren

- [ ] Den Service auf dem DAO und dem geladenen Index aufbauen.
- [ ] Rassen sortiert auflisten und eine Suche ohne Beachtung der Groß- und Kleinschreibung umsetzen.
- [ ] Thumbnails einer Rasse bestimmen und angeforderte Bilddateien erst bei Bedarf lesen.
- [ ] Für eine gewählte Rasse ein zufälliges Originalbild auswählen.
- [ ] Die in Schritt 3 vereinbarten Fehlerfälle einheitlich behandeln.

**Ergebnis:** Alle Service-Operationen funktionieren zunächst ohne Netzwerk und ohne JavaFX mit dem kleinen Beispieldatensatz.

## 7. Client/Server-Anwendung mit Sockets erstellen

- [ ] Einen Server starten, der auf einem konfigurierbaren Port Verbindungen annimmt.
- [ ] Ein Request/Response-Protokoll über Sockets festlegen: Anfrage senden, Operation ausführen, Antwort zurückgeben und Verbindungen sauber schließen.
- [ ] Serverseitig Requests in Aufrufe der Geschäftslogik übersetzen und Fehler als definierte Antworten übertragen.
- [ ] Clientseitig eine Implementierung des Service-Interfaces erstellen, die Methodenaufrufe in Socket-Anfragen und Antworten übersetzt.
- [ ] Mit einem einfachen Konsolenclient Rassenliste, Suche und Bildübertragung über das Netzwerk prüfen.

**Ergebnis:** Der Client verwendet das Service-Interface, während Daten und Verarbeitung auf dem Server liegen.

## 8. Mehrere Verbindungen gleichzeitig verarbeiten

- [ ] Für jede angenommene Clientverbindung einen eigenen Thread starten, der ihre Anfragen verarbeitet.
- [ ] Die Lebensdauer des Threads und der Verbindung festlegen; Streams und Socket bei Verbindungsende schließen.
- [ ] Den gemeinsam genutzten Index nur lesend verwenden und prüfen, ob weitere gemeinsam genutzte Zustände geschützt werden müssen.
- [ ] Mehrere gleichzeitige Clients und einen unerwarteten Verbindungsabbruch ausprobieren.

**Ergebnis:** Mehrere Clients können gleichzeitig Anfragen stellen, ohne einander während der Verarbeitung zu blockieren.

## 9. JavaFX-GUI als Client bauen

- [ ] Die Oberfläche mit der clientseitigen Service-Implementierung verbinden.
- [ ] Alle bekannten Rassen, ein Suchfeld und die Suchergebnisse anzeigen.
- [ ] Nach Auswahl einer Rasse alle ihre Thumbnails in einer scrollbaren Ansicht darstellen.
- [ ] Ein zufälliges Originalbild der gewählten Rasse auf Anforderung anzeigen.
- [ ] Netzwerk- und Bildladevorgänge außerhalb des JavaFX-Anwendungsthreads ausführen; Ergebnisse anschließend in der Oberfläche anzeigen.
- [ ] Verbindungsfehler, leere Ergebnisse und fehlende Bilder verständlich anzeigen.

**Ergebnis:** Die JavaFX-Anwendung bietet die Kernfunktionen als eigenständiger Netzwerkclient an.

## 10. Prüfen und dokumentieren

- [ ] Download, Thumbnail-Erzeugung, Indexaufbau, Serverstart und GUI-Start in dieser Reihenfolge durchspielen.
- [ ] Suche, Rassenliste, Thumbnail-Ansicht und zufälliges Originalbild mit mehreren Rassen prüfen.
- [ ] Fehlerfälle testen: unbekannte Rasse, fehlende Indexdatei, defektes Bild, unterbrochene Verbindung und gleichzeitig verbundene Clients.
- [ ] README um die geprüften Nutzungsbedingungen, Voraussetzungen, Verzeichnisstruktur und Startbefehle für Vorbereitung, Server und Client ergänzen.

**Ergebnis:** Der Bildbestand ist über den Socket-Server erreichbar; mehrere JavaFX-Clients können gleichzeitig die vorgesehenen Funktionen nutzen.

## 11. Präsentation vorbereiten

- [ ] Ziel und Ausgangsdaten des Projekts vorstellen: [Tsinghua Dogs](https://cg.cs.tsinghua.edu.cn/ThuDogs/) als Bildquelle und [Dog-O-Matic](https://huggingface.co/10cdizzle/dog-o-matic) als Beispiel für ein damit trainiertes Erkennungsmodell.
- [ ] Architektur mit Persistenz/DAO, Geschäftslogik, Socket-Server und JavaFX-Client als Schaubild erklären.
- [ ] Vorbereitung der Bilder, Objektdatei, serialisierbare DTOs und Anfrage-Antwort-Ablauf erläutern.
- [ ] Multithreading anhand mehrerer Clientverbindungen erklären.
- [ ] Die Anwendung vorführen: Rassenliste, Suche, Thumbnails und zufälliges Originalbild.
- [ ] Wichtige Lernerfahrungen, Schwierigkeiten und mögliche Erweiterungen zusammenfassen; die Vorführung vorher testen.
- [ ] Den geplanten Einsatz als Bilddienst für [UnShelterd](https://unsheltered.tierschutzvereinpangea.de/) und die mögliche spätere Bereitstellung über eine REST-API erläutern.

**Fertig, wenn:** Die Anwendung funktioniert und lässt sich mit einer nachvollziehbaren Präsentation und einer kurzen Live-Demonstration erklären.
