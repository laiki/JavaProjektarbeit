package de.tierschutzvereinpangea.dogvision.gui;

public interface ConnectionEvents {
    void connectionEstablished();
    void connectionEnded();
//    void responseReceived(String response);
    void responseReceived(String response, String command); // v2 of Interface
}
