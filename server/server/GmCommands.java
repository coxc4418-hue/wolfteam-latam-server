package wtserver.server;

import java.net.URLEncoder;
import wtserver.Client;
import wtserver.GameServer;
import wtserver.database.DatabaseConnection;

/**
 * v1.6.31: comandos de GM por el chat (solo cuentas con rango GM = level 62 en la base de datos):
 *   /aviso <texto>          mensaje del SERVIDOR para todos los conectados
 *   /kick <apodo>           saca al jugador del juego
 *   /ban <apodo>            bloquea la cuenta (status 0) y lo saca; /desban <apodo> la reactiva
 *   /oro <apodo> <n>        da oro;  /wc <apodo> <n> da WC;  /cash <apodo> <n> da CASH
 *   /ganar                  termina la ronda dando la victoria a tu equipo (antes cualquiera podia con "autowin")
 *   /ayuda                  lista de comandos
 * Los comandos no se muestran en el chat de los demas.
 */
public final class GmCommands {
    private GmCommands() { }

    /** true = el texto era un comando (o un intento de comando) y no debe reenviarse al chat */
    public static boolean handle(GameServer gs, Client c, String text, Runnable autowin) {
        if (text == null) return false;
        String t = text.trim();
        if (t.equalsIgnoreCase("autowin")) {
            boolean tester = new java.io.File("test_autowin_" + c.getLoginName()).exists();   // solo pruebas: crear/borrar el archivo
            if ((tester || PowerItemResolver.isGm(c.getUserId())) && autowin != null) autowin.run();
            return true;                          // nunca para jugadores normales
        }
        if (!t.startsWith("/")) return false;
        if (!PowerItemResolver.isGm(c.getUserId())) return false;   // un "/" normal se ve en el chat
        String[] a = t.substring(1).split("\\s+", 3);
        String cmd = a[0].toLowerCase();
        try {
            switch (cmd) {
                case "ayuda":
                    say(c, "GM: /aviso texto | /kick apodo | /ban apodo | /desban apodo | /oro apodo n | /wc apodo n | /cash apodo n | /ganar");
                    return true;
                case "aviso": {
                    String msg = t.substring(t.indexOf(' ') + 1).trim();
                    for (Client x : all(gs)) {
                        ChannelChatAck n = new ChannelChatAck("AVISO", msg, true);
                        x.write(n.getData(x.getSeqNum()), n.getSize());
                    }
                    log(c, "aviso: " + msg);
                    return true;
                }
                case "kick": case "ban": case "desban": {
                    String who = a.length > 1 ? a[1] : "";
                    if (!cmd.equals("kick")) {
                        String r = web("req=gmstatus&who=" + enc(who) + "&status=" + (cmd.equals("ban") ? 0 : 1));
                        say(c, cmd + " " + who + ": " + r);
                    }
                    if (!cmd.equals("desban")) {
                        Client x = find(gs, who);
                        if (x != null) {
                            ChannelChatAck n = new ChannelChatAck("AVISO", "Un GM te saco del juego.", true);
                            x.write(n.getData(x.getSeqNum()), n.getSize());
                            x.kick();
                            say(c, who + " fue sacado del juego.");
                        } else if (cmd.equals("kick")) {
                            say(c, who + " no esta conectado.");
                        }
                    }
                    log(c, cmd + " " + who);
                    return true;
                }
                case "oro": case "wc": case "cash": {
                    String who = a.length > 1 ? a[1] : "";
                    int n = a.length > 2 ? Integer.parseInt(a[2].trim()) : 0;
                    String r = web("req=gmgive&who=" + enc(who) + "&field=" + (cmd.equals("oro") ? "gold" : cmd) + "&n=" + n);
                    say(c, cmd + " " + n + " a " + who + ": " + r);
                    log(c, cmd + " " + n + " " + who + " -> " + r);
                    return true;
                }
                case "ganar":
                    if (autowin != null) autowin.run();
                    return true;
                default:
                    say(c, "Comando desconocido. Escribe /ayuda");
                    return true;
            }
        } catch (Exception e) {
            say(c, "Error en el comando: " + e.getMessage());
            return true;
        }
    }

    static java.util.List<Client> all(GameServer gs) {
        java.util.List<Client> out = new java.util.ArrayList<>();
        synchronized (gs) { out.addAll(gs.getClientList()); }
        out.removeIf(x -> x == null || x.isBot() || x.getUserId() <= 0);
        return out;
    }

    static Client find(GameServer gs, String who) {
        for (Client x : all(gs))
            if (who.equalsIgnoreCase(x.getCallsign()) || who.equalsIgnoreCase(x.getLoginName())) return x;
        return null;
    }

    static void say(Client c, String msg) {
        ChannelChatAck n = new ChannelChatAck("GM", msg, true);
        c.write(n.getData(c.getSeqNum()), n.getSize());
    }

    static void log(Client c, String what) {
        System.out.println("[GM] " + c.getLoginName() + " " + what);
        web("req=gmlog&gm=" + c.getUserId() + "&what=" + enc(what));
    }

    static String web(String q) {
        String r = new DatabaseConnection().getResponse(DatabaseConnection.webserverUrl() + "users.php?" + q);
        return r == null ? "" : r;
    }

    static String enc(String s) {
        try { return URLEncoder.encode(s, "UTF-8"); } catch (Exception e) { return ""; }
    }
}
