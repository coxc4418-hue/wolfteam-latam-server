package wtserver.database;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.net.URLConnection;
import java.util.Properties;

/**
 * Handles web service requests to PHP backend.
 * Configurable via server.properties (api.url).
 */
public class DatabaseConnection {

    protected static String webserver = "http://localhost/wolfteam/";

    static {
        try {
            File propFile = new File("server.properties");
            if (propFile.exists()) {
                Properties props = new Properties();
                try (FileInputStream fis = new FileInputStream(propFile)) {
                    props.load(fis);
                }
                String customApi = props.getProperty("api.url", "").trim();
                if (!customApi.isEmpty()) {
                    if (!customApi.endsWith("/")) customApi += "/";
                    webserver = customApi;
                    System.out.println("[DatabaseConnection] Using configured api.url: " + webserver);
                }
            }
        } catch (Exception e) {
            System.err.println("[DatabaseConnection] Using default api.url: " + webserver);
        }
    }

    /** v1.6.31: base URL of the PHP web services (for helpers outside this package). */
    public static String webserverUrl() {
        return webserver;
    }

    public DatabaseConnection() {
    }

    public String getResponse(String weburl) {
        String result = "";
        try {
            URL url = new URL(weburl);
            URLConnection conn = url.openConnection();
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
                result = br.readLine();
            }
        } catch (Exception ex) {
            System.out.println("[DatabaseConnection ERROR] " + weburl + " -> " + ex.getMessage());
        }

        return result;
    }
}
