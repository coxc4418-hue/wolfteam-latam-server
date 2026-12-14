package wtserver;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * v1.6.20: copies the console to logs/wtserver_YYYYMMDD.log (one file per day) so a problem seen in
 * a match (e.g. the AI room freeze) can be sent and read later. The noisy UDP heartbeat lines
 * ([UDP], [LTNET]) stay on the console only. Disable with -Dwt.filelog=false.
 */
public final class FileLog extends OutputStream {
    private final PrintStream console;
    private final StringBuilder line = new StringBuilder();
    private FileOutputStream file;
    private String day = "";

    private FileLog(PrintStream console) {
        this.console = console;
    }

    public static void install() {
        if ("false".equalsIgnoreCase(System.getProperty("wt.filelog", "true")))
            return;
        PrintStream tee = new PrintStream(new FileLog(System.out), true);
        System.setOut(tee);
        System.setErr(tee);
    }

    @Override
    public synchronized void write(int b) {
        console.write(b);
        if (b == '\n') {
            flushLine();
        } else if (b != '\r') {
            line.append((char) (b & 0xff));
        }
    }

    private void flushLine() {
        String s = line.toString();
        line.setLength(0);
        if (s.startsWith("[UDP]") || s.startsWith("[LTNET]"))
            return;
        try {
            Date now = new Date();
            String d = new SimpleDateFormat("yyyyMMdd").format(now);
            if (!d.equals(day) || file == null) {
                if (file != null) file.close();
                File dir = new File("logs");
                dir.mkdirs();
                file = new FileOutputStream(new File(dir, "wtserver_" + d + ".log"), true);
                day = d;
            }
            String stamp = new SimpleDateFormat("HH:mm:ss ").format(now);
            file.write((stamp + s + "\r\n").getBytes("ISO-8859-1"));
            file.flush();
        } catch (Exception e) {
            // never break the server because of the log file
        }
    }

    @Override
    public synchronized void flush() {
        console.flush();
    }
}
