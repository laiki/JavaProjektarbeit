package de.tierschutzvereinpangea.dogvision.gui;

public interface ConnectionEvents {
    void connectionEstablished();
    void connectionEnded();
    void responseReceived(String response);
}
