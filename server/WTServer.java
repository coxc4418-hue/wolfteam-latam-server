/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */

package wtserver;

import java.io.IOException;


/**
 *
 * @author MSI
 */
public class WTServer {

    /**
     * @param args the command line arguments
     */
    public static void main(String[] args) {
        FileLog.install();   // v1.6.20: copy of the console in logs\wtserver_YYYYMMDD.log
        System.out.println("WT Server v1.6.26 - P2P RELAY + SERVER TUNNEL + ROUND FIX + LOBBY FIX (callsign seguro, tienda como v1.6.5, compra rechazada sin cerrar el juego, mochila clasica en lobos y soldados, armas beta en vitrina sin venta, paquetes se abren, 80 personajes, tatuajes/lobos/garras en sala, mejoras de armas, saldos de compra, log en archivo, niebla y luces por defecto, mochila de cada jugador en el lobo) (UDP 40711-40799, one port per player)");
        LoginServer   login  = new LoginServer(8444);     // launcher login (CCommEngine) - capture phase
        BrokerServer  broker = new BrokerServer(40706);
        GameServer server2 = new GameServer(40707);
        //GameServer server3 = new GameServer(40709);
        System.out.println("Press enter to exit.");
        try {
            System.in.read();
        } catch (IOException ex) {
            System.out.println(ex);
        }
        System.exit(0);
    }
    
}
