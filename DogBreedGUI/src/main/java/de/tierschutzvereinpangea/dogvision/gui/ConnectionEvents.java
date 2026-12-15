package de.tierschutzvereinpangea.dogvision.gui;

/**
 * Interface, welches dem Kommunikations-Thread ermöglicht Zustände und empfangene Nachrichten
 * inkl. der Kommandos die verwendet wurden, um die Nachrichten anzufordern einer dieses Interface implementierenden Klasse
 * zu übergeben.
 */
public interface ConnectionEvents {
    /**
     * Sobald eine Verbindung zum Socket-Server hergestellt wird, wird dieses Interface gerufen.
     */
    void connectionEstablished();

    /**
     * Bei Verbindungsend  bzw. -abbruch wird diese Methoode automatiisch aufgerufen
     */
    void connectionEnded();

    /**
     * Nach dem Emfang von Daten wird diese Methode aufgerufen
     * @param response Antwort auf das gesendete Kommando
     * @param command Vom Server unterstütztes Kommando (ohne Parameter) das versendet wurde
     */
    void responseReceived(String response, String command);
}
